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

import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase

/**
 * The song's fullscreen mode as the bars around the song follow it, staged as the dock's own changes are
 * (`rememberDockStage`): what leaves fades out, the heights then glide, and what arrives fades in once they have.
 *
 * @param transition To whether the mode is on.
 * @param isWindowAnimated Whether the system is still taking the window to the size the mode gives it.
 * @param isStepControlsRoomTaken Whether the song has the room of its step controls: from when the bars have come to rest in the
 *   mode until they have come to rest outside it, so that the room changes hands as the song is laid out for that rest, and
 *   never a time of its own.
 */
internal class SongFullscreenStage(
    val transition: Transition<Boolean>,
    pagerBarShare: State<Float>,
    private val isWindowAnimated: Boolean,
    val isStepControlsRoomTaken: Boolean,
) {

    /** Whether the mode is on, or on its way to be. */
    val isFullscreen get() = transition.targetState

    /** Whether the step controls are gone from beside the song: from the way into the mode until the room is theirs again. */
    val areStepControlsInStrip get() = transition.currentState || transition.targetState

    /** How much of the setlist's pager bar's height is on the screen, from 0 to 1. */
    val pagerBarShare by pagerBarShare

    /** Whether the bars have come to rest, which the pages' grid waits for. */
    val isSettled get() = !isWindowAnimated && !transition.isRunning && transition.currentState == transition.targetState
}

/**
 * The [SongFullscreenStage] of the song details screen [destination], whose mode a back gesture leaves before the screen.
 * To be composed before whatever plays on the screen registers its own back handler, which then comes first. The mode is
 * refused while the song is drawn on ([isDrawing]), since the tools stand where its strip would.
 */
@Composable
internal fun rememberSongFullscreenStage(fullscreen: SongFullscreen, destination: CampfireDestination.SongDetails, isDrawing: Boolean): SongFullscreenStage {
    val isFullscreen = fullscreen.isOn(destination)
    // Claims the gesture, which the back stack's handler would preview the screen leaving with.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = isFullscreen && fullscreen.isOnTop,
        onBackCompleted = { fullscreen.leave() },
    )
    DisposableEffect(fullscreen, isDrawing) {
        fullscreen.isRefused = isDrawing
        onDispose { fullscreen.isRefused = false }
    }
    val windowPhase = LocalWindowPhase.current
    // A transition starts at rest, so a new one has the bars at their places as the window lands: still on their way there, they
    // would have the song laid out in the new window for them as they are, and then again for their rest.
    val transition = key(windowPhase == WindowPhase.LANDING) { updateTransition(isFullscreen) }
    val rest = remember { SongFullscreenRest(isFullscreen) }
    if (windowPhase != WindowPhase.ANIMATING) rest.isStepControlsRoomTaken = transition.currentState
    val pagerBarShare = transition.animateFloat(transitionSpec = { barGlide(isFullscreen = targetState) }) { if (it) 0f else 1f }
    val isWindowAnimated = windowPhase == WindowPhase.ANIMATING
    val isStepControlsRoomTaken = rest.isStepControlsRoomTaken
    return remember(transition, pagerBarShare, isWindowAnimated, isStepControlsRoomTaken) {
        SongFullscreenStage(transition, pagerBarShare, isWindowAnimated, isStepControlsRoomTaken)
    }
}

/** Who had the step controls' room when the window was last not animated. Not state: written while composing, which then reads it. */
private class SongFullscreenRest(var isStepControlsRoomTaken: Boolean)

/** How the bars' heights move into the mode, once what stood in them has faded out, and back out of it. */
internal fun <T> barGlide(isFullscreen: Boolean) = tween<T>(durationMillis = GLIDE_MILLIS, delayMillis = if (isFullscreen) LEAVING_MILLIS else 0)

internal const val LEAVING_MILLIS = 150
internal const val GLIDE_MILLIS = 250
internal const val ARRIVING_MILLIS = 150
