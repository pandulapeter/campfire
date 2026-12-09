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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat

/**
 * What one play chip of a song plays from: the grids its heading stands for ([environments], one grid or a section's
 * lone rows) and the loop's bar the first of them starts at ([firstBar], `SongGridBacking.firstBarOf`).
 */
@Immutable
data class SongBackingSection(
    val environments: List<Int>,
    val firstBar: Int,
)

/**
 * What the play chip of the grids [environments] shows while the song it is in plays ([isThisSong]) or not: stop on the
 * section being heard ([heardEnvironment], the grid of the loop's bar heard), and on the section a press asked for
 * ([pending]) the wait for its first bar (the arranging, the count-in, or the bar line a move waits for); play on every
 * other, which plays the song from there. So one chip at a time stops the backing, and it is the one being played.
 */
fun songSectionPlayStateOf(
    environments: List<Int>,
    isThisSong: Boolean,
    isPlaying: Boolean,
    heardBeat: MetronomeBeat?,
    heardEnvironment: Int?,
    pending: SongBackingSection?,
): BackingPlayState = when {
    !isThisSong || !isPlaying -> BackingPlayState.Stopped
    pending != null && pending.environments == environments -> when (val state = backingPlayStateOf(isPlaying = true, heardBeat = heardBeat)) {
        BackingPlayState.Playing -> BackingPlayState.Starting
        else -> state
    }
    // A move waits for its bar line, and the section still heard until then goes on showing stop.
    heardEnvironment != null && heardEnvironment in environments -> BackingPlayState.Playing
    else -> BackingPlayState.Stopped
}
