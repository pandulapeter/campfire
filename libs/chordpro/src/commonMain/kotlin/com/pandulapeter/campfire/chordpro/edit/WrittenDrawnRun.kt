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

import com.pandulapeter.campfire.chordpro.grid.GridSectionHiding
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * A [run] where a text writes it: its start line [start], right above which its strokes stand, and the [lines] it holds,
 * which say [words].
 * [isHidden] where it is a grid never drawn, whose strokes, drawn while it was shown, wait in the file.
 */
internal class WrittenDrawnRun(val run: DrawnRun, val start: Int, val lines: List<Int>, val words: List<String>, val isHidden: Boolean) {

    companion object {

        /** Every one of [text] in order, found and numbered as the parser does: one holding no line is none. */
        fun allOf(text: String): List<WrittenDrawnRun> {
            val runs = mutableListOf<WrittenDrawnRun>()
            val counts = HashMap<DrawnRun.Kind, Int>()
            var open: Pair<DrawnRun.Kind, Int>? = null
            var lines = mutableListOf<Int>()
            var words = mutableListOf<String>()
            var isHidden = false
            fun close() {
                val (kind, start) = open ?: return
                if (lines.isNotEmpty()) {
                    val index = counts[kind] ?: 0
                    counts[kind] = index + 1
                    runs += WrittenDrawnRun(DrawnRun(kind, index), start, lines, words, isHidden)
                }
                open = null
                lines = mutableListOf()
                words = mutableListOf()
                isHidden = false
            }
            ChordProLineScanner.read(text).forEach { line ->
                val directive = line.directive
                when {
                    line.isSourceComment -> Unit
                    directive != null && ChordProEnvironments.startOfEnvironment(directive.name) != null -> {
                        close()
                        open = kindOf(line.environmentAfter)?.let { it to line.index }
                    }
                    directive != null && ChordProEnvironments.endOfEnvironment(directive.name) != null -> close()
                    directive != null -> if (open?.first == DrawnRun.Kind.GRID && GridSectionHiding.isHidingLine(line)) isHidden = true
                    open != null && line.trimmed.isNotEmpty() -> {
                        lines += line.index
                        words += line.trimmed
                    }
                }
            }
            close()
            return runs
        }

        /** What the environment [name] (lowercase) is drawn on as; null for one of lyrics, a text block's prose among them. */
        fun kindOf(name: String?) = when (name) {
            ChordProVocabulary.TAB -> DrawnRun.Kind.TAB
            ChordProVocabulary.GRID -> DrawnRun.Kind.GRID
            ChordProEnvironments.TEXTBLOCK -> null
            in ChordProEnvironments.delegateEnvironments -> DrawnRun.Kind.NOTATION
            else -> null
        }
    }
}
