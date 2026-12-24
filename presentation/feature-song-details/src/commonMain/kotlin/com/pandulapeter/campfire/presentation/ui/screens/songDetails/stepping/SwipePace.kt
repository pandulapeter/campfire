/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import kotlin.math.abs

/** How fast a swipe goes, over the last few of its steps, since single ones come late, or several as one. */
internal class SwipePace {
    private val steps = ArrayDeque<Pair<Long, Float>>()

    /** The slowest the swipe has been since it was at its fastest. */
    private var slowest = 0f
    private var fastest = 0f

    /** Takes a step of [distance] at [millis], [pause] after the last one, and tells whether the swipe goes fast again with it after having slowed down. */
    fun picksUpWith(millis: Long, pause: Long, distance: Float): Boolean {
        // A step held up holds the way of all the time it was waited for, not of the window alone.
        steps.addLast(millis to if (pause > WINDOW_MILLIS) abs(distance) * WINDOW_MILLIS / pause else abs(distance))
        while (millis - steps.first().first >= WINDOW_MILLIS) steps.removeFirst()
        val travelled = steps.fold(0f) { total, step -> total + step.second }
        if (travelled > fastest) {
            fastest = travelled
            slowest = travelled
        }
        slowest = minOf(slowest, travelled)
        return travelled >= PICKED_UP_DISTANCE && travelled >= slowest * PICKED_UP_FACTOR
    }

    /** Begins another swipe with a step already taken. */
    fun restart(millis: Long, distance: Float) {
        steps.clear()
        steps.addLast(millis to abs(distance))
        fastest = abs(distance)
        slowest = fastest
    }

    private companion object {
        const val WINDOW_MILLIS = 50L

        /** Within the window, in dp: more than the unevenness of dying momentum, less than a gentle swipe. */
        const val PICKED_UP_DISTANCE = 40f
        const val PICKED_UP_FACTOR = 3
    }
}
