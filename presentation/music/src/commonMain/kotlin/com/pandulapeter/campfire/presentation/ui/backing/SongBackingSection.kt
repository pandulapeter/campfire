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
 * lone rows), the lyric section sung over a grid whose directive's ordinal is [sung], the tabs [tabs] the song plays at
 * their places, or the ABC tune [tune] (its [environments] empty but for grids), and the loop's bar it starts at
 * ([firstBar], `SongGridBacking.firstBarOf`, `firstBarOfSung`, `firstBarOfTab`, or `firstBarOfTune`).
 */
@Immutable
data class SongBackingSection(
    val environments: List<Int>,
    val firstBar: Int,
    val sung: Int? = null,
    val tabs: List<Int> = emptyList(),
    val tune: Int? = null,
)

/**
 * What the play chip of the grids [environments], of the section sung over a grid [sung], of the tabs [tabs], or of the
 * tune [tune], shows while
 * the song it is in plays ([isThisSong]) or not: stop on the section being heard ([heard], the loop's bar heard: a grid's at its own
 * place, a sung section's where it is sung), and on the section a press asked for ([pending]) the wait for its first
 * bar (the arranging, the count-in, or the bar line a move waits for); play on every other, which plays the song from
 * there. So one chip at a time stops the backing, and it is the one being played: a sung section drawn more than once
 * (a chorus and its recalls) stops only on the drawing of its play heard, [occurrence] ([SongHeardBar.occurrence]; null
 * for a heading standing for every play of it).
 */
fun songSectionPlayStateOf(
    environments: List<Int>,
    isThisSong: Boolean,
    isPlaying: Boolean,
    heardBeat: MetronomeBeat?,
    heard: SongHeardBar?,
    pending: SongBackingSection?,
    sung: Int? = null,
    tabs: List<Int> = emptyList(),
    tune: Int? = null,
    occurrence: Int? = null,
): BackingPlayState = when {
    !isThisSong || !isPlaying -> BackingPlayState.Stopped
    pending != null && pending.environments == environments && pending.sung == sung && pending.tabs == tabs && pending.tune == tune -> when (val state = backingPlayStateOf(isPlaying = true, heardBeat = heardBeat)) {
        BackingPlayState.Playing -> BackingPlayState.Starting
        else -> state
    }
    // A move waits for its bar line, and the section still heard until then goes on showing stop.
    heard == null -> BackingPlayState.Stopped
    sung != null -> if (heard.sung == sung && (occurrence == null || heard.occurrence == occurrence)) BackingPlayState.Playing else BackingPlayState.Stopped
    tabs.isNotEmpty() -> if (heard.isTab && heard.sung == null && heard.environment in tabs) BackingPlayState.Playing else BackingPlayState.Stopped
    tune != null -> if (heard.isTune && heard.sung == null && heard.environment == tune) BackingPlayState.Playing else BackingPlayState.Stopped
    heard.isGridAtPlace && heard.environment in environments -> BackingPlayState.Playing
    else -> BackingPlayState.Stopped
}
