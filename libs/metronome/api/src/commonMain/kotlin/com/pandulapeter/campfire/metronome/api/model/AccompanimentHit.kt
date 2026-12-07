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
 * start. Its [InstrumentHit.durationMillis] is taken as given: whoever builds the loop sets it for the tempo.
 *
 * A hit plays with the beat its tick falls in, handed out as that beat is and placed in its tempo. A tick outside the
 * loop wraps into it, so a tick before the loop's start is the end of its last beat: not heard before the first pass
 * round, nor at the start the count-in leads to, and a hit moved early across any beat line belongs to the beat before.
 * Whoever humanizes a loop therefore only ever moves a hit later, never backward across a beat line.
 */
public data class AccompanimentHit(
    val tick: Int,
    val hit: InstrumentHit,
)
