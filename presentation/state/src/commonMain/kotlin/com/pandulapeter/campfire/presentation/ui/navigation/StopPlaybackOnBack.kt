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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.delay

/**
 * Makes the first step back from the screen it is composed in [stop] what plays there ([isPlaying]) rather than leave it:
 * the back gesture, which it answers itself, and the ways back [playback] hands it. [playback] is told how far a back
 * gesture that would stop it has been dragged, for a play button that already shows what letting go does, and shows
 * playing again if the gesture is cancelled. The engine stops a few frames after it is asked to, for which the buttons go
 * on showing it stopped rather than playing once more.
 */
@Composable
fun StopPlaybackOnBack(
    playback: ScreenPlayback,
    isPlaying: Boolean,
    stop: () -> Unit,
) {
    val currentStop by rememberUpdatedState(stop)
    var isStopping by remember { mutableStateOf(false) }
    val stopOnBack = remember {
        {
            println("Back: stopped what was playing")
            isStopping = true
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
    val stopProgress = remember(backGesture) {
        {
            val dragged = (backGesture.transitionState as? NavigationEventTransitionState.InProgress)
                ?.takeIf { it.direction == NavigationEventTransitionState.TRANSITIONING_BACK }
                ?.latestEvent?.progress?.coerceAtMost(FARTHEST_DRAG)
            if (isStopping) 1f else dragged
        }
    }
    DisposableEffect(playback, isPlaying, stopProgress) {
        if (isPlaying) playback.register(stopOnBack, stopProgress)
        onDispose {
            playback.unregister(stopOnBack)
            isStopping = false
        }
    }
    if (isStopping) LaunchedEffect(Unit) {
        // Something started again before the stop was seen plays on, which its buttons must come to say.
        delay(STOP_ANSWER_MILLIS)
        isStopping = false
    }
}

private const val STOP_ANSWER_MILLIS = 1_000L

/** A gesture dragged all the way across is still not let go of, which alone is told as 1. */
private const val FARTHEST_DRAG = 0.99f
