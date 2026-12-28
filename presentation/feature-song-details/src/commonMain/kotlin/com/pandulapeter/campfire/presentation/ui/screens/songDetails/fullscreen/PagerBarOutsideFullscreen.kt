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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment

/** The setlist's [pagerBar] at the bottom of the screen, which slides out under its edge in the fullscreen mode. */
@Composable
internal fun PagerBarOutsideFullscreen(stage: SongFullscreenStage, pagerBar: @Composable () -> Unit) = stage.transition.AnimatedVisibility(
    visible = { isFullscreen -> !isFullscreen },
    enter = expandVertically(animationSpec = barGlide(isFullscreen = false), expandFrom = Alignment.Top),
    exit = shrinkVertically(animationSpec = barGlide(isFullscreen = true), shrinkTowards = Alignment.Top),
) {
    pagerBar()
}
