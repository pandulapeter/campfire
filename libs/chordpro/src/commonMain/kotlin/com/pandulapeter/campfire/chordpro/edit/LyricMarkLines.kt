/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives

/** The written lines of the strokes drawn on a line of lyrics as an edit of its words changes them, each staying on its letters as a chord does. */
internal object LyricMarkLines {

    /** The first of the strokes standing right above the line [line] of [lines] (of lyrics, or a run's start line), [line] itself where there are none. */
    fun startOf(lines: List<String>, line: Int): Int {
        var start = line
        while (start > 0 && directiveOf(lines[start - 1]) != null) start--
        return start
    }

    /** [startOf] for the first line of what a text is edited by: where that is a run's start line, its strokes go with it; no other item's. */
    fun itemStartOf(lines: List<String>, line: Int): Int = if (ChordProSongBlocks.isStartLine(lines[line])) startOf(lines, line) else line

    /**
     * The stroke lines [strokes] once the words from [start] until [end] of their line are replaced by [words], for each of
     * the lines the breaks in [words] split it into: a stroke goes where its letter goes, and one along words that are cut
     * in two ends where its own line does. One that cannot be read, or is no line of lyrics', stays with the first line as it is.
     */
    fun edited(strokes: List<String>, start: Int, end: Int, words: String): List<List<String>> {
        val lineStarts = listOf(0) + words.indices.filter { words[it] == '\n' }.map { start + it + 1 }
        val split = List(lineStarts.size) { mutableListOf<String>() }
        strokes.forEach { stroke ->
            val mark = markOf(stroke)
            if (mark?.anchor != LyricMark.Anchor.CHARACTER) {
                split.first() += stroke
                return@forEach
            }
            val moved = { position: Int -> ChordProLyricWords.positionAfterEdit(position, start, end, words.length) }
            val position = moved(mark.position)
            val line = lineStarts.indexOfLast { it <= position }
            val lineEnd = lineStarts.getOrNull(line + 1)?.let { it - 1 } ?: Int.MAX_VALUE
            val edited = mark.placed { moved(it).coerceIn(lineStarts[line], lineEnd) - lineStarts[line] }
            split[line] += if (edited == mark) stroke else LyricMarkDirectives.withPlaces(stroke, edited)
        }
        return split
    }

    /** The stroke with the characters it stands at where [placeOf] has them, one left with no words to reach along keeping its shape. */
    fun LyricMark.placed(placeOf: (position: Int) -> Int): LyricMark {
        val place = placeOf(position)
        return copy(position = place, reach = reach?.copy(position = placeOf(reach.position))?.takeIf { it.position != place })
    }

    /** Whether [line] is a stroke, one that cannot be read included. */
    fun isStroke(line: String) = directiveOf(line) != null

    /** The stroke [line] says, null where it is none or cannot be read. */
    fun markOf(line: String): LyricMark? = LyricMarkDirectives.read(directiveOf(line)?.value)

    private fun directiveOf(line: String) = line.trim().takeIf { it.startsWith('{') }?.let(ChordProDirectives::matchDirective)?.takeIf { it.name == MARK }
}
