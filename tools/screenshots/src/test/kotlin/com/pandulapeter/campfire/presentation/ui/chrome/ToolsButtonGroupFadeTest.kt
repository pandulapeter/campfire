/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The tools' buttons, behind the navigation bar's Tools item on a phone, come and go with the tool's page when it is
 * swapped with a screen of no tool, never by a fade of their own: so they never show whole while that page is faded, nor
 * come back for a frame once it has gone.
 */
@OptIn(ExperimentalTestApi::class)
internal class ToolsButtonGroupFadeTest {

    @Test
    fun `the tools buttons leave with the tool and never come back on the way`() = runAppTest {
        val (row, shown) = openMetronome()
        val frames = transitionFrames(row) { viewModel.selectTopLevelDestination(CampfireDestination.Songs) }
        val gone = frames.indexOfFirst { !it.matches(shown) }
        assertTrue(gone >= 0, "The buttons never left.")
        val back = frames.drop(gone).indexOfFirst { it.matches(shown) }
        assertTrue(back < 0, "The buttons were drawn whole again on frame ${gone + back}, after leaving.")
    }

    @Test
    fun `the tools buttons arrive with the tool and never leave on the way`() = runAppTest {
        val (row, shown) = openMetronome()
        viewModel.selectTopLevelDestination(CampfireDestination.Songs)
        waitForIdle()
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        val frames = transitionFrames(row) { viewModel.selectTopLevelDestination(CampfireDestination.Metronome) }
        assertFalse(frames.first().matches(shown), "The buttons were drawn whole before the tool faded in.")
        val arrived = frames.indexOfFirst { it.matches(shown) }
        assertTrue(arrived >= 0, "The buttons never arrived.")
        val left = frames.drop(arrived).indexOfFirst { !it.matches(shown) }
        assertTrue(left < 0, "The buttons were gone again on frame ${arrived + left}, after arriving.")
    }

    @Test
    fun `a back gesture from a tool fades the tools buttons with it and never brings them back`() = runAppTest {
        val (row, shown) = openMetronome()
        mainClock.autoAdvance = false
        startBackGesture()
        HELD_STEPS.forEach { step ->
            mainClock.advanceTimeBy(DRAG_STEP_MILLIS)
            dragBackGesture(HELD_PROGRESS * step / HELD_STEPS.last)
        }
        mainClock.advanceTimeBy(DRAG_STEP_MILLIS)
        assertFalse(captureRow(row).matches(shown), "The buttons were drawn whole while the gesture held the tool half faded.")
        val frames = transitionFrames(row) { releaseBackGesture() }
        val back = frames.indexOfFirst { it.matches(shown) }
        assertTrue(back < 0, "The buttons were drawn whole again on frame $back, after the gesture was let go of.")
    }

    /** Opens the Metronome from the songs and lets it settle: where its buttons are and how they look there. */
    private fun AppTestScope.openMetronome(): Pair<Rect, PixelMap> {
        viewModel.selectTopLevelDestination(CampfireDestination.Metronome)
        waitForIdle()
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        val button = onNode(hasText(string(Res.string.metronome)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val row = Rect(left = 0f, top = button.top, right = windowSize.width.toFloat(), bottom = button.bottom)
        return row to captureRow(row)
    }

    /** What [row] shows on each frame after [change], the clock held, until things have long settled. */
    private fun AppTestScope.transitionFrames(row: Rect, change: () -> Unit): List<PixelMap> {
        mainClock.autoAdvance = false
        change()
        return List(TRANSITION_FRAMES) {
            mainClock.advanceTimeByFrame()
            captureRow(row)
        }.also { mainClock.autoAdvance = true }
    }

    // A transition never lets the app idle while the clock is held, so the frame is taken as drawn.
    private fun AppTestScope.captureRow(row: Rect) = runWithoutImplicitWait { captureWindow() }.toPixelMap(
        startX = row.left.roundToInt(),
        startY = row.top.roundToInt(),
        width = row.width.roundToInt(),
        height = row.height.roundToInt(),
    )

    /** Whether this shows what [other] does, pixel for pixel within a hair. */
    private fun PixelMap.matches(other: PixelMap): Boolean {
        for (x in 0 until width) for (y in 0 until height) {
            val a = this[x, y]
            val b = other[x, y]
            if (abs(a.red - b.red) > COLOR_TOLERANCE || abs(a.green - b.green) > COLOR_TOLERANCE || abs(a.blue - b.blue) > COLOR_TOLERANCE) return false
        }
        return true
    }
}

private const val SETTLE_MILLIS = 2_000L
private const val TRANSITION_FRAMES = 60
private const val DRAG_STEP_MILLIS = 30L
private val HELD_STEPS = 1..10
private const val HELD_PROGRESS = 0.5f
private const val COLOR_TOLERANCE = 0.02f
