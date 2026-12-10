/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import kotlin.math.abs

/**
 * How long a scroll of [distance] takes on a page [viewport] long when it moves as a pedal's step does: slow and even,
 * for a reader whose eyes are on the song while it moves, a screen's worth taking [STEP_MILLIS_PER_SCREEN] and none
 * quicker than [MIN_STEP_MILLIS], so that a short one is still seen to move. Song details' steps and following, and the
 * editor's Visual pane's jumps to a part, all take it.
 */
fun pedalStepMillisOf(distance: Int, viewport: Int) =
    if (viewport > 0) (STEP_MILLIS_PER_SCREEN * abs(distance) / viewport).coerceIn(MIN_STEP_MILLIS, STEP_MILLIS_PER_SCREEN) else MIN_STEP_MILLIS

private const val STEP_MILLIS_PER_SCREEN = 700
private const val MIN_STEP_MILLIS = 400
