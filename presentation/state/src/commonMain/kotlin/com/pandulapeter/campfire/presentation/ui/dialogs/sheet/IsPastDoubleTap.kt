/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Whether a press can no longer be the second of a double tap or click on what opened the sheet or question this is called
 * in, which would close it from the scrim before it was ever seen, or pick whatever came up under the pointer: the Delete of
 * a question nobody has read. Measured by the time such
 * a press takes rather than by the sheet's own slide, whose spring runs on for a third of a second after it looks still.
 */
@Composable
internal fun isPastDoubleTap(): Boolean {
    var isPast by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(DOUBLE_TAP_MILLIS)
        isPast = true
    }
    return isPast
}

/**
 * The longest a system lets a double click take unless told otherwise (Windows and macOS), which is also when a sheet looks
 * still. Compose's own `doubleTapTimeoutMillis` is 300 on a desktop whatever the system's is.
 */
private const val DOUBLE_TAP_MILLIS = 500L
