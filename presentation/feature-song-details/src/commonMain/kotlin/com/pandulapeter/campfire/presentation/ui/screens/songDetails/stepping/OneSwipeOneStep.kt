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

import androidx.compose.foundation.ScrollState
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
import kotlin.math.abs

/**
 * Keeps a finger's swipe over a page to one step, as [steppedBySwipes] does a trackpad's: its fling counts from where the
 * finger took hold of the song ([RowSnapFlingBehavior.grab]), and one that has scrolled a strip to its end stops there
 * rather than pulling the next song in with what is left of it, whose turn takes a swipe of its own.
 */
@Composable
internal fun Modifier.oneSwipeOneStep(scrollState: ScrollState, stepper: SongStepper): Modifier {
    val scrolledDistance = with(LocalDensity.current) { SCROLLED_DISTANCE.toPx() }
    val hold = remember(scrollState, stepper, scrolledDistance) { StripHold(scrollState, stepper, scrolledDistance) }
    return pointerInput(hold) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press && event.changes.count { it.pressed } == 1) hold.onPressed()
            }
        }
    }.nestedScroll(hold)
}

private class StripHold(private val scrollState: ScrollState, private val stepper: SongStepper, private val scrolledDistance: Float) : NestedScrollConnection {
    private var pressedAt = 0

    /** Whether the finger has scrolled the strip, rather than wavered on its way to the song beside it. */
    private val hasScrolled get() = stepper.isAcross && abs(scrollState.value - pressedAt) > scrolledDistance

    fun onPressed() {
        pressedAt = scrollState.value
        stepper.flingBehavior.grab = SongGrab(at = pressedAt, headedTo = stepper.headedOffset ?: pressedAt)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        if (hasScrolled && source == NestedScrollSource.UserInput) Offset(available.x, 0f) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
        if (hasScrolled) Velocity(available.x, 0f) else Velocity.Zero
}

private val SCROLLED_DISTANCE = 16.dp
