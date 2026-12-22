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

import com.pandulapeter.campfire.data.formats.document.XmlElement
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_WHOLE_NOTE
import kotlin.math.abs

/** Reads one `<note>`. */
internal object MusicXmlNoteReader {

    /** The lengths of MusicXML's note types down to the shortest abc2svg draws. */
    val TYPES = mapOf(
        "breve" to TICKS_PER_WHOLE_NOTE * 2,
        "whole" to TICKS_PER_WHOLE_NOTE,
        "half" to TICKS_PER_WHOLE_NOTE / 2,
        "quarter" to TICKS_PER_WHOLE_NOTE / 4,
        "eighth" to TICKS_PER_WHOLE_NOTE / 8,
        "16th" to TICKS_PER_WHOLE_NOTE / 16,
        "32nd" to TICKS_PER_WHOLE_NOTE / 32,
        "64th" to TICKS_PER_WHOLE_NOTE / 64,
        "128th" to TICKS_PER_WHOLE_NOTE / 128,
    )

    fun dotted(length: Int, dots: Int) = length * 2 - (length shr dots.coerceIn(0, 3))

    fun read(note: XmlElement, onset: Int, length: Int): MusicXmlScore.Note {
        val notations = note.childrenNamed("notations")
        val isHidden = note.attribute("print-object") == "no"
        val ratio = note.child("time-modification")?.let { modification ->
            val actual = modification.child("actual-notes")?.number() ?: return@let null
            val normal = modification.child("normal-notes")?.number() ?: return@let null
            (actual to normal).takeIf { actual in 1..MAX_TUPLET && normal in 1..MAX_TUPLET && actual != normal }
        }
        val shape = note.value("type")?.let(TYPES::get)?.let { dotted(it, note.childrenNamed("dot").size) }
        // A shape that does not last as long as the score says (a swung eighth, a tremolo) would push the rest of the
        // measure out of step with the other voices, so the length wins over it.
        val value = shape?.takeIf { abs(it.toLong() * (ratio?.second ?: 1) / (ratio?.first ?: 1) - length) <= it / 50 + 2 }
        val marks = notations.flatMap { it.childrenNamed("tuplet") }.map { it.attribute("type") }
        val slurs = notations.flatMap { it.childrenNamed("slur") }
        fun slurs(type: String) = slurs.filter { it.attribute("type") == type }.map { it.attribute("number") ?: "1" }
        return MusicXmlScore.Note(
            onset = onset,
            length = length,
            value = value,
            tuplet = ratio?.takeIf { value != null }?.let { MusicXmlScore.Tuplet(it.first, it.second, isStart = "start" in marks, isStop = "stop" in marks) },
            pitches = if (isHidden) emptyList() else listOfNotNull(pitch(note, notations)),
            voice = note.value("voice") ?: "1",
            staff = note.child("staff")?.number()?.coerceIn(1, 8) ?: 1,
            isHidden = isHidden,
            grace = note.child("grace")?.let { if (it.attribute("slash") == "yes") MusicXmlScore.Grace.SLASHED else MusicXmlScore.Grace.PLAIN },
            beam = when (note.childrenNamed("beam").firstOrNull { (it.attribute("number") ?: "1") == "1" }?.text?.trim()) {
                "begin" -> MusicXmlScore.Beam.START
                "continue" -> MusicXmlScore.Beam.INSIDE
                "end" -> MusicXmlScore.Beam.END
                else -> null
            },
            hasFermata = notations.any { it.child("fermata") != null },
            isStaccato = notations.any { it.child("articulations")?.child("staccato") != null },
            slurStarts = slurs("start"),
            slurStops = slurs("stop"),
            lyrics = if (isHidden) emptyList() else note.childrenNamed("lyric").mapNotNull(::lyric),
        )
    }

    private fun pitch(note: XmlElement, notations: List<XmlElement>): MusicXmlScore.Pitch? {
        val unpitched = note.child("unpitched")
        val pitch = note.child("pitch")
        val prefix = if (pitch == null) "display-" else ""
        val element = pitch ?: unpitched ?: return null
        return MusicXmlScore.Pitch(
            step = element.value("${prefix}step")?.singleOrNull()?.takeIf { it in 'A'..'G' } ?: 'B',
            alter = element.child("alter")?.number()?.coerceIn(-2, 2) ?: 0,
            octave = element.child("${prefix}octave")?.number()?.coerceIn(0, 9) ?: 4,
            isTied = note.childrenNamed("tie").any { it.attribute("type") == "start" } ||
                notations.any { notation -> notation.childrenNamed("tied").any { it.attribute("type") == "start" } },
            isPercussion = unpitched != null,
            isAccidentalShown = note.child("accidental") != null,
        )
    }

    /** One syllable, several joined by an `<elision>` read as sung on the one note; null for one with no text. */
    private fun lyric(lyric: XmlElement): MusicXmlScore.Lyric? {
        val text = lyric.childrenNamed("text").joinToString(" ") { it.text }.oneLine() ?: return null
        return MusicXmlScore.Lyric(
            verse = lyric.attribute("number")?.trim()?.takeIf { it.isNotEmpty() } ?: "1",
            text = text,
            isWordEnd = lyric.childrenNamed("syllabic").lastOrNull()?.text?.trim() !in WORD_CONTINUES,
            isExtended = lyric.child("extend") != null,
        )
    }

    private const val MAX_TUPLET = 64
    private val WORD_CONTINUES = setOf("begin", "middle")
}
