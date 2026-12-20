/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.confirm
import com.pandulapeter.campfire.presentation.resources.onboarding_skip
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_layout_title
import com.pandulapeter.campfire.presentation.ui.firstRun.HOUSE_TITLE
import com.pandulapeter.campfire.presentation.ui.theme.CampfireColorScheme
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The halo around a song's backing button: there once the button is, for as long as the song is read without its
 * backing played, then drained by the button's first press and never drawn again, a restart included. The halo never
 * rests while it shows, so the clock is stepped by hand once a song is open. The song's text, and with it whether its
 * backing plays every section, reaches the page on the app's own main thread, in real time however the test's clock
 * stands, and the halo waits for it: so the test steps the clock until the halo is there (or, on a song it must not come
 * back to, until the page has its backing, whose sections' play chips are drawn from the same reading).
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingInvitationTest {

    @Test
    fun `on a fresh install the backing’s halo stays until its button is first pressed and never comes back`() = runAppTest(
        isFirstRun = true,
        isPlayInvitationShown = true,
    ) {
        onNode(hasText(string(Res.string.onboarding_skip)) and hasClickAction()).performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(houseCard()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertHaloUntilPlayed(isFirstSong = true)
    }

    @Test
    fun `the backing’s halo stays until its button is first pressed and never comes back`() = runAppTest(isPlayInvitationShown = true) {
        assertHaloUntilPlayed()
    }

    /** Where [isFirstSong] of a fresh install, the layout question asked over it is answered before the halo is looked at. */
    private fun AppTestScope.assertHaloUntilPlayed(isFirstSong: Boolean = false) {
        mainClock.autoAdvance = false
        tapAndStep(houseCard())
        if (isFirstSong) {
            onNodeWithText(string(Res.string.song_layout_title)).assertExists()
            tapAndStep(hasText(string(Res.string.confirm)) and hasClickAction())
        }
        stepUntilHaloAppears()
        // Past the halo's growing out of the button.
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        val early = probeColor()
        // Long after, the halo still there.
        repeat(LONG_WAIT_STEPS) { mainClock.advanceTimeBy(SETTLE_MILLIS) }
        val late = probeColor()
        tapAndStep(playButton())
        tapAndStep(pauseButton())
        val drained = probeColor()
        assertFalse(early.isCloseTo(drained), "The backing's halo was not there once its button was ($early, $drained after playing).")
        assertFalse(late.isCloseTo(drained), "The backing's halo went before its button was pressed ($late, $drained after playing).")
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedPreferences()["isSongBackingPlayed"]?.jsonPrimitive?.content == "true" }

        restart()
        mainClock.autoAdvance = false
        tapAndStep(houseCard())
        stepUntilBackingRead()
        repeat(LONG_WAIT_STEPS) { mainClock.advanceTimeBy(SETTLE_MILLIS) }
        val reopened = probeColor()
        assertTrue(reopened.isCloseTo(drained), "The backing's halo came back after a restart ($reopened, $drained expected).")
        mainClock.autoAdvance = true
    }

    private fun AppTestScope.tapAndStep(matcher: SemanticsMatcher) {
        onNode(matcher).performTouchInput { click() }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
    }

    /** Steps the clock a frame at a time until the halo shows beside the button, the screen's own background no longer. */
    private fun AppTestScope.stepUntilHaloAppears() = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        mainClock.advanceTimeByFrame()
        probeColor().let { probe -> SCREEN_BACKGROUNDS.none { probe.isCloseTo(it) } }
    }

    /** Steps the clock a frame at a time until the page has read its backing, which happens off the main thread. */
    private fun AppTestScope.stepUntilBackingRead() = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        mainClock.advanceTimeByFrame()
        onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
    }

    /** Beside the backing's button, toward the window's middle, where the halo is at its deepest, clear of the button. */
    private fun AppTestScope.probeColor(): Color {
        val button = onNode(playButton() or pauseButton() or resumeButton()).fetchSemanticsNode().boundsInRoot
        val probe = Offset(button.left - PROBE_GAP, button.center.y)
        return captureWindow().toPixelMap(startX = probe.x.roundToInt(), startY = probe.y.roundToInt(), width = 1, height = 1)[0, 0]
    }

    private fun houseCard() = hasText(HOUSE_TITLE) and hasClickAction()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and hasClickAction()

    private fun AppTestScope.pauseButton() = hasContentDescription(string(Res.string.song_details_backing_pause)) and hasClickAction()

    private fun AppTestScope.resumeButton() = hasContentDescription(string(Res.string.song_details_backing_resume)) and hasClickAction()

    private fun Color.isCloseTo(other: Color) =
        abs(red - other.red) <= TOLERANCE && abs(green - other.green) <= TOLERANCE && abs(blue - other.blue) <= TOLERANCE
}

/** The screen's background in each theme, which the halo tints wherever it is drawn. */
private val SCREEN_BACKGROUNDS = listOf(CampfireColorScheme.light.background, CampfireColorScheme.dark.background)

private const val TIMEOUT_MILLIS = 10_000L
private const val SETTLE_MILLIS = 1_000L
private const val LONG_WAIT_STEPS = 6
private const val PROBE_GAP = 12f
private const val TOLERANCE = 0.02f
