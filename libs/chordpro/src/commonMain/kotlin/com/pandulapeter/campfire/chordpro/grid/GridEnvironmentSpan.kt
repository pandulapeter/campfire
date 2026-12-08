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
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where one grid environment is written in a text, as whole written lines: from its `{start_of_grid}` line ([start]) to
 * its `{end_of_grid}` line, or, for one left open, to the last line before the next environment starts or the text ends
 * ([end], inclusive). Numbered as [GridTextLines.linesOf] numbers environments: one holding no line numbers nothing.
 */
internal class GridEnvironmentSpan(
    val environment: Int,
    val start: Int,
    val end: Int,
    /** How many lines the start directive is written over, continued by a trailing backslash; one where it is not. */
    val startLineCount: Int,
    /** Whether an `{end_of_grid}` (or another environment's end) closes it, rather than the next start or the text's end. */
    val isClosed: Boolean,
    /** The start directive's name as written (`sog`, `start_of_grid`), kept when the line is written again. */
    val directiveName: String,
    val directiveValue: String?,
) {

    companion object {

        /** Every grid environment of [text] holding a line, in the order the text writes them. */
        fun spansOf(text: String): List<GridEnvironmentSpan> {
            val spans = mutableListOf<GridEnvironmentSpan>()
            var open: ChordProLineScanner.ScannedLine? = null
            var hasLine = false
            var lastLine = 0
            fun close(end: Int, isClosed: Boolean) {
                val start = open ?: return
                val directive = start.directive ?: return
                if (hasLine) spans += GridEnvironmentSpan(spans.size, start.index, end, start.writtenLines.size, isClosed, directive.name, directive.value)
                open = null
                hasLine = false
            }
            for (line in ChordProLineScanner.read(text)) {
                lastLine = line.index + line.writtenLines.size - 1
                if (line.isSourceComment) continue
                val directive = line.directive
                if (directive != null) {
                    // The parser takes no directive with a selector as an environment's start or end.
                    if (ChordProDirectives.hasSelectorSuffix(directive.name)) continue
                    val start = ChordProEnvironments.startOfEnvironment(directive.name)
                    if (start != null) {
                        close(line.index - 1, isClosed = false)
                        if (start.lowercase() == ChordProVocabulary.GRID) open = line
                    } else if (ChordProEnvironments.endOfEnvironment(directive.name) != null) {
                        close(line.index, isClosed = true)
                    }
                    continue
                }
                if (open != null && line.trimmed.isNotEmpty()) hasLine = true
            }
            close(lastLine, isClosed = false)
            return spans
        }
    }
}
