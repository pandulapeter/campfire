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

import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where one `{start_of_abc}` environment is written in a text: its start line ([start], written over [startLineCount]
 * lines), the last written line inside it ([lastLine]), and the directive lines standing inside it ([directives]: its
 * style and instrument lines, which abc2svg never sees, the parser reading a directive with a colon as one inside an environment handed to
 * another program). Found as the parser finds environments, any start or end closing one, and numbered as
 * [ChordProTunes.tunesOf] numbers the tunes: one holding no line of the tune has no number.
 */
internal class TuneEnvironmentSpan(
    val environment: Int,
    val start: Int,
    val startLineCount: Int,
    val lastLine: Int,
    val directives: List<ChordProLineScanner.ScannedLine>,
) {

    companion object {

        /** Every `{start_of_abc}` environment of [text] holding a line of its tune, in the order the text writes them, read in one walk. */
        fun spansOf(text: String): List<TuneEnvironmentSpan> {
            val spans = mutableListOf<TuneEnvironmentSpan>()
            var open: ChordProLineScanner.ScannedLine? = null
            var lastLine = -1
            var directives = mutableListOf<ChordProLineScanner.ScannedLine>()
            fun close() {
                val start = open ?: return
                if (lastLine >= 0) spans += TuneEnvironmentSpan(spans.size, start.index, start.writtenLines.size, lastLine, directives)
                open = null
                lastLine = -1
                directives = mutableListOf()
            }
            for (line in ChordProLineScanner.read(text)) {
                if (line.isSourceComment) continue
                val directive = line.directive
                when {
                    directive != null && ChordProEnvironments.startOfEnvironment(directive.name) != null -> {
                        close()
                        if (line.environmentAfter == ChordProVocabulary.ABC) open = line
                    }
                    directive != null && ChordProEnvironments.endOfEnvironment(directive.name) != null -> close()
                    directive != null -> if (open != null) directives += line
                    open != null && line.trimmed.isNotEmpty() -> lastLine = line.index + line.writtenLines.size - 1
                }
            }
            close()
            return spans
        }
    }
}
