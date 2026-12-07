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
 * A hit of an [Accompaniment]'s loop, struck [tick] ticks ([Accompaniment.TICKS_PER_BEAT] a click) after the loop's
 * start. A tick outside the loop wraps into it, so that a hit moved a little early off the loop's first beat sounds at
 * the end of its last. Its [InstrumentHit.durationMillis] is taken as given: whoever builds the loop sets it for the
 * tempo.
 */
public data class AccompanimentHit(
    val tick: Int,
    val hit: InstrumentHit,
)
