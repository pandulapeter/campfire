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

import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.backing.GrooveLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The `{x_campfire_hidden}` line inside a grid's block, read and written: a grid that is a progression a lyric section is
 * sung over, neither drawn nor played at its own place. Its presence alone hides, whatever value it is given, so a writer
 * never has to read one; absent where the grid is shown. Every other ChordPro program passes over an `x_` directive, so
 * it draws such a grid and loses nothing.
 */
internal object GridSectionHiding {

    /** The line hiding a grid, written after its start line and its groove line. */
    const val LINE = "{${ChordProVocabulary.HIDDEN}}"

    /** Whether [span] holds a line hiding it. */
    fun isHidden(span: GridEnvironmentSpan) = span.directives.any(::isHidingLine)

    /** The start line of every grid of [text] that a line hides, by its index: what the parser opens such a grid by. */
    fun hiddenStartsIn(text: String): Set<Int> = GridEnvironmentSpan.spansOf(text).filter(::isHidden).map { it.start }.toSet()

    /**
     * [text] with the grid [span] hidden, a line written after its start line and the groove line directly following it,
     * or shown, every line hiding it taken out; unchanged where it already is.
     */
    fun withHidden(text: String, span: GridEnvironmentSpan, isHidden: Boolean): String {
        if (isHidden(span) == isHidden) return text
        val edit = BackingEdit()
        if (isHidden) {
            val afterStart = span.start + span.startLineCount
            val groove = span.directives.firstOrNull { it.index == afterStart && GrooveLines.isGrooveLine(it) }
            edit.insert(groove?.let { it.index + it.writtenLines.size } ?: afterStart, listOf(LINE))
        } else {
            span.directives.filter(::isHidingLine).forEach { edit.replace(it, newLine = null) }
        }
        return edit.applyTo(text)
    }

    /** Whether [line] is the hiding line, any value it is given or none. */
    fun isHidingLine(line: ChordProLineScanner.ScannedLine) =
        !line.isSourceComment && line.directive?.name == ChordProVocabulary.HIDDEN
}
