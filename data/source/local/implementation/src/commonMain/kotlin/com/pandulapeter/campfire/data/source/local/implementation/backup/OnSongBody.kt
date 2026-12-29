/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetSectionLabels

/** What only OnSong writes into a song's body, taken out or turned into what [ForeignSongBody] reads. */
internal object OnSongBody {

    /**
     * [lines] without the instructions to the app under a section's name (`at: 7,1`, MIDI commands, scenes) and without
     * the marks a line, or a part of one in angle brackets, starts with to say how it is drawn (`*bold`, `&red:`,
     * `<_underlined>`), which are left out as the app's other styles are. OnSong takes any words with a colon that start a
     * paragraph for the name of a section: one no chord sheet would call a section by is written as a comment, and the
     * rows of nothing but chords under it are bracketed here, since they no longer stand under a heading.
     */
    fun cleaned(lines: List<String>): List<String> {
        val written = mutableListOf<String>()
        var isUnderName = false
        var isUnderOwnName = false
        lines.forEachIndexed { index, line ->
            val text = line.trim()
            val startsParagraph = index == 0 || lines[index - 1].isBlank()
            val isHeading = ChordSheetSectionLabels.headingOf(text, startsParagraph) != null
            val ownName = text.removeSuffix(":").takeIf { startsParagraph && !isHeading && it != text && '[' !in it && '{' !in it }?.let(ForeignSongHeader::headerValue)
            if (startsParagraph) isUnderOwnName = false
            when {
                ownName != null -> {
                    isUnderOwnName = true
                    written += "{comment: $ownName}"
                }
                isUnderName && INSTRUCTION.matches(text) -> return@forEachIndexed
                isUnderOwnName && ChordSheetConverter.isChordLine(line) && lines.getOrNull(index + 1).let { it.isNullOrBlank() || ChordSheetConverter.isChordLine(it) } ->
                    written += ChordSheetConverter.setChordRows(line, chordRows = setOf(0))
                else -> written += line.replace(STYLED_PART, "$1").replace(LINE_STYLE, "")
            }
            isUnderName = isHeading || ownName != null
        }
        return written
    }

    private val INSTRUCTION = Regex("""at:[\d\s.,]*|(?:midi|scene):.*""", RegexOption.IGNORE_CASE)

    /** The marks a styled line or part starts with, each of which may follow another. */
    private const val MARKS = """(?:[*/!_]|[&>][^\s:&<>]+:)+"""

    /** Not the end of a tag (`</b>`), which reads as one letter in italics. */
    private val STYLED_PART = Regex("""<(?!/(?:[bius]|em|strong)>)$MARKS([^<>]*)>""")

    /** Only right before a word or a chord: a row of slashes counts beats. */
    private val LINE_STYLE = Regex("""^\s*$MARKS(?=[\[("'\p{L}\p{N}])""")
}
