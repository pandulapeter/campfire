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

import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/** One line of a grid environment where the text writes it, read as the parser reads it. */
internal class GridTextLine(
    /** The index of the line's first written line in the text. */
    val index: Int,
    /** How many written lines it takes, more than one where a backslash continues it. */
    val writtenLineCount: Int,
    val text: GridLineText,
)

internal object GridTextLines {

    /**
     * The lines of the grid environment numbered [environment] in [text], found as the parser finds them (an environment
     * holding no line numbers nothing; blank lines, directives, and `#` lines are no line of it), so that each one's place
     * in the list is its [com.pandulapeter.campfire.chordpro.model.ChordProLine.Grid.line], each read with the margins its
     * `{start_of_grid}`'s shape gives it. Empty where the text has no such environment.
     */
    fun linesOf(text: String, environment: Int): List<GridTextLine> {
        val found = mutableListOf<GridTextLine>()
        var isOpen = false
        var margins: GridShapes.Margins? = null
        var environments = 0
        var lines = 0
        for (line in ChordProLineScanner.read(text)) {
            if (line.isSourceComment) continue
            val directive = line.directive
            if (directive != null) {
                // The parser takes no directive with a selector as an environment's start or end.
                if (ChordProDirectives.hasSelectorSuffix(directive.name)) continue
                val start = ChordProEnvironments.startOfEnvironment(directive.name)
                if (start != null) {
                    isOpen = start.lowercase() == ChordProVocabulary.GRID
                    margins = GridShapes.marginsOf(directive.value)
                    lines = 0
                } else if (ChordProEnvironments.endOfEnvironment(directive.name) != null) {
                    isOpen = false
                }
                continue
            }
            if (!isOpen || line.trimmed.isEmpty()) continue
            if (lines == 0) environments++
            if (environments - 1 > environment) break
            if (environments - 1 == environment) {
                found += GridTextLine(index = line.index, writtenLineCount = line.writtenLines.size, text = GridLineText(line.raw, margins))
            }
            lines++
        }
        return found
    }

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
