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

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What plays on the screen on top - a song scrolling by itself, a click, a backing - for the ways back that reach
 * [Navigator.navigateBack] (the desktop's Escape, a gesture taken mid-transition) and for the browser's history, which
 * keeps an entry for it: a step back stops it before it leaves the screen, since Back is the nearest way to stop with an
 * instrument in hand. The screen registers how to stop it while it plays, and takes that back once it stops
 * ([StopPlaybackOnBack]); a back gesture it answers itself.
 */
class ScreenPlayback {

    private var stopPlaying by mutableStateOf<(() -> Unit)?>(null)
    private var readStopProgress by mutableStateOf<(() -> Float?)?>(null)

    val isPlaying get() = stopPlaying != null

    /**
     * How far a back gesture that would stop what plays has been dragged, from 0 to 1, for its play buttons' marks to be
     * dragged along; 1 from the step back that stops it until it has stopped; null while neither. It changes with every
     * frame of the gesture, so it is read in a `snapshotFlow` or while drawing, never while composing.
     */
    val stopProgress get() = readStopProgress?.invoke()

    /**
     * Whether a back gesture that would stop what plays is being dragged, or a step back just did: its play buttons already
     * show what letting go does, and show playing again if the gesture is cancelled ([LocalScreenPlayback]).
     */
    val isStopPreviewed by derivedStateOf { stopProgress != null }

    fun register(stop: () -> Unit, stopProgress: () -> Float?) {
        stopPlaying = stop
        readStopProgress = stopProgress
    }

    /** Takes back [stop], unless another screen has registered its own since. */
    fun unregister(stop: () -> Unit) {
        if (stopPlaying !== stop) return
        stopPlaying = null
        readStopProgress = null
    }

    fun stop() {
        stopPlaying?.invoke()
    }
}

/**
 * The app's [ScreenPlayback], for the play buttons of a click and a backing, wherever they are drawn, to read
 * [ScreenPlayback.isStopPreviewed] from; one that plays nothing outside the app.
 */
val LocalScreenPlayback = staticCompositionLocalOf { ScreenPlayback() }

/**
 * Whether this is a screen whose first step back stops what plays on it: a song, the song editor (before the question
 * about what is unsaved), the Metronome tab, or the Backing screen.
 */
internal val CampfireDestination?.stopsPlaybackOnBack
    get() = this is CampfireDestination.SongDetails || this is CampfireDestination.SongEditor ||
        this == CampfireDestination.Metronome || this == CampfireDestination.Backing
