/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.navigation.LocalScreenPlayback

/** What a backing's play button shows: play, the wait for its first beat, the count-in's beat, or stop. */
@Immutable
sealed interface BackingPlayState {

    /** Nothing plays: the button starts it. */
    data object Stopped : BackingPlayState

    /**
     * Started, nothing heard yet: arranging the loop and rendering its sounds before the audio opens takes a noticeable
     * moment on every platform (up to about two thirds of a second), which a press must not seem to have been lost in.
     */
    data object Starting : BackingPlayState

    /** The count-in, its [beat] (from 1) heard: a pickup is counted on the button that started it. */
    data class CountIn(val beat: Int) : BackingPlayState

    /** The loop is heard: the button stops it. */
    data object Playing : BackingPlayState

    /** Whether the button stops the backing rather than starting it. */
    val isStoppable get() = this != Stopped
}

/**
 * The [BackingPlayState] of a backing [isPlaying] whose last heard beat is [heardBeat] (`BackingPlayer.heardBeat`): starting
 * until a beat is heard, counting in while the beats heard belong to no bar of the loop.
 */
fun backingPlayStateOf(isPlaying: Boolean, heardBeat: MetronomeBeat?): BackingPlayState = when {
    !isPlaying -> BackingPlayState.Stopped
    heardBeat == null -> BackingPlayState.Starting
    heardBeat.accompanimentBar == null -> BackingPlayState.CountIn(heardBeat.beatIndex + 1)
    else -> BackingPlayState.Playing
}

/**
 * This state as a play button shows it, mark and label alike: stopped already while a back gesture that would stop the
 * backing is dragged, and what it is again if the gesture is cancelled (`ScreenPlayback.isStopPreviewed`).
 */
@Composable
fun BackingPlayState.withStopPreviewed() = if (LocalScreenPlayback.current.isStopPreviewed) BackingPlayState.Stopped else this
