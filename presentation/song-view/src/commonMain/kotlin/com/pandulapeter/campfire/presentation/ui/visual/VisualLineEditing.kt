/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Which line of the Visual pane has its words typed into, if any ([line], its index in the text), and where its caret
 * starts ([caret], an offset into its words). Each start is a [session] of its own, so a field left behind by a split or
 * a join, losing its focus to the next line's, never ends the next one's.
 */
@Stable
internal class VisualLineEditing {

    var line by mutableStateOf<Int?>(null)
        private set

    var session by mutableIntStateOf(0)
        private set

    var caret = 0
        private set

    /** Starts typing into the line [line], the caret at [caret]. */
    fun start(line: Int, caret: Int) {
        this.caret = caret
        session++
        this.line = line
    }

    /** Ends whatever typing goes on. */
    fun stop() {
        session++
        line = null
    }

    /** Ends the typing of [session], unless another has started since. */
    fun end(session: Int) {
        if (session == this.session) line = null
    }
}

/**
 * How many times the draft's text has changed from outside the Visual pane (an undo or a redo of the editor's field, a
 * sync followed: the session's `moves` counted on) into a different number of lines. A line typed into is named by its
 * index in the text, so after such a change it may be another line, which typing must not go on in: an undo of a split
 * would otherwise move the caret into the line after the one split.
 */
internal class OutsideLineMoves {

    private var lines = -1
    private var draftMoves = 0
    private var moves = 0

    /** The count once the draft's text is [text], the draft having been moved from outside [draftMoves] times. */
    fun of(text: String, draftMoves: Int): Int {
        val count = text.count { it == '\n' }
        if (lines >= 0 && count != lines && draftMoves != this.draftMoves) moves++
        lines = count
        this.draftMoves = draftMoves
        return moves
    }
}

/** [OutsideLineMoves]' count for the draft's [text], read with how many times the draft was moved from outside ([draftMoves]). */
@Composable
internal fun rememberLinesMovedFromOutside(text: String, draftMoves: () -> Int): Int {
    val moves = remember { OutsideLineMoves() }
    return remember(text) { moves.of(text, draftMoves()) }
}
