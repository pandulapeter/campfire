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
import kotlin.math.sign

/**
 * Tells the swipes of a trackpad apart and what each asks for. A trackpad sends a swipe as nothing but steps of distance,
 * its momentum included, which goes on for a second or more after the fingers have left and says so nowhere. A swipe is
 * over, and the next step begins another, once
 * - no step has come for [PAUSE_MILLIS], a trackpad sending one each frame until its momentum has died down,
 * - or a shorter wait is followed by a much smaller step, the momentum cut off by fingers put down again,
 * - or the steps turn around.
 *
 * A swipe as fast as a flick is one [Move.Step], told as soon as it is known for one rather than once it ends, and all that
 * is left of it is nothing. A slower one is a [Move.Drag] by each of its steps, until it speeds up. The notches of a mouse's
 * wheel, all as large, are a step each, but no more than one in [NOTCH_MILLIS] however fast the wheel is spun.
 */
internal class SwipeReader {

    sealed interface Move {
        /** Along the screen: across it where [isAcross], else down; the other way where negative. */
        val isAcross: Boolean

        data class Step(override val isAcross: Boolean, val direction: Int) : Move

        data class Drag(override val isAcross: Boolean, val distance: Float) : Move
    }

    /** The swipe the last step belonged to, a number of its own for each. */
    var swipe = 0
        private set

    /** The way the swipe goes, null until it has gone [START_DISTANCE] one way: a swipe down drifts sideways too, in steps of their own. */
    private var isAcross: Boolean? = null
    private var travelledAcross = 0f
    private var travelledDown = 0f
    private var lastDistance = 0f
    private var lastMillis: Long? = null
    private var isNotched = false

    /** Whether the swipe is made of steps too far apart to be a trackpad's: a wheel turned slowly, which macOS makes small ones of. */
    private var isGathered = false
    private var steppedAtMillis: Long? = null

    /** What a step of the wheel at [millis] asks for, [across] and [down] being how far it scrolls in dp; null for nothing. */
    fun onWheel(millis: Long, across: Float, down: Float): Move? {
        val distance = when (isAcross) {
            true -> across
            false -> down
            null -> if (abs(across) > abs(down)) across else down
        }
        val pause = lastMillis?.let { millis - it } ?: Long.MAX_VALUE
        // What drifts off the swipe's way says nothing about it.
        if (distance == 0f && pause <= PAUSE_MILLIS) return null
        if (isNewSwipe(pause, distance)) startSwipe(millis, pause, across, down, distance) else if (distance != lastDistance) isNotched = false
        val speed = abs(distance) / pause.coerceIn(MIN_FRAME_MILLIS, MAX_FRAME_MILLIS)
        lastMillis = millis
        lastDistance = distance
        travelledAcross += if (isGathered) atLeastAThird(across) else across
        travelledDown += if (isGathered) atLeastAThird(down) else down
        val isGoingAcross = isAcross ?: (abs(travelledAcross) > abs(travelledDown))
        val travelled = if (isGoingAcross) travelledAcross else travelledDown
        if (abs(travelled) < START_DISTANCE) return null
        isAcross = isGoingAcross
        val steppedAt = steppedAtMillis
        return when {
            steppedAt != null && !(isNotched && millis - steppedAt >= NOTCH_MILLIS) -> null
            speed >= FLICK_SPEED || isGathered -> {
                steppedAtMillis = millis
                Move.Step(isAcross = isGoingAcross, direction = travelled.sign.toInt())
            }
            else -> Move.Drag(isAcross = isGoingAcross, distance = if (isGoingAcross) across else down)
        }
    }

    /** Takes the swipe for done, what is left of it asking for nothing: its drag has done all it can. */
    fun finishSwipe() {
        steppedAtMillis = lastMillis
        isNotched = false
    }

    private fun isNewSwipe(pause: Long, distance: Float) = pause > PAUSE_MILLIS ||
        isAcross != null && (distance * lastDistance < 0 || pause > CUT_OFF_MILLIS && abs(distance) < abs(lastDistance) / 2)

    private fun startSwipe(millis: Long, pause: Long, across: Float, down: Float, distance: Float) {
        // Small steps far apart only come to something together, each counting for a third of what a swipe starts by.
        isGathered = isAcross == null && pause <= SLOW_WHEEL_MILLIS
        travelledAcross = if (isGathered) atLeastAThird(travelledAcross) else 0f
        travelledDown = if (isGathered) atLeastAThird(travelledDown) else 0f
        val wasNotched = isNotched
        isNotched = maxOf(abs(across), abs(down)) >= NOTCH_DISTANCE
        val isSpun = wasNotched && isNotched && distance * lastDistance > 0
        steppedAtMillis = steppedAtMillis?.takeIf { isSpun && millis - it < NOTCH_MILLIS }
        swipe++
        isAcross = null
    }

    private fun atLeastAThird(travelled: Float) = travelled.sign * maxOf(abs(travelled), START_DISTANCE / 3)

    private companion object {
        const val PAUSE_MILLIS = 50L
        const val CUT_OFF_MILLIS = 25L
        const val SLOW_WHEEL_MILLIS = 1000L
        const val NOTCH_MILLIS = 150L
        const val MIN_FRAME_MILLIS = 8L
        const val MAX_FRAME_MILLIS = 17L
        const val START_DISTANCE = 30f

        /** What a notch goes at the least, and a trackpad's first step hardly ever, as it gathers speed. */
        const val NOTCH_DISTANCE = 40f

        /** In dp a millisecond. */
        const val FLICK_SPEED = 1.5f
    }
}
