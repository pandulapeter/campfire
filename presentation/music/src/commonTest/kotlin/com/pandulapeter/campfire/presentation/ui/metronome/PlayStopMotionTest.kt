/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The play and stop mark moved by presses and by a back gesture, on virtual frames. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PlayStopMotionTest {

    @Test
    fun `a back gesture drags the mark and letting go plays the turn on`() = runMotionTest {
        show(isPlaying = false, stopProgress = 0f)
        rest()
        assertEquals(PlayStopPose(turn = -90f, morph = 1f), motion.pose)
        show(isPlaying = false, stopProgress = 0.5f)
        rest()
        val dragged = motion.pose
        assertTrue(dragged.turn > -90f && dragged.turn < 0f, "The gesture did not turn the mark: $dragged")
        show(isPlaying = false, stopProgress = 1f)
        frame()
        assertTrue(motion.pose.turn >= dragged.turn, "The mark went back as the gesture was let go of.")
        show(isPlaying = false, stopProgress = null)
        frame()
        val before = motion.pose.turn
        frame()
        assertTrue(motion.pose.turn > before, "The mark stood still once the sound had stopped.")
        rest()
        assertEquals(PlayStopPose.atRest(isPlaying = false), motion.pose)
    }

    @Test
    fun `a back gesture called off winds the mark back the way it came`() = runMotionTest {
        show(isPlaying = false, stopProgress = 0.3f)
        rest()
        show(isPlaying = false, stopProgress = 0.7f)
        rest()
        val dragged = motion.pose
        show(isPlaying = false, stopProgress = null)
        frame()
        assertEquals(dragged, motion.pose, "The mark went on before it went back.")
        show(isPlaying = true, stopProgress = null)
        val turns = buildList {
            repeat(20) {
                frame()
                add(motion.pose.turn)
            }
        }
        assertEquals(turns.sortedDescending(), turns)
        assertEquals(PlayStopPose(turn = -90f, morph = 1f), motion.pose)
        // The next press turns it a quarter on as ever.
        show(isPlaying = false, stopProgress = null)
        rest()
        assertEquals(PlayStopPose.atRest(isPlaying = false), motion.pose)
    }

    @Test
    fun `a second press midway goes on from where the mark is`() = runMotionTest {
        show(isPlaying = false, stopProgress = null)
        repeat(8) { frame() }
        val midway = motion.pose
        assertTrue(midway.turn > -90f && midway.turn < 0f, "The mark was not midway: $midway")
        show(isPlaying = true, stopProgress = null)
        assertEquals(midway, motion.pose)
        rest()
        assertEquals(PlayStopPose.atRest(isPlaying = true), motion.pose)
    }

    private fun runMotionTest(block: suspend MotionTest.() -> Unit) = runTest { MotionTest(this).apply { block() }.end() }

    /** A mark playing, at rest, each [show] cancelling the one before as the composition's does. */
    private class MotionTest(private val scope: TestScope) {
        val motion = PlayStopMotion(isPlaying = true)
        private var job: Job? = null

        fun show(isPlaying: Boolean, stopProgress: Float?) {
            job?.cancel()
            job = scope.launch { withContext(VirtualFrameClock(scope)) { motion.show(isPlaying, stopProgress) } }
            scope.testScheduler.runCurrent()
        }

        fun frame() {
            scope.advanceTimeBy(FRAME_MILLIS)
            scope.testScheduler.runCurrent()
        }

        fun rest() = scope.advanceTimeBy(1_000L)

        fun end() = job?.cancel()
    }

    private class VirtualFrameClock(private val scope: TestScope) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(FRAME_MILLIS)
            return onFrame(scope.currentTime * 1_000_000L)
        }
    }

    private companion object {
        const val FRAME_MILLIS = 16L
    }
}
