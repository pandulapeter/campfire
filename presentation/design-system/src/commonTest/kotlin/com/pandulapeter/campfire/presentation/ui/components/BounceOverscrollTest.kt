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
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BounceOverscrollTest {

    @Test
    fun `the rubber band carries content by less than the finger and never past the container`() {
        assertEquals(0f, bouncedOffset(0f, 800f))
        assertTrue(bouncedOffset(-100f, 800f) in -100f..-50f)
        assertTrue(bouncedOffset(-100_000f, 800f) > -800f)
        assertEquals(-bouncedOffset(100f, 800f), bouncedOffset(-100f, 800f))
    }

    @Test
    fun `content let go still settles back to rest without passing it`() = runTest {
        val offsets = settled(offset = -300f, velocity = 0f)
        assertTrue(offsets.all { it in -300f..0f })
        assertEquals(0f, offsets.last())
    }

    @Test
    fun `content let go moving away goes on a little before it settles`() = runTest {
        val offsets = settled(offset = -300f, velocity = -2_000f)
        assertTrue(offsets.min() < -300f)
        assertTrue(offsets.all { it <= 0f })
        assertEquals(0f, offsets.last())
    }

    @Test
    fun `content flung back past its rest springs back from the other side`() = runTest {
        val offsets = settled(offset = -40f, velocity = 6_000f)
        assertTrue(offsets.max() > 0f)
        assertEquals(0f, offsets.last())
    }

    private suspend fun settled(offset: Float, velocity: Float) = mutableListOf<Float>().also { offsets ->
        withContext(SixtyHertz()) { settleBounce(offset = offset, velocity = velocity, density = 2f) { offsets += it } }
    }

    private class SixtyHertz : MonotonicFrameClock {
        private var time = 0L

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            time += 16_666_667L
            return onFrame(time)
        }
    }
}
