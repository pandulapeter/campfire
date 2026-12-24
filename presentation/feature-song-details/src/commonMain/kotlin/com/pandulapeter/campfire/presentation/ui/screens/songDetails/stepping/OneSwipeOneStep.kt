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

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.rememberContentOverscrollEffect
import kotlin.math.abs

/**
 * Keeps a finger's swipe over a page to one step, as [steppedBySwipes] does a trackpad's: its fling counts from where the
 * finger took hold of the song ([RowSnapFlingBehavior.grab]), and one that has scrolled a strip to its end stops there
 * rather than pulling the next song in with what is left of it, whose turn takes a swipe of its own. What is left goes to
 * the platform's overscroll effect instead, since the strip's own is only handed what no parent has taken.
 */
@Composable
internal fun Modifier.oneSwipeOneStep(scrollState: ScrollState, stepper: SongStepper): Modifier {
    val scrolledDistance = with(LocalDensity.current) { SCROLLED_DISTANCE.toPx() }
    val effect = rememberContentOverscrollEffect()
    val hold = remember(scrollState, stepper, scrolledDistance, effect) { StripHold(scrollState, stepper, scrolledDistance, effect) }
    return overscroll(effect).pointerInput(hold) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press && event.changes.count { it.pressed } == 1) hold.onPressed()
            }
        }
    }.nestedScroll(hold)
}

internal class StripHold(
    private val scrollState: ScrollState,
    private val stepper: SongStepper,
    private val scrolledDistance: Float,
    private val effect: OverscrollEffect?,
) : NestedScrollConnection {
    private var pressedAt = 0

    /** Whether the strip has been pulled past its end and not let go since. */
    private var isPulled = false

    /** Whether the finger has scrolled the strip, rather than wavered on its way to the song beside it. */
    private val hasScrolled get() = stepper.isAcross && abs(scrollState.value - pressedAt) > scrolledDistance

    fun onPressed() {
        pressedAt = scrollState.value
        stepper.flingBehavior.grab = SongGrab(at = pressedAt, headedTo = stepper.headedOffset ?: pressedAt)
    }

    /** A finger coming back takes up the pull before the strip follows it. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (effect == null || !isPulled || source != NestedScrollSource.UserInput) return Offset.Zero
        val across = Offset(available.x, 0f)
        var left = across
        effect.applyToScroll(across, source) { remaining -> remaining.also { left = it } }
        return across - left
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!hasScrolled || source != NestedScrollSource.UserInput) return Offset.Zero
        val across = Offset(available.x, 0f)
        if (across != Offset.Zero) {
            isPulled = true
            effect?.applyToScroll(across, source) { Offset.Zero }
        }
        return across
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!isPulled && !hasScrolled) return Velocity.Zero
        val across = Velocity(available.x, 0f)
        if (isPulled || across != Velocity.Zero) {
            isPulled = false
            effect?.applyToFling(across) { Velocity.Zero }
        }
        return across
    }
}

private val SCROLLED_DISTANCE = 16.dp
