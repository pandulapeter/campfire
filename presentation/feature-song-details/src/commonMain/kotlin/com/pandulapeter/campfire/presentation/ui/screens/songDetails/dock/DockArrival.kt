/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

/**
 * Whether the rows under the song are on their way back after the dock had none left to see ([hasRows]), as they are when the
 * fullscreen mode is left: until the bars and the dock have come to rest ([isAtRest]) and the song has been laid out for
 * that rest, what is on the screen is what the page showed without them, by which the scale chips would be put in one order
 * and then seen gliding to another. A dock the screen opens with is not on its way.
 */
@Composable
internal fun rememberIsDockArriving(hasRows: Boolean, isAtRest: Boolean): Boolean {
    val arrival = remember { DockArrival() }
    if (!hasRows) arrival.isArriving = true
    LaunchedEffect(hasRows, isAtRest) {
        if (hasRows && isAtRest && arrival.isArriving) {
            repeat(LAYOUT_FRAMES) { withFrameNanos { } }
            arrival.isArriving = false
        }
    }
    return arrival.isArriving
}

private class DockArrival {
    var isArriving by mutableStateOf(false)
}

/** The page is laid out in the frame after the one that finds everything at rest, and its lines are read in the next. */
private const val LAYOUT_FRAMES = 3
