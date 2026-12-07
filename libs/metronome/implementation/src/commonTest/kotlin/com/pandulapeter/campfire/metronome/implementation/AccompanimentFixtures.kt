/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice

/** An accompaniment of one track of closed hi-hats, a short drum that renders fast, struck at [ticks]. */
internal fun hiHats(vararg ticks: Int, bars: Int = 1, countInBars: Int = 0) = Accompaniment(
    tracks = listOf(
        AccompanimentTrack(
            hits = ticks.map { AccompanimentHit(tick = it, hit = InstrumentHit(notes = listOf(42), durationMillis = 100, voice = InstrumentVoice.DRUMS)) },
        ),
    ),
    bars = bars,
    countInBars = countInBars,
)

/** Every eighth of a 4/4 bar. */
internal val EIGHTHS = IntArray(8) { it * Accompaniment.TICKS_PER_BEAT / 2 }
