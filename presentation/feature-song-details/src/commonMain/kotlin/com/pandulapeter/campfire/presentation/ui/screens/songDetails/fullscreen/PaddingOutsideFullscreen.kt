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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * The [contentPadding] the screen has outside the fullscreen mode, for the dock and the setlist's pager bar: they slide out as they
 * are, where the screen's own padding loses the system's bars in the frame the mode is entered in.
 */
@Composable
internal fun rememberPaddingOutsideFullscreen(contentPadding: PaddingValues, isFullscreen: Boolean): PaddingValues {
    val outside = remember { PaddingOutsideFullscreen(contentPadding) }
    if (!isFullscreen) outside.padding = contentPadding
    return outside.padding
}

/** Not state: written and read in the same composition. */
private class PaddingOutsideFullscreen(var padding: PaddingValues)
