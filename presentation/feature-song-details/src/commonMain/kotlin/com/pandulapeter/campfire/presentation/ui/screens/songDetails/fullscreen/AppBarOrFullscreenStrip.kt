/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex

/**
 * What stands over the song: its [appBar], or in the fullscreen mode the [strip], which the bar's height glides to and
 * from. The strip is drawn over the pages, as its button's touch target hangs down over them.
 */
@Composable
internal fun AppBarOrFullscreenStrip(
    stage: SongFullscreenStage,
    strip: @Composable () -> Unit,
    appBar: @Composable () -> Unit,
) = stage.transition.AnimatedContent(
    modifier = if (stage.isFullscreen) Modifier.zIndex(1f) else Modifier,
    transitionSpec = {
        fadeIn(tween(durationMillis = ARRIVING_MILLIS, delayMillis = LEAVING_MILLIS + GLIDE_MILLIS)) togetherWith
            fadeOut(tween(durationMillis = LEAVING_MILLIS)) using
            SizeTransform(clip = false) { _, _ -> barGlide(isFullscreen = targetState) }
    },
) { isFullscreen ->
    if (isFullscreen) strip() else appBar()
}
