/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.campfire.screenshots.AppTestScope

/** Does [presses] on a sheet that [close] has just had slide out, with the clock held so that it is still there. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.whileClosing(close: AppTestScope.() -> Unit, presses: AppTestScope.() -> Unit) {
    mainClock.autoAdvance = false
    try {
        close()
        // The sheet composed again over what its last action wrote.
        repeat(CLOSING_FRAMES) { mainClock.advanceTimeByFrame() }
        presses()
    } finally {
        mainClock.autoAdvance = true
    }
}

private const val CLOSING_FRAMES = 3
