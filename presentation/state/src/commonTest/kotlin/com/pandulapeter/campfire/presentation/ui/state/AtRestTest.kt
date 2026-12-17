/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AtRestTest {

    private val values = MutableStateFlow(0)
    private val taken = mutableListOf<Pair<Long, Int>>()

    private fun TestScope.take(duration: Long = 0) = backgroundScope.launch {
        values.atRest(REST).collect {
            taken += currentTime to it
            delay(duration)
        }
    }

    /** Sets the next [count] values, one every 300 ms. */
    private fun TestScope.change(count: Int) = repeat(count) {
        values.value++
        advanceTimeBy(300)
    }

    @Test
    fun `a burst is one value once it rests`() = runTest {
        take()
        change(5)
        advanceTimeBy(60_000)
        assertEquals(listOf(4 * 300 + REST to 5), taken)
    }

    @Test
    fun `values that never rest are taken every so often`() = runTest {
        take()
        change(100)
        assertEquals(listOf(MAXIMUM_WAIT_MILLIS, 2 * MAXIMUM_WAIT_MILLIS), taken.map { it.first / 1_000 * 1_000 })
    }

    @Test
    fun `values arriving while one is written wait for it and only the last is taken`() = runTest {
        take(duration = 5_000)
        advanceTimeBy(REST + 1)
        change(5)
        advanceTimeBy(60_000)
        assertEquals(listOf(REST to 0, REST + 5_000 + REST to 5), taken)
    }

    @Test
    fun `the last value of a flow that ends is taken`() = runTest {
        assertEquals(listOf(3), flowOf(1, 2, 3).atRest(REST).toList())
    }

    private companion object {
        const val REST = 2_000L
    }
}
