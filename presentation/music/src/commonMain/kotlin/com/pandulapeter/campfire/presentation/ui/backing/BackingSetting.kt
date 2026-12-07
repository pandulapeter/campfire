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

import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * What a backing is played at, besides its grid and its style.
 *
 * @param timeSignature The loop's one signature, the click's: a bar of the grid lasts one bar of it.
 * @param bpm The clicks a minute, which the hits' durations in milliseconds are set for.
 * @param capo The semitones every shape the grid names sounds above, see [BackingPitch].
 * @param referencePitch A4 in Hz.
 * @param countInBars Bars of clicks before the loop, passed on to the engine (`Accompaniment.countInBars`).
 */
data class BackingSetting(
    val timeSignature: TimeSignature,
    val bpm: Int,
    val capo: Int = 0,
    val referencePitch: Int = 440,
    val countInBars: Int = 0,
)
