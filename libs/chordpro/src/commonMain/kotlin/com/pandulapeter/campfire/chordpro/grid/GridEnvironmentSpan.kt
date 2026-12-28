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

import com.pandulapeter.campfire.chordpro.edit.LyricMarkLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * Where one grid environment is written in a text, as whole written lines: from its `{start_of_grid}` line ([start]) to
 * its `{end_of_grid}` line, or, for one left open, to the last line before the next environment starts or the text ends
 * ([end], inclusive), the `{tempo}` and `{time}` lines and the strokes directly above that start being the next one's, and the [lines] it holds. Found as the parser finds environments, so that each is numbered as
 * [com.pandulapeter.campfire.chordpro.model.ChordProLine.Grid.environment] numbers it: one holding no line numbers nothing.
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
    /**
     * Its lines (blank lines, directives, and `#` lines are no line of it), each one's place in the list being its
     * [com.pandulapeter.campfire.chordpro.model.ChordProLine.Grid.line], each read with the margins its start line's
     * shape gives it.
     */
    val lines: List<GridTextLine>,
    /**
     * The directive lines standing inside it, after its start line, in order: its style line ([GridSectionStyles]) and
     * whatever else a writer put among its lines. A selector's line and a `#` line are none.
     */
    val directives: List<ChordProLineScanner.ScannedLine>,
) {

    /** The first of the strokes drawn on it, right above its start line among the text's [lines], which nothing is written between; [start] where there are none. */
    fun drawnFrom(lines: List<String>) = LyricMarkLines.startOf(lines, start)

    companion object {

        /**
         * Every grid environment of [text] holding a line, in the order the text writes them, read in one walk: the one
         * reading of where a grid starts, ends, and which lines are its own, which every edit of a grid goes by.
         */
        fun spansOf(text: String): List<GridEnvironmentSpan> = spansOf(ChordProLineScanner.read(text).asIterable())

        /** [spansOf] for the text whose lines [ChordProLineScanner.read] reads as [scanned]. */
        fun spansOf(scanned: Iterable<ChordProLineScanner.ScannedLine>): List<GridEnvironmentSpan> {
            val spans = mutableListOf<GridEnvironmentSpan>()
            var open: ChordProLineScanner.ScannedLine? = null
            var margins: GridShapes.Margins? = null
            var lines = mutableListOf<GridTextLine>()
            var directives = mutableListOf<ChordProLineScanner.ScannedLine>()
            var lastLine = 0
            // Where the lines directly above the one read that a start line there would take as its own begin.
            var leadStart: Int? = null
            fun close(end: Int, isClosed: Boolean) {
                val start = open ?: return
                val directive = start.directive ?: return
                if (lines.isNotEmpty()) {
                    val own = directives.filter { it.index <= end }
                    spans += GridEnvironmentSpan(spans.size, start.index, end, start.writtenLines.size, isClosed, directive.name, directive.value, lines, own)
                }
                open = null
                lines = mutableListOf()
                directives = mutableListOf()
            }
            for (line in scanned) {
                lastLine = line.index + line.writtenLines.size - 1
                val lead = leadStart
                leadStart = if (ChordProSectionTimings.kindOf(line.raw) != null || LyricMarkLines.isStroke(line.raw)) lead ?: line.index else null
                if (line.isSourceComment) continue
                val directive = line.directive
                if (directive != null) {
                    // The parser takes no directive with a selector as an environment's start or end.
                    if (ChordProDirectives.hasSelectorSuffix(directive.name)) continue
                    val start = ChordProEnvironments.startOfEnvironment(directive.name)
                    if (start != null) {
                        close((lead ?: line.index) - 1, isClosed = false)
                        if (start.lowercase() == ChordProVocabulary.GRID) {
                            open = line
                            margins = GridShapes.marginsOf(directive.value)
                        }
                    } else if (ChordProEnvironments.endOfEnvironment(directive.name) != null) {
                        close(line.index, isClosed = true)
                    } else if (open != null) {
                        directives += line
                    }
                    continue
                }
                if (open != null && line.trimmed.isNotEmpty()) {
                    lines += GridTextLine(index = line.index, writtenLineCount = line.writtenLines.size, raw = line.raw, margins = margins)
                }
            }
            close(lastLine, isClosed = false)
            return spans
        }
    }
}
