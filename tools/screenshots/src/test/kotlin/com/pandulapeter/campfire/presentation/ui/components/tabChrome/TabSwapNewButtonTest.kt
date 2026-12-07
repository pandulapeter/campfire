/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.tabChrome

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class TabSwapNewButtonTest {

    /** The Metronome's play button stands on the New button's spot, so the two are one filled circle, only the icon crossing. */
    @Test
    fun `the New button stays one filled circle while Songs is swapped for the Metronome`() = runAppTest {
        val button = onNodeWithContentDescription(string(Res.string.songs_new_song)).fetchSemanticsNode().boundsInRoot
        // Inside the circle, clear of both icons.
        val probe = Offset(button.left + button.width * PROBE_FRACTION, button.center.y)
        val filled = captureWindow().colorAt(probe)
        mainClock.autoAdvance = false
        // The Tools item opens the first tool, the Metronome.
        onNode(hasText(string(Res.string.tools)) and hasClickAction()).performTouchInput { click() }
        repeat(SWAP_FRAMES) { frame ->
            mainClock.advanceTimeBy(FRAME_MILLIS)
            val color = captureWindow().colorAt(probe)
            assertTrue(color.isCloseTo(filled), "The circle was $color rather than $filled on frame $frame of the swap.")
        }
    }

    /** Both lists have the same New button at the same spot, so nothing of it may change on any frame of their swap. */
    @Test
    fun `the New button stays as it is while Songs is swapped for Setlists`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST)) {
        val button = onNodeWithContentDescription(string(Res.string.songs_new_song)).fetchSemanticsNode().boundsInRoot
        val probes = listOf(
            Offset(button.left + button.width * PROBE_FRACTION, button.center.y),
            button.center,
        )
        val before = captureWindow().let { window -> probes.map { window.colorAt(it) } }
        mainClock.autoAdvance = false
        onNode(hasText(string(Res.string.setlists)) and hasClickAction()).performTouchInput { click() }
        repeat(SWAP_FRAMES) { frame ->
            mainClock.advanceTimeBy(FRAME_MILLIS)
            val window = captureWindow()
            probes.forEachIndexed { index, probe ->
                val color = window.colorAt(probe)
                assertTrue(color.isCloseTo(before[index]), "The button was $color rather than ${before[index]} at $probe on frame $frame of the swap.")
            }
        }
    }

    /**
     * The button's edge is drawn partly over the list's background, so a button drawn twice, in the overlay and again on
     * its fading screen, would be more opaque there than the one drawn once before the swap.
     */
    @Test
    fun `mid swap the New button is drawn once, over both screens`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST)) {
        val button = onNodeWithContentDescription(string(Res.string.songs_new_song)).fetchSemanticsNode().boundsInRoot
        val probes = (-EDGE_PROBES..EDGE_PROBES).map { Offset(button.left + it, button.center.y) }
        val before = captureWindow().let { window -> probes.map { window.colorAt(it) } }
        mainClock.autoAdvance = false
        onNode(hasText(string(Res.string.setlists)) and hasClickAction()).performTouchInput { click() }
        repeat(SWAP_FRAMES) { frame ->
            mainClock.advanceTimeBy(FRAME_MILLIS)
            val window = captureWindow()
            probes.forEachIndexed { index, probe ->
                val color = window.colorAt(probe)
                assertTrue(color.isCloseTo(before[index]), "The button's edge was $color rather than ${before[index]} at $probe on frame $frame of the swap.")
            }
        }
    }

    /**
     * Switching tabs again mid-swap turns the copies around: one composed a few frames ago, whose screen is not drawn yet,
     * may become the copy being left, and one being left may meet a new copy being opened. On the desktop the button
     * stands at the top on every tab but Setlists, so these three are switched among, the second switch landing at
     * several points of the first swap; the circle must stay filled on every frame.
     */
    @Test
    fun `the New button stays filled when the tabs are switched again mid swap`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        val button = onNodeWithContentDescription(string(Res.string.songs_new_song)).fetchSemanticsNode().boundsInRoot
        val probe = Offset(button.left + button.width * PROBE_FRACTION, button.center.y)
        val filled = captureWindow().colorAt(probe)
        val tabs = listOf(Res.string.songs, Res.string.metronome, Res.string.tuner).map { hasText(string(it)) and hasClickAction() }
        mainClock.autoAdvance = false
        val failures = mutableListOf<String>()
        for (first in tabs) for (second in tabs - first) for (third in tabs - second) {
            INTERRUPTION_FRAMES.forEach { interruptedAt ->
                onNode(first).performTouchInput { click() }
                mainClock.advanceTimeBy(SETTLE_MILLIS)
                onNode(second).performTouchInput { click() }
                repeat(SWAP_FRAMES) { frame ->
                    if (frame == interruptedAt) onNode(third).performTouchInput { click() }
                    mainClock.advanceTimeBy(FRAME_MILLIS)
                    val color = captureWindow().colorAt(probe)
                    if (!color.isCloseTo(filled)) failures += "${tabs.indexOf(first)} > ${tabs.indexOf(second)} > ${tabs.indexOf(third)} at $interruptedAt, frame $frame: $color"
                }
            }
        }
        assertTrue(failures.isEmpty(), "The circle was not filled on ${failures.size} frames:\n${failures.joinToString("\n")}")
    }

    private fun ImageBitmap.colorAt(offset: Offset) = toPixelMap(startX = offset.x.roundToInt(), startY = offset.y.roundToInt(), width = 1, height = 1)[0, 0]

    private fun Color.isCloseTo(other: Color) =
        abs(red - other.red) < TOLERANCE && abs(green - other.green) < TOLERANCE && abs(blue - other.blue) < TOLERANCE
}

private const val TWO_SONGS_SETLIST = "campfire_tests-two_songs.setlist.json"
private const val PROBE_FRACTION = 0.2f
private const val FRAME_MILLIS = 16L
private const val SWAP_FRAMES = 40
private const val TOLERANCE = 0.03f
private const val EDGE_PROBES = 2
private val INTERRUPTION_FRAMES = listOf(1, 3, 5, 8)
private const val SETTLE_MILLIS = 2_000L
