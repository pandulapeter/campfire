/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.presentation.ui.drawing.DrawingSurface

/** Holds the pages of the songs and takes what is pressed on them while one is drawn on, in lyrics [fontScale] times their size. */
@Composable
internal fun SongDrawingSurface(modifier: Modifier = Modifier, fontScale: () -> Float, content: @Composable () -> Unit) {
    val mode = LocalSongDrawingMode.current
    val lyricsSize = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.fontSize.toPx() }
    DrawingSurface(
        modifier = modifier,
        drawing = mode?.active,
        fontSize = { lyricsSize * fontScale() },
        onNothingShown = { mode?.refuse() },
        content = content,
    )
}
