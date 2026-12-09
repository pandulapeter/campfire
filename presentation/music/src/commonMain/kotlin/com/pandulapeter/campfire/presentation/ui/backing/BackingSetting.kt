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
 * @param timeSignature The signature of a section [sectionTimings] names none for: a bar of the grid lasts one bar of it.
 * @param bpm The clicks a minute of such a section, which the hits' durations in milliseconds are set for.
 * @param capo The semitones every shape the grid names sounds above, see [BackingPitch].
 * @param referencePitch A4 in Hz.
 * @param countInBars Bars of clicks before the loop, passed on to the engine (`Accompaniment.countInBars`).
 * @param sectionTimings What each section is played at, in playing order: its own tempo and meter, which reach the
 *   engine at its first bar (`Accompaniment.spans`).
 */
data class BackingSetting(
    val timeSignature: TimeSignature,
    val bpm: Int,
    val capo: Int = 0,
    val referencePitch: Int = 440,
    val countInBars: Int = 0,
    val sectionTimings: List<BackingSectionTiming> = emptyList(),
)

/** The [timeSignature] and the [bpm] (clicks a minute) one section of a backing plays in. */
data class BackingSectionTiming(val timeSignature: TimeSignature, val bpm: Int)
