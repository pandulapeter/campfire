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

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest

internal class SongDragBoundsTest {

    private val scrollState = ScrollState(1000)
    private val flingBehavior = RowSnapFlingBehavior(scrollState, exponentialDecay(), NoFling).apply {
        onRowsPlaced(SongRows(stepOffsets = listOf(0, 1000, 2000), isAcross = true), viewport = IntSize(1000, 1000))
    }
    private val effect = PullingEffect()
    private val bounds = SongDragBounds(scrollState, SongStepper(scrollState, flingBehavior), scrolledDistance = 16f, effect = effect)

    private fun dragPastTheEnd() {
        bounds.takeHold()
        scrollState.dispatchRawDelta(1000f)
        assertEquals(Offset(-50f, 0f), bounds.onPostScroll(Offset.Zero, Offset(-50f, 0f), NestedScrollSource.UserInput))
    }

    @Test
    fun `what a finger has left at the end of the strip it scrolled overshoots rather than turning the song`() {
        dragPastTheEnd()
        assertEquals(-50f, effect.pulled)
    }

    @Test
    fun `a finger coming back takes up the overshoot before the strip follows`() {
        dragPastTheEnd()
        assertEquals(Offset(50f, 0f), bounds.onPreScroll(Offset(80f, 0f), NestedScrollSource.UserInput))
        assertEquals(0f, effect.pulled)
    }

    @Test
    fun `the overshoot is let go with the finger`() = runTest {
        dragPastTheEnd()
        bounds.onPostFling(Velocity.Zero, Velocity(-900f, 0f))
        assertEquals(0f, effect.pulled)
        assertEquals(Offset.Zero, bounds.onPreScroll(Offset(80f, 0f), NestedScrollSource.UserInput))
    }

    @Test
    fun `a swipe begun at the end of the strip is left to the next song`() {
        bounds.takeHold()
        assertEquals(Offset.Zero, bounds.onPostScroll(Offset.Zero, Offset(-50f, 0f), NestedScrollSource.UserInput))
        assertEquals(0f, effect.pulled)
    }

    @Test
    fun `a drag goes no further than a step from where the finger took hold`() {
        scrollState.dispatchRawDelta(-1000f)
        flingBehavior.isCapped = true
        bounds.takeHold()
        val reach = assertNotNull(flingBehavior.dragReach(1))
        assertEquals(Offset(reach - 300f, 0f), bounds.onPreScroll(Offset(-300f, 0f), NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, bounds.onPreScroll(Offset(300f, 0f), NestedScrollSource.UserInput))
        flingBehavior.isCapped = false
        assertEquals(Offset.Zero, bounds.onPreScroll(Offset(-300f, 0f), NestedScrollSource.UserInput))
    }

    @Test
    fun `a screen reader scrolls as far as it likes once the finger has let go`() {
        scrollState.dispatchRawDelta(-1000f)
        flingBehavior.isCapped = true
        bounds.takeHold()
        bounds.letGo()
        assertEquals(Offset.Zero, bounds.onPreScroll(Offset(-900f, 0f), NestedScrollSource.UserInput))
    }

    /** Pulled by what the content leaves, and let back first by a drag the other way, as the platforms' effects are. */
    private class PullingEffect : OverscrollEffect {
        var pulled = 0f
        override val isInProgress get() = pulled != 0f

        override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
            val taken = if (pulled * delta.x < 0) delta.x.coerceIn(-abs(pulled), abs(pulled)) else 0f
            pulled += taken
            val left = Offset(delta.x - taken, 0f)
            pulled += (left - performScroll(left)).x
            return delta
        }

        override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
            pulled = 0f
        }
    }

    private object NoFling : FlingBehavior {
        override suspend fun ScrollScope.performFling(initialVelocity: Float) = initialVelocity
    }
}
