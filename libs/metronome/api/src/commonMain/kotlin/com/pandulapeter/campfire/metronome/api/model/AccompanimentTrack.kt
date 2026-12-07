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
 * One part of an [Accompaniment]: the hits of one instrument, at one level.
 *
 * @param level From 0 to 1, multiplied into every hit's own level, so that a mixer's fader changes nothing else; at 0
 *   the track is muted.
 */
public data class AccompanimentTrack(
    val hits: List<AccompanimentHit>,
    val level: Float = 1f,
)
