/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.ui.navigation.ScreenPlayback
import com.pandulapeter.campfire.presentation.ui.navigation.StopPlaybackOnBack

/**
 * Whether [controller] plays anything a step back would stop: a click, a backing, or a backing still being arranged,
 * which the engine does not carry yet.
 */
@Composable
fun isSoundPlaying(controller: MetronomeController): Boolean {
    val playback by controller.metronomePlayback.collectAsStateWithLifecycle()
    val isBackingPlaying by controller.backingPlayer.isPlaying.collectAsStateWithLifecycle()
    return playback is MetronomePlayback.Playing || isBackingPlaying
}

/**
 * Makes the first step back from the Metronome tab or the Backing screen stop the click and the backing rather than leave
 * the screen, see [StopPlaybackOnBack]. It stops the engine whole (`MetronomeController.stopSound`), so a click a backing
 * joined does not play on for a second step to stop.
 */
@Composable
fun StopSoundOnBack(controller: MetronomeController, playback: ScreenPlayback) {
    StopPlaybackOnBack(playback = playback, isPlaying = isSoundPlaying(controller), stop = controller::stopSound)
}
