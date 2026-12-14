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

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BounceOverscrollEffectTest {

    @Test
    fun `the rubber band carries content by less than the finger and never past the container`() {
        assertEquals(0f, bouncedOffset(0f, 800f))
        assertTrue(bouncedOffset(-100f, 800f) in -100f..-50f)
        assertTrue(bouncedOffset(-100_000f, 800f) > -800f)
        assertEquals(-bouncedOffset(100f, 800f), bouncedOffset(-100f, 800f))
    }

    @Test
    fun `a drag past the end carries the content by the rubber band`() {
        val effect = effect()
        effect.drag(-400f) { Offset.Zero }
        assertEquals(bouncedOffset(-400f, 800f).roundToInt(), effect.carried.y)
        assertTrue(effect.isInProgress)
    }

    @Test
    fun `a drag back is taken by the bounce before the content scrolls`() {
        val effect = effect()
        effect.drag(-400f) { Offset.Zero }
        var scrolled = Offset.Zero
        effect.drag(300f) { scrolled += it; it }
        assertEquals(Offset.Zero, scrolled)
        assertEquals(bouncedOffset(-100f, 800f).roundToInt(), effect.carried.y)
        effect.drag(150f) { scrolled += it; it }
        assertEquals(Offset(0f, 50f), scrolled)
        assertFalse(effect.isInProgress)
    }

    @Test
    fun `content let go still springs back to rest without passing it`() = runTest {
        val effect = effect()
        effect.drag(-400f) { Offset.Zero }
        val carried = effect.settled(Velocity.Zero)
        assertTrue(carried.all { it <= 0 })
        assertEquals(0, carried.last())
    }

    @Test
    fun `content let go moving away goes on a little before it springs back`() = runTest {
        val effect = effect()
        effect.drag(-400f) { Offset.Zero }
        val before = effect.carried.y
        val carried = effect.settled(Velocity(0f, -3_000f))
        assertTrue(carried.min() < before)
        assertEquals(0, carried.last())
    }

    @Test
    fun `a fling running into the end springs back from what it had left`() = runTest {
        val effect = effect()
        effect.drag(-1f) { it }
        effect.applyToScroll(Offset(0f, -200f), NestedScrollSource.SideEffect) { Offset(0f, -50f) }
        assertFalse(effect.isInProgress)
        val carried = effect.settled(Velocity(0f, -1_000f))
        assertTrue(carried.min() < 0)
        assertEquals(0, carried.last())
    }

    private fun effect() = BounceOverscrollEffect(density = 2f).apply { size = IntSize(400, 800) }

    private fun BounceOverscrollEffect.drag(distance: Float, scroll: (Offset) -> Offset) {
        applyToScroll(Offset(0f, distance), NestedScrollSource.UserInput, scroll)
    }

    private suspend fun BounceOverscrollEffect.settled(velocity: Velocity) = mutableListOf<Int>().also { carried ->
        withContext(SixtyHertz { carried += this.carried.y }) { applyToFling(velocity) { Velocity.Zero } }
        carried += this.carried.y
    }

    private class SixtyHertz(private val afterFrame: () -> Unit) : MonotonicFrameClock {
        private var time = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            time += 16_666_667L
            return onFrame(time).also { afterFrame() }
        }
    }
}
