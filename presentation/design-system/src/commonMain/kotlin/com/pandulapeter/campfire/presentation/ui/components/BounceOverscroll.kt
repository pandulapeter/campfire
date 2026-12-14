/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * How far iOS's bounce draws content whose effect holds [offset] (the finger's travel past the content's end, as
 * Compose's `CupertinoOverscrollEffect` keeps it), in a container [containerSize] long: its rubber band, which never
 * reaches the container's length. The effect does not say where it has drawn the content, so what has to stay in step
 * with the cards (the fade under the list's header) works it out the same way; a fade following the finger itself
 * would cover cards still well below the header.
 */
internal fun bouncedOffset(offset: Float, containerSize: Float): Float = if (containerSize <= 0f) {
    0f
} else {
    sign(offset) * (1f - 1f / (abs(offset) * RUBBER_BAND_COEFFICIENT / containerSize + 1f)) * containerSize
}

/**
 * Settles [offset] back to nothing as iOS's bounce settles its own once the finger lets go with [velocity] (pixels per
 * second along the same axis), reporting every frame's value to [onOffset]: a release moving back towards the content's
 * rest springs or eases there, stopped where it crosses it, and whatever is left over springs back from the other side.
 * The same curves on the same clock keep what follows the content in step with it to the frame.
 */
internal suspend fun settleBounce(offset: Float, velocity: Float, density: Float, onOffset: (Float) -> Unit) {
    // The effect works in dp, so its tween's length and its springs' thresholds are measured as it measures them.
    var value = offset / density
    var speed = velocity / density
    val threshold = 0.5f / density
    if ((speed <= 0f && value > 0f) || (speed >= 0f && value < 0f)) {
        val side = sign(value)
        val spec = if (abs(speed) >= sqrt(FLING_FROM_OVERSCROLL_STIFFNESS) * abs(value)) {
            spring(stiffness = FLING_FROM_OVERSCROLL_STIFFNESS, visibilityThreshold = threshold)
        } else {
            val fraction = (abs(value) / EASE_OUT_RETURN_FULL_DURATION_DP).coerceIn(0f, 1f)
            tween<Float>(
                durationMillis = (EASE_OUT_RETURN_MIN_MILLIS + fraction * (EASE_OUT_RETURN_MAX_MILLIS - EASE_OUT_RETURN_MIN_MILLIS)).toInt(),
                easing = Easing { 1f - exp(-EASE_OUT_RETURN_DECAY_RATE * it) },
            )
        }
        var hasCrossed = false
        AnimationState(value, speed).animateTo(targetValue = 0f, animationSpec = spec) {
            value = this.value
            speed = velocity
            onOffset(value * density)
            if (sign(value) != side) {
                hasCrossed = true
                cancelAnimation()
            }
        }
        if (!hasCrossed) {
            onOffset(0f)
            return
        }
    }
    AnimationState(value, speed).animateTo(
        targetValue = 0f,
        animationSpec = spring(stiffness = SPRING_IN_THE_END_STIFFNESS, visibilityThreshold = threshold),
    ) { onOffset(this.value * density) }
    onOffset(0f)
}

private const val RUBBER_BAND_COEFFICIENT = 0.55f
private const val FLING_FROM_OVERSCROLL_STIFFNESS = 300f
private const val SPRING_IN_THE_END_STIFFNESS = 120f
private const val EASE_OUT_RETURN_FULL_DURATION_DP = 120f
private const val EASE_OUT_RETURN_MIN_MILLIS = 200f
private const val EASE_OUT_RETURN_MAX_MILLIS = 400f
private const val EASE_OUT_RETURN_DECAY_RATE = 6.625f
