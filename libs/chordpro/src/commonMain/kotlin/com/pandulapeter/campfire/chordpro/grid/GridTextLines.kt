/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * One line of a grid environment where the text writes it, read as the parser reads it. Its [text] is read into words and
 * bars only once asked for, since a walk over a text finds the lines of every grid and an edit reads those of one.
 */
internal class GridTextLine(
    /** The index of the line's first written line in the text. */
    val index: Int,
    /** How many written lines it takes, more than one where a backslash continues it. */
    val writtenLineCount: Int,
    raw: String,
    margins: GridShapes.Margins?,
) {
    val text by lazy(LazyThreadSafetyMode.NONE) { GridLineText(raw, margins) }
}

internal object GridTextLines {

    /** [text] with each line keyed by [GridTextLine.index] replaced by its value, or taken out where that is null. */
    fun applyTo(text: String, lines: List<GridTextLine>, replacements: Map<Int, String?>): String {
        if (replacements.isEmpty()) return text
        val written = ChordProLines.splitLines(text)
        val counts = lines.associate { it.index to it.writtenLineCount }
        val output = mutableListOf<String>()
        var index = 0
        while (index < written.size) {
            if (index in replacements) {
                replacements[index]?.let(output::add)
                index += counts[index] ?: 1
            } else {
                output += written[index++]
            }
        }
        return ChordProLines.joinLines(output, text)
    }
}
