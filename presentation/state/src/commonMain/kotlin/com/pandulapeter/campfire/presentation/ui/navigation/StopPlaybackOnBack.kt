/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * Makes the first step back from the screen it is composed in [stop] what plays there ([isPlaying]) rather than leave it:
 * the back gesture, which it answers itself, and the ways back [playback] hands it. Answers whether a back gesture that
 * would stop it is being dragged, which [playback] is told too, for a play button that already shows what letting go does,
 * and shows playing again if the gesture is cancelled.
 */
@Composable
fun StopPlaybackOnBack(
    playback: ScreenPlayback,
    isPlaying: Boolean,
    stop: () -> Unit,
): () -> Boolean {
    val currentStop by rememberUpdatedState(stop)
    val stopOnBack = remember {
        {
            println("Back: stopped what was playing")
            currentStop()
        }
    }
    // Claims the gesture rather than leaving it to the back stack's handler, which would preview the screen leaving while
    // the finger is still down. Registered whether or not it is enabled, since a handler that comes and goes changes the
    // order the dispatcher picks between handlers in.
    val backGesture = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backGesture,
        isBackEnabled = isPlaying,
        onBackCompleted = stopOnBack,
    )
    val isStopDragged = remember(backGesture) {
        { (backGesture.transitionState as? NavigationEventTransitionState.InProgress)?.direction == NavigationEventTransitionState.TRANSITIONING_BACK }
    }
    DisposableEffect(playback, isPlaying, isStopDragged) {
        if (isPlaying) playback.register(stopOnBack, isStopDragged)
        onDispose { playback.unregister(stopOnBack) }
    }
    return isStopDragged
}
