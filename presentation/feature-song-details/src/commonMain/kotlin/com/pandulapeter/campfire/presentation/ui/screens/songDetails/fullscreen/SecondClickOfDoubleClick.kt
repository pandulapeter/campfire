/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Takes the second click of a double click whose first one turned the fullscreen mode on or off: everything moves from under the
 * pointer then, the window too on the desktop, so that it would press whatever came there, which nobody aimed at. To sit on the
 * whole of the screen, as there is no telling what that is.
 */
@Composable
internal fun Modifier.ignoringSecondClickOfFullscreen(isFullscreen: () -> Boolean): Modifier {
    val currentIsFullscreen by rememberUpdatedState(isFullscreen)
    return pointerInput(Unit) {
        var modeBefore = currentIsFullscreen()
        var releasedAt = Long.MIN_VALUE / 2
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val isSecondClick = currentIsFullscreen() != modeBefore && down.uptimeMillis - releasedAt < DOUBLE_CLICK_MILLIS
            // What the mode was stays as it is for the third one.
            if (isSecondClick) down.consume() else modeBefore = currentIsFullscreen()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (isSecondClick) event.changes.forEach { it.consume() }
                releasedAt = event.changes.first().uptimeMillis
            } while (event.changes.any { it.pressed })
        }
    }
}

/** The longest a double click takes on macOS and Windows as they come. */
private const val DOUBLE_CLICK_MILLIS = 500L
