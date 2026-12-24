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

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SwipeReader.Move
import kotlin.math.sign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SwipeReaderTest {

    private val reader = SwipeReader()
    private var millis = 0L

    /** Steps in dp, each a frame after the one before. */
    private fun across(vararg distances: Float, pause: Long = FRAME) =
        distances.toList().mapIndexedNotNull { index, distance -> wheel(if (index == 0) pause else FRAME, across = distance) }

    private fun wheel(pause: Long, across: Float = 0f, down: Float = 0f): Move? {
        millis += pause
        return reader.onWheel(millis, across, down)
    }

    private fun swipe(direction: Int = 1, pause: Long = 500) = across(*SWIPE.map { it * direction }.toFloatArray(), pause = pause)

    private fun step(direction: Int) = Move.Step(isAcross = true, direction = direction)

    @Test
    fun `a swipe with all of its momentum is one step`() {
        assertEquals(listOf<Move>(step(1)), swipe())
        assertEquals(listOf<Move>(step(-1)), swipe(direction = -1))
    }

    @Test
    fun `a swipe begun after a short pause is a step of its own`() = assertEquals(listOf<Move>(step(1), step(1)), swipe() + swipe(pause = 60))

    @Test
    fun `a swipe that cuts off the momentum of the last one is a step of its own`() {
        across(10f, 60f, 200f, 300f, 280f, 260f, pause = 500)
        assertEquals(listOf<Move>(step(1)), across(10f, 60f, 200f, pause = 43))
    }

    @Test
    fun `a swipe back over the momentum of the last one is a step back`() {
        across(10f, 60f, 200f, 300f, 280f, pause = 500)
        assertEquals(listOf<Move>(step(-1)), across(-10f, -60f, -200f))
    }

    @Test
    fun `steps held up and sent as one do not start another swipe`() {
        across(10f, 60f, 100f, pause = 500)
        assertEquals(emptyList<Move>(), across(200f, 90f, pause = 40))
    }

    @Test
    fun `a slow swipe drags`() {
        val moves = across(*FloatArray(12) { 10f }, pause = 500)
        assertTrue(moves.isNotEmpty() && moves.all { it is Move.Drag && it.isAcross && it.distance == 10f }, "$moves")
    }

    @Test
    fun `a drag that speeds up is a step`() = assertEquals(step(1), across(10f, 10f, 10f, 10f, 40f, 60f, pause = 500).last { it is Move.Step })

    @Test
    fun `a swipe down that drifts sideways only goes down`() {
        val moves = SWIPE.flatMapIndexed { index, distance -> listOf(wheel(if (index == 0) 500 else 8, down = distance), wheel(8, across = 10f)) }
        assertEquals(listOf<Move>(Move.Step(isAcross = false, direction = 1)), moves.filterNotNull())
    }

    @Test
    fun `each notch of a wheel is a step`() = assertEquals(List(3) { Move.Step(isAcross = false, direction = 1) }, List(3) { wheel(200, down = 100f) })

    @Test
    fun `a wheel spun fast steps at a pace that can be followed`() {
        for (pause in listOf(20L, 60L)) {
            wheel(1000, down = 100f)
            val steps = (1..(600 / pause)).count { wheel(pause, down = 100f) != null }
            assertTrue(steps in 2..4, "$steps steps in 600 ms of notches $pause ms apart.")
        }
    }

    @Test
    fun `small notches turned slowly come to a step`() {
        for (notch in listOf(1f, 10f)) {
            millis += 5000
            assertEquals(Move.Step(isAcross = false, direction = -1), List(4) { wheel(400, down = -notch) }.firstNotNullOf { it })
        }
    }

    @Test
    fun `swipes recorded on a Mac are a step each`() {
        assertEquals(listOf(1, 1, 1, 1, -1), replayed(MacTrackpadSwipes.FIVE))
        assertEquals(listOf(1, 1, 1, 1, -1, -1, -1, -1, 1, 1), replayed(MacTrackpadSwipes.TEN_QUICK))
        assertEquals(List(5) { -1 }, replayed(MacTrackpadSwipes.FIVE_BACK))
    }

    /** The directions of the steps taken by a [recording], all of them sideways. */
    private fun replayed(recording: String): List<Int> {
        millis += 5000
        return recording.trim().split(Regex("\\s+")).mapNotNull { step ->
            val axis = step.indexOfFirst { it.isLetter() }
            val distance = step.substring(axis + 1).toFloat()
            wheel(step.substring(0, axis).toLong(), across = if (step[axis] == 'x') distance else 0f, down = if (step[axis] == 'y') distance else 0f)
        }.filterIsInstance<Move.Step>().onEach { assertTrue(it.isAcross) }.map { it.direction }
    }

    @Test
    fun `a swipe over momentum that never pauses is a step of its own`() {
        // A Windows touchpad's: no wait and no sudden drop where the fingers come down again.
        for (reached in listOf(5, 20, 60)) {
            millis += 5000
            val steps = List(4) { across(*SWIPE.take(6 + reached).toFloatArray()) }.flatten()
            assertEquals(List<Move>(4) { step(1) }, steps, "After $reached steps of momentum.")
        }
    }

    @Test
    fun `steps of momentum that a busy app gets late or as one are the same swipe`() {
        for (merged in 2..12) {
            millis += 5000
            val (before, late, after) = Triple(SWIPE.take(12), SWIPE.subList(12, 12 + merged), SWIPE.drop(12 + merged))
            val steps = across(*before.toFloatArray()) + listOfNotNull(wheel(FRAME * merged, across = late.sum())) + across(*after.toFloatArray(), pause = 27)
            assertEquals(listOf<Move>(step(1)), steps, "With $merged steps as one.")
        }
    }

    @Test
    fun `a gentle swipe over momentum that never pauses drags`() {
        across(*SWIPE.toFloatArray(), pause = 500)
        assertTrue(across(2f, 5f, 9f, 14f, 16f, 17f, 17f, 17f).any { it is Move.Drag })
    }

    private companion object {
        const val FRAME = 17L

        /** A swipe's gathering of speed and the long dying down of its momentum, as recorded. */
        val SWIPE = listOf(5f, 15f, 45f, 110f, 200f, 240f) + generateSequence(220f) { it * 0.93f }.takeWhile { it.sign * it > 1f }
    }
}
