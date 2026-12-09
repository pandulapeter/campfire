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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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

    /** Ends the typing of [session], unless another has started since. */
    fun end(session: Int) {
        if (session == this.session) line = null
    }
}
