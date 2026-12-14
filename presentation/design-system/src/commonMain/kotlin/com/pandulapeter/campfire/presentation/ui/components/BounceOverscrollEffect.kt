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
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.round
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * iOS's bounce, made here rather than taken from Compose (`CupertinoOverscrollEffect`, whose rubber band, springs, and
 * timing it keeps) so that what has to stay in step with the content can ask how far it is carried ([carried]): a list's
 * pinned header held in its place, and the fade under it. Compose's own does not say, and following it from the finger
 * left the header carried away and the cards fading under the wrong place.
 *
 * [offset] is the finger's travel past the content's ends as the effect keeps it, negative upwards and leftwards, which
 * the rubber band turns into the distance the content is drawn moved ([bouncedOffset]); a drag back takes it up before
 * the content scrolls, and a fling running into an end springs back from what it had left.
 */
internal class BounceOverscrollEffect(private val density: Float) : OverscrollEffect {
    private var offset by mutableStateOf(Offset.Zero)
    /** The container's size, which the rubber band is measured against, as last measured. */
    internal var size = IntSize.Zero
    private var isVertical = true
    private var lastFlingLeftOver = 0f
    private var springJob: Job? = null

    /** How far the content is drawn moved, as placed, negative upwards and leftwards. */
    val carried: IntOffset
        get() = Offset(
            x = bouncedOffset(offset.x, size.width.toFloat()),
            y = bouncedOffset(offset.y, size.height.toFloat()),
        ).round()

    override val isInProgress get() = carried != IntOffset.Zero

    override val node: DelegatableNode = BounceNode()

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        springJob?.cancel()
        springJob = null
        if (delta.x != 0f && delta.y == 0f) isVertical = false else if (delta.y != 0f && delta.x == 0f) isVertical = true
        return when (source) {
            NestedScrollSource.UserInput -> {
                val (x, offsetX) = takenByOffset(delta.x, offset.x)
                val (y, offsetY) = takenByOffset(delta.y, offset.y)
                offset = Offset(offsetX, offsetY)
                val left = Offset(x, y)
                // What the content cannot scroll by goes into the offset again: an end reached within the same move.
                val unconsumed = left - performScroll(left)
                offset += unconsumed
                lastFlingLeftOver = 0f
                delta - unconsumed
            }
            NestedScrollSource.SideEffect -> {
                val unconsumed = delta - performScroll(delta)
                // A fling running into an end stops there and springs back from what it had left.
                lastFlingLeftOver = unconsumed.along()
                delta - unconsumed
            }
            else -> performScroll(delta)
        }
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val speed = Offset(velocity.x, velocity.y).along()
        val current = offset.along()
        val remaining = if ((speed <= 0f && current > 0f) || (speed >= 0f && current < 0f)) {
            settleTowardsRest(current, speed)
        } else {
            speed
        }
        val leftOver = remaining - performFling(remaining.toVelocity()).let { Offset(it.x, it.y).along() }
        if (lastFlingLeftOver == 0f && offset == Offset.Zero) return
        springBack(offset.along() + lastFlingLeftOver, leftOver)
    }

    /** Runs a spring that a drag coming in cancels, with the fling it belongs to, as Compose's own effect does. */
    private suspend fun springing(animation: suspend () -> Unit) {
        springJob = currentCoroutineContext()[Job]
        try {
            animation()
        } finally {
            springJob = null
        }
    }

    /**
     * A release moving back towards rest springs there when fast enough for the distance left, else eases there, and is
     * stopped where it crosses it, handing on the speed it has then, for the content's own fling.
     */
    private suspend fun settleTowardsRest(from: Float, speed: Float): Float {
        val side = sign(from)
        val fromDp = from / density
        val speedDp = speed / density
        val spec = if (abs(speedDp) >= sqrt(FLING_FROM_OVERSCROLL_STIFFNESS) * abs(fromDp)) {
            spring(stiffness = FLING_FROM_OVERSCROLL_STIFFNESS, visibilityThreshold = VISIBILITY_THRESHOLD_DP / density)
        } else {
            val fraction = (abs(fromDp) / EASE_OUT_RETURN_FULL_DURATION_DP).coerceIn(0f, 1f)
            tween<Float>(
                durationMillis = (EASE_OUT_RETURN_MIN_MILLIS + fraction * (EASE_OUT_RETURN_MAX_MILLIS - EASE_OUT_RETURN_MIN_MILLIS)).toInt(),
                easing = Easing { 1f - exp(-EASE_OUT_RETURN_DECAY_RATE * it) },
            )
        }
        var handedOn = speed
        springing {
            AnimationState(fromDp, speedDp).animateTo(targetValue = 0f, animationSpec = spec) {
                offset = (value * density).alongOffset()
                handedOn = velocity * density
                if (side != 0f && sign(value) != side) cancelAnimation()
            }
        }
        if (currentCoroutineContext().isActive) offset = Offset.Zero
        return handedOn
    }

    private suspend fun springBack(from: Float, speed: Float) {
        springing {
            AnimationState(from / density, speed / density).animateTo(
                targetValue = 0f,
                animationSpec = spring(stiffness = SPRING_BACK_STIFFNESS, visibilityThreshold = VISIBILITY_THRESHOLD_DP / density),
            ) { offset = (value * density).alongOffset() }
        }
        if (currentCoroutineContext().isActive) offset = Offset.Zero
    }

    private fun Offset.along() = if (isVertical) y else x

    private fun Float.alongOffset() = if (isVertical) Offset(0f, this) else Offset(this, 0f)

    private fun Float.toVelocity() = if (isVertical) Velocity(0f, this) else Velocity(this, 0f)

    private inner class BounceNode : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            size = IntSize(placeable.width, placeable.height)
            return layout(placeable.width, placeable.height) { placeable.placeWithLayer(carried) }
        }
    }
}

/**
 * How much of a drag of [delta] the offset takes along one axis, and what it leaves it at: a drag back towards rest is
 * taken by the offset up to rest, the rest going to the content; one further out only once the content cannot take it.
 */
private fun takenByOffset(delta: Float, offset: Float): Pair<Float, Float> {
    val moved = offset + delta
    return when {
        delta >= 0f && offset <= 0f -> if (moved > 0f) moved to 0f else 0f to moved
        delta <= 0f && offset >= 0f -> if (moved < 0f) moved to 0f else 0f to moved
        else -> 0f to moved
    }
}

/**
 * How far iOS's bounce draws content whose effect holds [offset], in a container [containerSize] long: its rubber band,
 * which follows the finger by ever less and never reaches the container's length.
 */
internal fun bouncedOffset(offset: Float, containerSize: Float): Float = if (containerSize <= 0f) {
    0f
} else {
    sign(offset) * (1f - 1f / (abs(offset) * RUBBER_BAND_COEFFICIENT / containerSize + 1f)) * containerSize
}

private const val RUBBER_BAND_COEFFICIENT = 0.55f
private const val FLING_FROM_OVERSCROLL_STIFFNESS = 300f
private const val SPRING_BACK_STIFFNESS = 120f
private const val VISIBILITY_THRESHOLD_DP = 0.5f
private const val EASE_OUT_RETURN_FULL_DURATION_DP = 120f
private const val EASE_OUT_RETURN_MIN_MILLIS = 200f
private const val EASE_OUT_RETURN_MAX_MILLIS = 400f
private const val EASE_OUT_RETURN_DECAY_RATE = 6.625f
