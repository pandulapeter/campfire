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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize

/** The setlist's [pagerBar] at the bottom of the screen, which slides out under its edge in the fullscreen mode, and tells the pages' room ([PagesRoom]) its height. */
@Composable
internal fun PagerBarOutsideFullscreen(stage: SongFullscreenStage, pagerBar: @Composable () -> Unit) = stage.transition.AnimatedVisibility(
    visible = { isFullscreen -> !isFullscreen },
    enter = expandVertically(animationSpec = barGlide(IntSize.VisibilityThreshold), expandFrom = Alignment.Top),
    exit = shrinkVertically(animationSpec = barGlide(IntSize.VisibilityThreshold), shrinkTowards = Alignment.Top),
) {
    Box(modifier = Modifier.measuredHeight { stage.pagesRoom.pagerBarHeight = it }) { pagerBar() }
}
