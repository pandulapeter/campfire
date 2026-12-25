/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import kotlin.math.roundToInt

/**
 * How far each line of a tab laid out in characters stands in from the leftmost line of its run, which a line's text
 * no longer says: its leading spaces are read as where it starts. The chord row over a staff names the beats under
 * it, so it keeps its place against the strings, and a staff set in by a margin loses only the margin.
 */
internal object ChordSheetTabIndents {

    fun of(lines: List<Rendered>, kinds: List<LineKind>): Map<Int, Int> {
        val indents = mutableMapOf<Int, Int>()
        var start = 0
        while (start < lines.size) {
            if (kinds[start] != LineKind.TAB) { start++; continue }
            val end = (start until lines.size).takeWhile { kinds[it] == LineKind.TAB }.last()
            val run = (start..end).filter { lines[it].positions.isNotEmpty() }
            if (run.all { isCharacterColumns(lines[it]) && lines[it].bidi == null }) {
                val margin = run.minOfOrNull { lines[it].positions[0] } ?: 0.0
                run.forEach { indents[it] = (lines[it].positions[0] - margin).roundToInt() }
            }
            start = end + 1
        }
        return indents
    }
}
