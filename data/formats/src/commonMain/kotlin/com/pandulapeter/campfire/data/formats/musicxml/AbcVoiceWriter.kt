/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Beam
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Note

/**
 * Writes the measures of one [voice] in order, without their bar lines.
 *
 * @param chords Whether it carries its part's chord symbols.
 * @param marks The part whose marks it carries, which are the score's, or null where another voice does.
 * @param openingTempo The tempo the tune's header names, which a mark repeating it does not write again.
 */
internal class AbcVoiceWriter(
    private val voice: AbcVoice,
    private val part: MusicXmlScore.Part,
    private val chords: Boolean,
    private val marks: MusicXmlScore.Part?,
    openingTempo: MusicXmlScore.Tempo?,
) {

    private val pitches = AbcPitches()
    private var tempo = openingTempo

    /** Each sounding note written since the last [takeLyrics], a note tied out of several shapes once with its syllables and then without. */
    private val sung = mutableListOf<List<MusicXmlScore.Lyric>>()

    fun takeLyrics(): List<String> = AbcLyrics.lines(sung.toList()).also { sung.clear() }

    fun measure(index: Int, bar: MusicXmlScore.Bar): String {
        val measure = part.measures[index]
        val events = voice.measures[index]
        pitches.startMeasure(measure.key)
        val measureMarks = marks?.measures?.get(index)?.marks.orEmpty()
        val waiting = Waiting(
            clefs = measure.clefs.filter { voice.isFirstOnStaff && it.staff == voice.staff },
            chords = if (chords) measure.chords else emptyList(),
            marks = measureMarks.filter { it.tempo == null },
            // The opening one is the header's, whichever of the first measure's it was read from.
            tempos = measureMarks.filter { it.tempo != null && (index > 0 || it.onset >= AbcLengths.TOLERANCE) },
        )
        val tuplets = AbcTuplets.startsIn(events)
        return buildString {
            var isBeamed = false
            events.forEachIndexed { position, event ->
                append(waiting.clefsUpTo(event.onset))
                append(temposOf(waiting.temposUpTo(event.onset)))
                tuplets[position]?.let(::append)
                if (event.graceNotes.isNotEmpty()) append(graceNotes(event.graceNotes))
                append(waiting.symbolsUpTo(event.onset))
                if (event.isSounding) {
                    append(notes(event))
                    isBeamed = when (event.note?.beam) {
                        Beam.START -> true
                        Beam.END, null -> false
                        Beam.INSIDE -> isBeamed
                    }
                } else {
                    append(rest(event, isAlone = events.size == 1 && bar.isWholeMeter && part.measures.size > 1))
                }
                if (!isBeamed && position < events.lastIndex) append(' ')
            }
            append(waiting.clefsUpTo(Int.MAX_VALUE))
            append(temposOf(waiting.temposUpTo(Int.MAX_VALUE)))
            append(waiting.decorationsLeft())
        }
    }

    /** The last of the [marks] at one place as a field, unless the tune plays at that tempo already. */
    private fun temposOf(marks: List<MusicXmlScore.Mark>): String {
        val next = marks.lastOrNull()?.tempo?.takeIf { it.speed != tempo?.speed } ?: return ""
        tempo = next
        return "[Q:${AbcLengths.tempo(next)}]"
    }

    /** A measure's rest is centered in it; abc2svg refuses one that is the whole tune. */
    private fun rest(event: AbcVoice.Event, isAlone: Boolean) = when {
        event.isShown && isAlone && event.note?.hasFermata != true -> "Z"
        else -> event.shapes.joinToString(" ") { (if (event.isShown) "z" else "x") + AbcLengths.of(it) }
            .let { if (event.isShown && event.note?.hasFermata == true) "!fermata!$it" else it }
    }

    private fun notes(event: AbcVoice.Event): String {
        val note = event.note!!
        return buildString {
            if (note.hasFermata) append("!fermata!")
            // Before a slur the dot would be the slur's, which is then drawn dotted.
            append("(".repeat(event.slurStarts))
            if (note.isStaccato) append('.')
            event.shapes.forEachIndexed { index, shape ->
                val isLast = index == event.shapes.lastIndex
                val names = note.pitches.distinctBy { Triple(it.step, it.octave, it.alter) }.map { pitch ->
                    val isHeld = index > 0 || event.heldInto.any(pitch::isSamePitchAs)
                    val holds = if (isLast) event.holds.any(pitch::isSamePitchAs) else !pitch.isPercussion
                    pitches.write(pitch, isHeld) to (if (holds) "-" else "")
                }
                names.singleOrNull()?.let { (name, tie) -> append(name).append(AbcLengths.of(shape)).append(tie) }
                    ?: names.joinTo(this, separator = "", prefix = "[", postfix = "]" + AbcLengths.of(shape)) { (name, tie) -> name + tie }
                sung += if (index == 0) note.lyrics else emptyList()
            }
            append(")".repeat(event.slurStops))
        }
    }

    private fun graceNotes(notes: List<Note>) = notes.joinToString(separator = "", prefix = if (notes.first().grace == MusicXmlScore.Grace.SLASHED) "{/" else "{", postfix = "}") { note ->
        val names = note.pitches.map { pitches.write(it, isHeld = false) }
        names.singleOrNull() ?: names.joinToString("", prefix = "[", postfix = "]")
    }

    /** What a measure writes between its notes, each before the first note at or after it. */
    private class Waiting(
        clefs: List<MusicXmlScore.ClefChange>,
        chords: List<MusicXmlScore.ChordSymbol>,
        marks: List<MusicXmlScore.Mark>,
        tempos: List<MusicXmlScore.Mark>,
    ) {
        private val clefs = ArrayDeque(clefs)
        private val chords = ArrayDeque(chords)
        private val marks = ArrayDeque(marks.sortedBy { it.onset })
        private val tempos = ArrayDeque(tempos.sortedBy { it.onset })

        fun clefsUpTo(position: Int) = takeUpTo(clefs, position) { it.onset }.lastOrNull()?.let { "[K:clef=${it.clef}]" }.orEmpty()

        fun temposUpTo(position: Int) = takeUpTo(tempos, position) { it.onset }

        fun symbolsUpTo(position: Int) = takeUpTo(marks, position) { it.onset }.joinToString("") { mark ->
            mark.text?.let { "\"^${AbcText.quoted(it)}\"" } ?: "!${mark.decoration}!"
        } + takeUpTo(chords, position) { it.onset }.joinToString("") { "\"${it.name}\"" }

        /** Jumps stand at a measure's end, where they belong to its bar line; words there would be read as a chord's. */
        fun decorationsLeft() = marks.mapNotNull { it.decoration }.joinToString("") { "!$it!" }

        private fun <T> takeUpTo(waiting: ArrayDeque<T>, position: Int, onsetOf: (T) -> Int): List<T> = buildList {
            while (waiting.isNotEmpty() && onsetOf(waiting.first()) < position.toLong() + AbcLengths.TOLERANCE) add(waiting.removeFirst())
        }
    }
}
