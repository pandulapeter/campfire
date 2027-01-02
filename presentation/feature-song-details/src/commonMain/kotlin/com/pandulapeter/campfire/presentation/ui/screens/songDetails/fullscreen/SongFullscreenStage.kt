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

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState

/**
 * The song's fullscreen mode as the bars around the song follow it, all at once: they and the dock glide as the song's sections
 * do ([barGlide]), which set off in the same frame for their places among the bars at rest ([PagesRoom]).
 *
 * @param transition To whether the mode is on.
 * @param isWindowAnimated Whether the system is still taking the window to the size the mode gives it.
 * @param isStepControlsRoomTaken Whether the song has the room of its step controls, which changes hands as the song is laid out
 *   for the bars' rest, and never at a time of its own: with the mode, or where the window is animated along, once it has landed.
 * @param pagesRoom What the bars tell their heights to, for the pages between them.
 */
internal class SongFullscreenStage(
    val transition: Transition<Boolean>,
    pagerBarShare: State<Float>,
    val isWindowAnimated: Boolean,
    val isStepControlsRoomTaken: Boolean,
    val pagesRoom: PagesRoom,
) {

    /** Whether the mode is on, or on its way to be. */
    val isFullscreen get() = transition.targetState

    /** Whether the step controls are gone from beside the song: from the way into the mode until the room is theirs again. */
    val areStepControlsInStrip get() = isFullscreen || isStepControlsRoomTaken

    /** How much of the setlist's pager bar's height is on the screen, from 0 to 1. */
    val pagerBarShare by pagerBarShare

    /** What the pages are to be laid out for instead of the room they have now, null where they have what they are to keep. */
    val rest get() = pagesRoom.rest.takeIf { !isWindowAnimated }

    /** The padding the pages have for that, null where they are to keep what they have. */
    @Composable
    fun restPaddingOf(contentPadding: PaddingValues) = if (isWindowAnimated) null else pagesRoom.restPaddingOf(contentPadding)

    /**
     * Whether the song can be laid out for where the bars and the [dock] come to rest: on their way there with the mode it can at
     * once, unless the window is yet to get its size; a dock changing by itself it waits for.
     */
    fun isSettledBeside(dock: SongDockState) = !isWindowAnimated && (dock.isSettled || rest != null)
}

/**
 * The [SongFullscreenStage] of the song details screen [destination] with its [dock] and, in a setlist, its pager bar, whose mode a back gesture leaves before the screen.
 * To be composed before whatever plays on the screen registers its own back handler, which then comes first.
 */
@Composable
internal fun rememberSongFullscreenStage(
    fullscreen: SongFullscreen,
    destination: CampfireDestination.SongDetails,
    dock: SongDockState,
    hasPagerBar: Boolean,
): SongFullscreenStage {
    val isFullscreen = fullscreen.isOn(destination)
    // Claims the gesture, which the back stack's handler would preview the screen leaving with.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = isFullscreen && fullscreen.isOnTop,
        onBackCompleted = { fullscreen.leave() },
    )
    val windowPhase = LocalWindowPhase.current
    // A transition starts at rest, so a new one has the bars at their places as the window lands: still on their way there, they
    // would have the song laid out in the new window for them as they are, and then again for their rest.
    val transition = key(windowPhase == WindowPhase.LANDING) { updateTransition(isFullscreen) }
    val rest = remember { SongFullscreenRest(isFullscreen) }
    if (windowPhase != WindowPhase.ANIMATING) rest.isStepControlsRoomTaken = isFullscreen
    val pagerBarShare = transition.animateFloat(transitionSpec = { barGlide() }) { if (it) 0f else 1f }
    val isWindowAnimated = windowPhase == WindowPhase.ANIMATING
    val isStepControlsRoomTaken = rest.isStepControlsRoomTaken
    val areBarsAtRest = !transition.isRunning && transition.currentState == transition.targetState
    val pagesRoom = remember { PagesRoom() }
    val isAtRest = areBarsAtRest && dock.isSettled
    pagesRoom.follow(isFullscreen = isFullscreen, isAtRest = isAtRest, dock = dock.extent, hasPagerBar = hasPagerBar)
    LaunchedEffect(isAtRest) { if (isAtRest) pagesRoom.release() }
    return remember(transition, pagerBarShare, isWindowAnimated, isStepControlsRoomTaken) {
        SongFullscreenStage(transition, pagerBarShare, isWindowAnimated, isStepControlsRoomTaken, pagesRoom)
    }
}

/** Who had the step controls' room when the window was last not animated. Not state: written while composing, which then reads it. */
private class SongFullscreenRest(var isStepControlsRoomTaken: Boolean)

/**
 * How the bars' heights and the dock move into the mode and back out of it: on the spring the song's sections glide on, so that
 * the page moving under its bar and the sections moving in the page add up to one glide.
 */
internal fun <T> barGlide(visibilityThreshold: T? = null) = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = visibilityThreshold)
