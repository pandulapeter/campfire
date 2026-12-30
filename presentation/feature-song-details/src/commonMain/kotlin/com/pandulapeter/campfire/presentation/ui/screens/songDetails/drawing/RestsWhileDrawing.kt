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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlayback
import com.pandulapeter.campfire.presentation.ui.components.ignoresPresses
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.menu.OverlayState
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScrolling

/**
 * Fades what it is applied to back and lets nothing in it be pressed, focused, or read while the song is drawn on
 * ([isDrawing]): the controls around the song keep their places, so that the page does not move, and a hand reaching for the
 * page or the tools presses none of them.
 */
@Composable
internal fun Modifier.restsWhileDrawing(isDrawing: Boolean): Modifier {
    val alpha by animateFloatAsState(if (isDrawing) RESTING_ALPHA else 1f)
    val faded = graphicsLayer { this.alpha = alpha }
    if (!isDrawing) return faded
    return faded
        .clearAndSetSemantics {}
        .focusProperties { onEnter = { cancelFocusChange() } }
        .focusGroup()
        .ignoresPresses()
}

/**
 * Stops the song [fileName] scrolling by itself and what sounds as drawing starts, its backing paused at its place, and says
 * that it is drawn on for as long as it is (`OverlayState.isSongDrawnOn`), so that no key and no media control starts them
 * again: the controls that would stop them are resting meanwhile.
 */
@Composable
internal fun StopPlayingToDraw(autoScrolling: SongAutoScrolling, backing: SongBackingPlayback?, fileName: String?, metronomeController: MetronomeController, overlayState: OverlayState = LocalOverlayState.current) = DisposableEffect(overlayState) {
    overlayState.onDrawingStarted()
    autoScrolling.pause()
    if (fileName != null) backing?.pause(fileName)
    metronomeController.stopSound()
    onDispose(overlayState::onDrawingEnded)
}

/** Material's own for what is disabled. */
private const val RESTING_ALPHA = 0.38f
