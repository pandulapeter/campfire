/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where one tab environment is written in a text: its `{start_of_tab}` line ([start], written over [startLineCount]
 * lines), the text lines of its own lines ([lines], blank ones, directives, and `#` lines being none of them, so that a
 * line's place in the list is its index among the tab's lines, as [TabPlayedBar.lines] counts them), and the directive
 * lines standing inside it ([directives]). Found as the parser finds environments: any start or end closes one, and one
 * holding no line has no number ([com.pandulapeter.campfire.chordpro.model.ChordProLine.Tab.environment]).
 */
internal class TabEnvironmentSpan(
    val environment: Int,
    val start: Int,
    val startLineCount: Int,
    val lines: List<Int>,
    val directives: List<ChordProLineScanner.ScannedLine>,
) {

    companion object {

        /** Every tab environment of [text] holding a line, in the order the text writes them, read in one walk. */
        fun spansOf(text: String): List<TabEnvironmentSpan> {
            val spans = mutableListOf<TabEnvironmentSpan>()
            var open: ChordProLineScanner.ScannedLine? = null
            var lines = mutableListOf<Int>()
            var directives = mutableListOf<ChordProLineScanner.ScannedLine>()
            fun close() {
                val start = open ?: return
                if (lines.isNotEmpty()) spans += TabEnvironmentSpan(spans.size, start.index, start.writtenLines.size, lines, directives)
                open = null
                lines = mutableListOf()
                directives = mutableListOf()
            }
            for (line in ChordProLineScanner.read(text)) {
                if (line.isSourceComment) continue
                val directive = line.directive
                when {
                    directive != null && ChordProEnvironments.startOfEnvironment(directive.name) != null -> {
                        close()
                        if (line.environmentAfter == ChordProVocabulary.TAB) open = line
                    }
                    directive != null && ChordProEnvironments.endOfEnvironment(directive.name) != null -> close()
                    directive != null -> if (open != null) directives += line
                    open != null && line.trimmed.isNotEmpty() -> lines += line.index
                }
            }
            close()
            return spans
        }
    }
}
