/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

/**
 * A stretch of an [Accompaniment]'s loop in one meter and one tempo, from its [firstBar] to the next span's first bar or
 * the loop's end: the engine switches the click's timing at that bar line (the beats, their accents, and the frames of
 * their ticks, as an update from the next bar does), so the clicks, the hits, and the beats heard follow it.
 *
 * @param firstBar The loop's bar it starts at, from 0.
 * @param timeSignature How many clicks each of its bars lasts, and their default accents.
 * @param bpm Its clicks a minute, coerced into [MetronomePattern.BPM_RANGE].
 */
public data class AccompanimentSpan(
    val firstBar: Int,
    val timeSignature: TimeSignature,
    val bpm: Int,
)
