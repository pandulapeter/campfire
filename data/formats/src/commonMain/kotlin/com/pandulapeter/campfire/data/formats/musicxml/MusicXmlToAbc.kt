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

import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Bar
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Style

/**
 * Writes a [MusicXmlScore] as one ABC tune, every part a voice (one per staff and per line of notes on it), broken into
 * lines where the score starts a new system. Total: what ABC cannot say is left out, never guessed at. Bounded to what the
 * app draws: a score with too many parts keeps the ones that fit, those that sing first.
 */
object MusicXmlToAbc {

    /** The longest tune `:libs:abc` draws, which `MusicXmlPerformanceTest` holds this to, since neither module sees the other. */
    const val MAX_TUNE_LENGTH = 50_000

    /** The most voices of a tune `:libs:abc` draws, held to it as [MAX_TUNE_LENGTH] is. */
    const val MAX_TUNE_VOICES = 32

    /** Every voice writes a space and a bar line for each bar, so more bars over all voices than this are never drawn. */
    private const val MAX_VOICE_BARS = MAX_TUNE_LENGTH / 2
    private const val BARS_PER_LINE = 4

    /** @param leftOutPartCount How many of the score's parts [abc] has no room for. */
    class Tune(val abc: String, val leftOutPartCount: Int)

    /** [score] as a tune the app can draw, or null where not even one of its parts fits into one. */
    fun write(score: MusicXmlScore): Tune? {
        var voiceCount = 0
        // Counted before any voice is built, since a built one costs a list for every bar, however little the file holds.
        val parts = score.parts.mapIndexed(::RankedPart).sortedWith(RANK).filter { part ->
            val total = voiceCount + part.voiceCount
            (total <= MAX_TUNE_VOICES && total.toLong() * score.bars.size <= MAX_VOICE_BARS).also { fits -> if (fits) voiceCount = total }
        }.map { BuiltPart(it, score.bars) }.ifEmpty { return null }
        tune(score, parts.sortedBy { it.index })?.let { return Tune(abc = it, leftOutPartCount = score.parts.size - parts.size) }
        // A part too long on its own would be in every shorter tune too, whatever its rank, and leave no room for any other.
        val fitting = parts.filter { tune(score, listOf(it)) != null }
        for (count in fitting.size downTo 1) {
            val abc = tune(score, fitting.take(count).sortedBy { it.index }) ?: continue
            return Tune(abc = abc, leftOutPartCount = score.parts.size - count)
        }
        return null
    }

    /** [parts] of [score] as a tune, or null as soon as it is longer than one is drawn. */
    private fun tune(score: MusicXmlScore, parts: List<BuiltPart>): String? {
        val voices = voices(score, parts)
        val key = score.concertKey ?: MusicXmlKey(0, "major")
        val tune = StringBuilder(header(score, voices, key).joinToString("\n"))
        lines(score.bars).forEach { bars ->
            voices.forEach { voice ->
                tune.append("\n[V:${voice.id}] ")
                bars.forEach { index ->
                    tune.append(fields(score, voice, index, key))
                    if (index == bars.first && score.bars[index].isRepeatStart) tune.append("|:")
                    tune.append(endingAt(score.bars, index)).append(voice.writer.measure(index, score.bars[index]))
                    if (index == bars.last) tune.append(' ')
                    tune.append(barLine(score.bars, index, isLineEnd = index == bars.last))
                    if (index != bars.last) tune.append(' ')
                    if (tune.length > MAX_TUNE_LENGTH) return null
                }
                voice.writer.takeLyrics().forEach { tune.append('\n').append(it) }
                if (tune.length > MAX_TUNE_LENGTH) return null
            }
        }
        return tune.toString()
    }

    /** The measures of each line: a score's own systems, else four at a time. */
    fun lines(bars: List<Bar>): List<IntRange> {
        val hasSystems = bars.drop(1).any { it.isSystemStart }
        val starts = bars.indices.filter { it == 0 || if (hasSystems) bars[it].isSystemStart else it % BARS_PER_LINE == 0 }
        return starts.mapIndexed { index, start -> start until (starts.getOrNull(index + 1) ?: bars.size) }
    }

    private class Voice(
        val id: Int,
        val part: MusicXmlScore.Part,
        val staff: MusicXmlScore.Staff,
        val name: String?,
        val writer: AbcVoiceWriter,
    )

    /** The part at [index] of the score, its notes sorted into voices, which says how many it takes. */
    private class RankedPart(val index: Int, val part: MusicXmlScore.Part) {
        val notes = AbcVoice.notesOf(part)
        val isSung = part.measures.any { measure -> measure.notes.any { it.lyrics.isNotEmpty() } }
        val hasChords = part.measures.any { it.chords.isNotEmpty() }

        /** One more where it has chord symbols, for the silent voice they may need. */
        val voiceCount = notes.size + if (hasChords) 1 else 0
    }

    /** Which parts are kept where not all fit: what is sung, then what the chords stand over, then the score's order. */
    private val RANK = compareByDescending<RankedPart> { it.isSung }.thenByDescending { it.hasChords }

    /** A part's [voices] in the order they are written, [chordVoice] among them where its chord symbols need one of their own. */
    private class BuiltPart(ranked: RankedPart, bars: List<Bar>) {
        val index = ranked.index
        val part = ranked.part
        val chordVoice: AbcVoice?
        val voices: List<AbcVoice>

        init {
            val sounding = ranked.notes.map { AbcVoice.of(it, bars) }
            // A symbol between two notes has nothing to stand over, so a part holding one gets a silent voice for them all.
            val areChordsOverNotes = part.measures.withIndex().all { (index, measure) ->
                measure.chords.all { chord -> sounding.first().measures[index].any { kotlin.math.abs(it.onset - chord.onset) < AbcLengths.TOLERANCE } }
            }
            chordVoice = if (areChordsOverNotes) null else chordVoice(part, bars)
            val (firstStaff, otherStaves) = sounding.partition { it.staff == sounding.first().staff }
            voices = firstStaff + listOfNotNull(chordVoice) + otherStaves
        }
    }

    /** The voices of [parts] with writers of their own, which hold what they wrote. The first one carries the marks the score's first part has. */
    private fun voices(score: MusicXmlScore, parts: List<BuiltPart>): List<Voice> {
        var id = 0
        return parts.flatMap { built ->
            built.voices.mapIndexed { index, voice ->
                Voice(
                    id = ++id,
                    part = built.part,
                    staff = built.part.staves.first { it.number == voice.staff },
                    name = built.part.name?.takeIf { index == 0 && score.parts.size > 1 },
                    writer = AbcVoiceWriter(
                        voice = voice,
                        part = built.part,
                        chords = if (built.chordVoice == null) index == 0 else voice === built.chordVoice,
                        marks = score.parts.first().takeIf { id == 1 },
                        openingTempo = score.tempo,
                    ),
                )
            }
        }
    }

    /** A voice of unseen rests on the part's first staff, one starting under each chord symbol. */
    private fun chordVoice(part: MusicXmlScore.Part, bars: List<Bar>) = AbcVoice(
        staff = part.staves.first().number,
        isFirstOnStaff = false,
        measures = part.measures.mapIndexed { index, measure ->
            val length = bars[index].length
            val starts = (listOf(0) + measure.chords.map { it.onset }.filter { it >= AbcLengths.TOLERANCE && it <= length - AbcLengths.TOLERANCE }).distinct()
            starts.mapIndexed { position, start ->
                val end = starts.getOrNull(position + 1) ?: length
                AbcVoice.Event(onset = start, note = null, shapes = AbcLengths.shapesOf(end - start), isShown = false)
            }
        },
    )

    private fun header(score: MusicXmlScore, voices: List<Voice>, key: MusicXmlKey) = listOfNotNull(
        "X:1",
        score.title?.let { "T:${AbcText.field(it)}" },
        score.composer?.let { "C:${AbcText.field(it)}" },
        "M:${score.meter ?: "none"}",
        "L:1/8",
        score.tempo?.let { "Q:${AbcLengths.tempo(it)}" },
        staves(voices).takeIf { voices.size > 1 },
    ) + voices.map { voice ->
        listOfNotNull(
            "V:${voice.id}",
            "clef=${voice.staff.clef}",
            voice.name?.let { "name=\"${AbcText.quoted(it)}\"" },
            voice.part.transposition.takeIf { it != 0 }?.let { "transpose=$it" },
        ).joinToString(" ")
    } + "K:${key.abc}"

    /** `%%score {(1 2) 3} 4`: the voices sharing a staff in parentheses, the staves of one part in braces. */
    private fun staves(voices: List<Voice>) = "%%score " + voices.groupBy { it.part }.values.joinToString(" ") { part ->
        val staves = part.groupBy { it.staff.number }.values.map { staff -> staff.joinToString(" ") { "${it.id}" }.let { if (staff.size > 1) "($it)" else it } }
        staves.joinToString(" ").let { if (staves.size > 1) "{$it}" else it }
    }

    /** The key and the meter that start with a measure, the first one's key only where its part is written in one of its own. */
    private fun fields(score: MusicXmlScore, voice: Voice, index: Int, headerKey: MusicXmlKey): String {
        val key = voice.part.measures[index].key?.takeIf { (index > 0 || it.abc != headerKey.abc) && !voice.staff.clef.startsWith("perc") }
        val meter = score.bars[index].meter?.takeIf { index > 0 }
        return key?.let { "[K:${it.abc}]" }.orEmpty() + meter?.let { "[M:$it]" }.orEmpty()
    }

    /** An ending's number, left out on a measure that starts a repeat too, where abc2svg refuses it. */
    private fun endingAt(bars: List<Bar>, index: Int) = bars[index].ending?.takeIf { !bars[index].isRepeatStart }?.let { "[$it " }.orEmpty()

    private fun barLine(bars: List<Bar>, index: Int, isLineEnd: Boolean): String {
        val bar = bars[index]
        val next = bars.getOrNull(index + 1)
        val isRepeatNext = !isLineEnd && next?.isRepeatStart == true
        return when {
            bar.isRepeatEnd && isRepeatNext -> "::"
            bar.isRepeatEnd -> ":|"
            isRepeatNext -> "|:"
            bar.style == Style.FINAL -> "|]"
            bar.style == Style.DOUBLE -> "||"
            // ABC's ending goes on until a bar line that is more than a plain one.
            bar.isEndingClosed && next != null && next.ending == null -> "||"
            bar.style == Style.DOTTED -> ".|"
            bar.style == Style.HIDDEN -> "[|]"
            else -> "|"
        }
    }
}
