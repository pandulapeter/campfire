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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import com.pandulapeter.campfire.presentation.ui.components.LocalSettledContentEdges
import com.pandulapeter.campfire.presentation.ui.components.topBarEdges

/**
 * What stands over the song: its [appBar], or in the fullscreen mode the [strip], which fades in as the bar slides out over the
 * screen's top edge, and out as it slides back in. The height glides from one's to the other's, telling the pages' room
 * ([PagesRoom]) the heights of both. The strip is drawn over the pages, as its button's touch target hangs down over them.
 *
 * Only what is drawn of the bar slides: its room stays where it was and takes the presses until the bar is gone, or the second
 * one of a double click on its fullscreen button would go through to the page and step the song.
 */
@Composable
internal fun AppBarOrFullscreenStrip(
    stage: SongFullscreenStage,
    strip: @Composable () -> Unit,
    appBar: @Composable () -> Unit,
) {
    val appBarEdges = rememberEdgesOutsideFullscreen(stage.isFullscreen)
    stage.transition.AnimatedContent(
        modifier = if (stage.isFullscreen) Modifier.zIndex(1f) else Modifier,
        transitionSpec = {
            val change = if (targetState) {
                fadeIn(tween(durationMillis = ARRIVING_MILLIS, delayMillis = LEAVING_MILLIS)) togetherWith ExitTransition.None
            } else {
                EnterTransition.None togetherWith fadeOut(tween(durationMillis = LEAVING_MILLIS))
            }
            change using SizeTransform(clip = false) { _, _ -> barGlide(IntSize.VisibilityThreshold) }
        },
    ) { isFullscreen ->
        if (isFullscreen) {
            Box(modifier = Modifier.measuredHeight { stage.pagesRoom.stripHeight = it }) {
                // Fading out, it stays under the system's bars as they are, instead of jumping to where those are headed.
                CompositionLocalProvider(LocalSettledContentEdges provides LocalSettledContentEdges.current.takeIf { stage.isFullscreen }, content = strip)
            }
        } else {
            Box(modifier = Modifier.measuredHeight { stage.pagesRoom.appBarHeight = it }.pointerInput(Unit) {}) {
                Box(
                    modifier = Modifier.animateEnterExit(
                        enter = slideInVertically(barGlide(IntOffset.VisibilityThreshold)) { -it },
                        exit = slideOutVertically(barGlide(IntOffset.VisibilityThreshold)) { -it },
                    ),
                ) {
                    CompositionLocalProvider(LocalSettledContentEdges provides if (stage.isFullscreen) appBarEdges else LocalSettledContentEdges.current, content = appBar)
                }
            }
        }
    }
}

/** What the app bar keeps clear of outside the mode, so that it slides out as it is while the system's bars leave it too. */
@Composable
private fun rememberEdgesOutsideFullscreen(isFullscreen: Boolean): WindowInsets {
    val edges = WindowInsets.topBarEdges
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val outside = remember { EdgesOutsideFullscreen() }
    if (!isFullscreen) outside.edges = WindowInsets(edges.getLeft(density, layoutDirection), edges.getTop(density), edges.getRight(density, layoutDirection), 0)
    return outside.edges
}

/** Not state: written and read in the same composition. */
private class EdgesOutsideFullscreen(var edges: WindowInsets = WindowInsets(0))

private const val LEAVING_MILLIS = 150
private const val ARRIVING_MILLIS = 150
