/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset

/**
 * Whether the pointer drawing a stroke is held still, within [reach] of where it came to rest. It keeps the time of the events
 * rather than one of its own; since a pointer at rest may send none, whoever awaits them awaits the next for [timeLeft] alone.
 */
internal class StrokeHold(private val reach: Float) {

    private var place: Offset? = null
    private var since = 0L
    private var latest = 0L
    private var isOver = false

    /** How many milliseconds after its last event the pointer has been held if none comes; null where nothing is waited for. */
    val timeLeft: Long? get() = if (place == null || isOver) null else since + HOLD_MILLIS - latest

    /** The pointer is at [point] at [time]; true once for every place it is held at, by the event that shows it was. */
    fun follow(point: Offset, time: Long): Boolean {
        latest = time
        val from = place
        if (from == null || (point - from).getDistance() > reach) {
            place = point
            since = time
            isOver = false
            return false
        }
        if (isOver || time - since < HOLD_MILLIS) return false
        isOver = true
        return true
    }

    /** No event came for [timeLeft]: the pointer was held, and is no longer waited for until it moves away. */
    fun runOut() {
        isOver = true
    }

    /** The pointer draws no more. */
    fun reset() {
        place = null
    }

    private companion object {
        const val HOLD_MILLIS = 500L
    }
}
