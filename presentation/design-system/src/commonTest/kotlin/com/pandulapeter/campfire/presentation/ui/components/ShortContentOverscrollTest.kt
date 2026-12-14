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

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.pandulapeter.campfire.presentation.ui.platform.OverscrollMotion
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShortContentOverscrollTest {

    @Test
    fun `content a stretch carries records how far it is pulled up`() {
        val pull = OverscrollPull()
        val effect = RecordingEffect()
        connection(effect, pull, OverscrollMotion.Stretch).pullUpBy(40f)
        assertEquals(40f, pull.towardsStart)
        assertEquals(Offset(0f, -40f), effect.applied)
    }

    @Test
    fun `content an effect leaves in place records no pull but still reaches the effect`() {
        val pull = OverscrollPull()
        val effect = RecordingEffect()
        connection(effect, pull, OverscrollMotion.None).pullUpBy(40f)
        assertEquals(0f, pull.towardsStart)
        assertEquals(Offset(0f, -40f), effect.applied)
    }

    @Test
    fun `content a bounce carries records where the rubber band draws it short of the finger`() {
        val pull = OverscrollPull()
        val effect = RecordingEffect()
        connection(effect, pull, OverscrollMotion.Bounce).apply { containerHeight = 800f }.pullUpBy(400f)
        assertEquals(bouncedOffset(-400f, 800f), -pull.towardsStart)
        assertTrue(pull.towardsStart in 100f..200f)
        assertEquals(Offset(0f, -400f), effect.applied)
    }

    @Test
    fun `a pull down at the top is undone before the content is pulled up`() {
        val pull = OverscrollPull()
        connection(RecordingEffect(), pull, OverscrollMotion.Stretch).apply {
            pullUpBy(-30f)
            pullUpBy(50f)
        }
        assertEquals(20f, pull.towardsStart)
    }

    private fun connection(effect: OverscrollEffect, pull: OverscrollPull, motion: OverscrollMotion) = ShortContentOverscroll(
        state = FittingContent,
        effect = effect,
        orientation = Orientation.Vertical,
        dispatcher = NestedScrollDispatcher(),
        scope = TestScope(),
        overscrollPull = pull,
        motion = motion,
        density = 2f,
    )

    private fun ShortContentOverscroll.pullUpBy(distance: Float) {
        onPostScroll(consumed = Offset.Zero, available = Offset(0f, -distance), source = NestedScrollSource.UserInput)
    }

    private object FittingContent : ScrollableState {
        override val isScrollInProgress = false
        override val canScrollForward = false
        override val canScrollBackward = false

        override fun dispatchRawDelta(delta: Float) = 0f

        override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) = Unit
    }

    private class RecordingEffect : OverscrollEffect {
        var applied = Offset.Zero
        override val isInProgress get() = applied != Offset.Zero

        override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
            applied += delta
            return delta
        }

        override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) = Unit
    }
}
