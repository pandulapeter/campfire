/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.runtime.MonotonicFrameClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

internal class AudienceHighlightTest {

    private val highlight = AudienceHighlight(sectionCount = 3, resting = RESTING)
    private val alphas get() = List(3, highlight::alphaOf)

    @Test
    fun `the section played stays bright while the others dim and all are bright again once nothing is`() = runOnFrames {
        assertEquals(listOf(1f, 1f, 1f), alphas)
        highlight.moveTo(listOf(1))
        assertEquals(listOf(RESTING, 1f, RESTING), alphas)
        highlight.moveTo(emptyList())
        assertEquals(listOf(1f, 1f, 1f), alphas)
    }

    @Test
    fun `a page comes in with the section played standing out already`() = runTest {
        highlight.set(listOf(0, 1))
        assertEquals(listOf(1f, 1f, RESTING), alphas)
    }

    @Test
    fun `a title belongs to no section and never dims`() = runOnFrames {
        highlight.moveTo(listOf(1))
        assertEquals(1f, highlight.alphaOf(null))
    }

    @Test
    fun `a change cut short by the next goes on from where it has got to`() = runOnFrames {
        val first = launch { highlight.moveTo(listOf(0)) }
        delay(100)
        first.cancelAndJoin()
        val reached = alphas
        assertTrue(reached[2] > RESTING && reached[2] < 1f, "The change was over or had not begun: $reached")
        val second = launch { highlight.moveTo(listOf(2)) }
        delay(1)
        alphas.zip(reached).forEach { (now, before) -> assertEquals(before, now, absoluteTolerance = 0.05f) }
        second.join()
        assertEquals(listOf(RESTING, RESTING, 1f), alphas)
    }

    private fun runOnFrames(test: suspend CoroutineScope.() -> Unit) = runTest {
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                delay(16)
                return onFrame(testScheduler.currentTime * 1_000_000)
            }
        }
        withContext(clock, test)
    }

    private companion object {
        const val RESTING = 0.5f
    }
}
