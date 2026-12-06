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

import com.pandulapeter.campfire.chordpro.text.Graphemes

/** How a display that sets text in characters gives the characters of a line of a chord sheet their columns. */
internal object ChordSheetColumns {

    /**
     * The units of [line] a right-to-left display sets in a column each, one string each: a cluster ([Graphemes]: a
     * letter with its marks, a conjunct, an emoji with what joins it), a mark after a space one of its own (a display draws
     * it on a circle there), and any whitespace one space; with [expandsTabs], a tab as the spaces up to the next stop of
     * eight, as a plain-text display sets it. Both right-to-left readers count by it, so that a chord stands over the same
     * syllable whether the sheet came as plain text or as a page's boxes. [columnOf], where given, is filled with the unit
     * each character of [line] is in.
     */
    fun of(line: String, expandsTabs: Boolean, columnOf: IntArray? = null): List<String> {
        val units = mutableListOf<String>()
        var index = 0
        while (index < line.length) {
            val character = line[index]
            val end = when {
                expandsTabs && character == '\t' -> {
                    repeat(8 - units.size % 8) { units += " " }
                    index + 1
                }
                character.isWhitespace() || character == ' ' -> {
                    units += " "
                    index + 1
                }
                else -> Graphemes.clusterEnd(line, index).also { units += line.substring(index, it) }
            }
            if (columnOf != null) for (at in index until end) columnOf[at] = units.lastIndex
            index = end
        }
        return units
    }

    /**
     * The column of a monospace display each character of [text] is drawn from, every character of a cluster from the
     * cluster's first ([Graphemes.width]: a mark none of its own, a wide character or an emoji two), and as the last
     * element the columns of the whole text.
     */
    fun offsetsOf(text: String): IntArray {
        val offsets = IntArray(text.length + 1)
        var index = 0
        var column = 0
        while (index < text.length) {
            val end = Graphemes.clusterEnd(text, index)
            for (at in index until end) offsets[at] = column
            column += Graphemes.clusterWidth(text, index, end)
            index = end
        }
        offsets[text.length] = column
        return offsets
    }
}
