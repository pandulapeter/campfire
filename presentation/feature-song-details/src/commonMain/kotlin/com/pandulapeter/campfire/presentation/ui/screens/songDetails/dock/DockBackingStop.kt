/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * A song's backing sounding on song details (playing, counting in, or being arranged), which the dock's click button
 * stops while it does ([DockMetronomeButton]): what its mark shows ([state]) and its press ([stop]).
 */
@Immutable
internal data class DockBackingStop(val state: BackingPlayState, val stop: () -> Unit)

/** The [DockBackingStop] of [controls]' backing while one sounds, else null; recomposing only as its mark changes. */
@Composable
internal fun rememberDockBackingStop(controls: SongBackingControls?): DockBackingStop? {
    controls ?: return null
    val song by controls.playback.song.collectAsStateWithLifecycle()
    val isPlaying = controls.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat = controls.player.heardBeat.collectAsStateWithLifecycle()
    // Derived, so that a beat recomposes the button only while it changes the mark (the count-in).
    val state by remember { derivedStateOf { backingPlayStateOf(isPlaying.value, heardBeat.value) } }
    val playing = song ?: return null
    return remember(playing, state) {
        // Until the player is under way the song is still being arranged: Stop is offered from the press on.
        DockBackingStop(state = state.takeIf { it.isStoppable } ?: BackingPlayState.Starting) {
            println("Dock: backing stopped")
            controls.playback.stop(playing)
        }
    }
}
