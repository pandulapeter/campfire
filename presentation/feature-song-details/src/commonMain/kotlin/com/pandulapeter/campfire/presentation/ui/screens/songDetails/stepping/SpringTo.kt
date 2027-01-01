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

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollScope
import kotlin.math.abs
import kotlin.math.sign

/** Glides [scrollState] from [start] to rest at [target], set off at [initialVelocity], and returns the velocity left: none. */
internal suspend fun ScrollScope.springTo(scrollState: ScrollState, start: Float, target: Float, initialVelocity: Float): Float {
    val distance = target - start
    if (distance == 0f) return 0f
    // A critically damped spring that sets off at exactly its angular frequency times the distance comes to rest
    // along a plain exponential curve, which is what a decaying fling looks like. So the stiffness is picked from
    // the velocity the finger left with, within bounds: a slow release still settles in a moment, and a fast one
    // towards a divider close by does not overshoot it.
    val isTowardsTarget = initialVelocity.sign == distance.sign
    val angularFrequency = if (isTowardsTarget) (abs(initialVelocity) / abs(distance)).coerceIn(MIN_ANGULAR_FREQUENCY, MAX_ANGULAR_FREQUENCY) else MIN_ANGULAR_FREQUENCY
    val velocity = if (isTowardsTarget) initialVelocity.coerceIn(-angularFrequency * abs(distance), angularFrequency * abs(distance)) else initialVelocity
    var scrolled = 0f
    AnimationState(initialValue = 0f, initialVelocity = velocity).animateTo(
        targetValue = distance,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = angularFrequency * angularFrequency),
        sequentialAnimation = true,
    ) {
        val delta = value - scrolled
        val consumed = scrollBy(delta)
        scrolled += consumed
        // The end of the song was reached before the divider was, so there is nothing left to move.
        if (abs(delta - consumed) > 0.5f) cancelAnimation()
    }
    // The scroll keeps the fraction of a pixel a drag left it at, so the animation above, which is counted from the
    // whole pixel, can end a pixel away from the target - and a pixel of the divider the song was to rest under
    // shows. The scroll rounds its position to the pixel nearest the one asked for, so asking for the whole
    // pixels still missing lands exactly on it.
    val remainder = target - scrollState.value
    if (remainder != 0f) scrollBy(remainder)
    return 0f
}

private const val MIN_ANGULAR_FREQUENCY = 12f
private const val MAX_ANGULAR_FREQUENCY = 40f
