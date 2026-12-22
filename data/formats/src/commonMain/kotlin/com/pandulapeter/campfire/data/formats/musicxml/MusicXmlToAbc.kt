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
 * lines where the score starts a new system. Total: what ABC cannot say is left out, never guessed at.
 */
object MusicXmlToAbc {

    private const val BARS_PER_LINE = 4

    fun write(score: MusicXmlScore): String {
        val voices = voices(score)
        val key = score.concertKey ?: MusicXmlKey(0, "major")
        val music = lines(score.bars).flatMap { bars ->
            voices.flatMap { voice ->
                val written = bars.joinToString("") { index ->
                    fields(score, voice, index, key) + (if (index == bars.first && score.bars[index].isRepeatStart) "|:" else "") +
                        endingAt(score.bars, index) + voice.writer.measure(index, score.bars[index]) +
                        (if (index == bars.last) " " else "") + barLine(score.bars, index, isLineEnd = index == bars.last) +
                        if (index == bars.last) "" else " "
                }
                listOf("[V:${voice.id}] $written") + voice.writer.takeLyrics()
            }
        }
        return (header(score, voices, key) + music).joinToString("\n")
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

    private fun voices(score: MusicXmlScore): List<Voice> {
        var id = 0
        return score.parts.flatMapIndexed { partIndex, part ->
            val voices = AbcVoice.of(part, score.bars)
            // A symbol between two notes has nothing to stand over, so a part holding one gets a silent voice for them all.
            val areChordsOverNotes = part.measures.withIndex().all { (index, measure) ->
                measure.chords.all { chord -> voices.first().measures[index].any { kotlin.math.abs(it.onset - chord.onset) < AbcLengths.TOLERANCE } }
            }
            val chordVoice = if (areChordsOverNotes) null else chordVoice(part, score.bars)
            val ordered = if (chordVoice == null) voices else voices.filter { it.staff == voices.first().staff } + chordVoice + voices.filter { it.staff != voices.first().staff }
            ordered.mapIndexed { index, voice ->
                Voice(
                    id = ++id,
                    part = part,
                    staff = part.staves.first { it.number == voice.staff },
                    name = part.name?.takeIf { index == 0 && score.parts.size > 1 },
                    writer = AbcVoiceWriter(
                        voice = voice,
                        part = part,
                        chords = if (chordVoice == null) index == 0 else voice === chordVoice,
                        marks = partIndex == 0 && index == 0,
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
        score.tempo?.let { "Q:${AbcLengths.fraction(it.beat)}=${it.perMinute}" },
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
