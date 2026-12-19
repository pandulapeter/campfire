/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.metronome

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The halo around the Metronome and Backing screens' play button: there as each screen opens until it first plays, then
 * drained and never drawn on that screen again, a restart included. The halo never rests while it shows, so the clock is
 * stepped by hand wherever it could.
 */
@OptIn(ExperimentalTestApi::class)
internal class PlayInvitationFlowTest {

    @Test
    fun `the halo around the play button shows until the screen first plays and never again after`() = runAppTest(isPlayInvitationShown = true) {
        mainClock.autoAdvance = false
        // The Tools item opens the first tool, the Metronome.
        tapAndStep(hasText(string(Res.string.tools)) and hasClickAction())
        val metronomeHalo = probeColor()
        val metronomeDrained = playAndStop()
        assertHaloDrawn(halo = metronomeHalo, drained = metronomeDrained, screen = "Metronome")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedPreferences().isTrue("isMetronomePlayed") }
        assertFalse(storedPreferences().isTrue("isBackingPlayed"), "Playing the Metronome counted as playing the Backing screen too.")

        tapAndStep(toolButton(string(Res.string.backing)))
        val backingHalo = probeColor()
        val backingDrained = playAndStop()
        assertHaloDrawn(halo = backingHalo, drained = backingDrained, screen = "Backing")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedPreferences().isTrue("isBackingPlayed") }
        mainClock.autoAdvance = true

        restart()
        mainClock.autoAdvance = false
        tapAndStep(hasText(string(Res.string.tools)) and hasClickAction())
        assertClose(metronomeDrained, probeColor(), "The Metronome's halo came back after a restart.")
        tapAndStep(toolButton(string(Res.string.backing)))
        assertClose(backingDrained, probeColor(), "The Backing screen's halo came back after a restart.")
        mainClock.autoAdvance = true
    }

    private fun AppTestScope.tapAndStep(matcher: SemanticsMatcher) {
        onNode(matcher).performTouchInput { click() }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
    }

    /** Plays and stops the screen, each followed by more than the halo's drain, and returns the probe's color after. */
    private fun AppTestScope.playAndStop(): Color {
        tapAndStep(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        tapAndStep(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction())
        return probeColor()
    }

    /** Beside the play button, where the halo is at its deepest, clear of the button and its icon. */
    private fun AppTestScope.probeColor(): Color {
        val button = onNode(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val probe = Offset(button.left - PROBE_GAP, button.bottom + PROBE_GAP)
        return captureWindow().toPixelMap(startX = probe.x.roundToInt(), startY = probe.y.roundToInt(), width = 1, height = 1)[0, 0]
    }

    private fun assertHaloDrawn(halo: Color, drained: Color, screen: String) = assertFalse(
        halo.isCloseTo(drained),
        "The $screen screen showed no halo before it played ($halo, $drained after).",
    )

    private fun assertClose(expected: Color, actual: Color, message: String) = assertTrue(actual.isCloseTo(expected), "$message ($actual, $expected expected)")

    private fun Color.isCloseTo(other: Color) =
        abs(red - other.red) <= TOLERANCE && abs(green - other.green) <= TOLERANCE && abs(blue - other.blue) <= TOLERANCE

    private fun JsonObject.isTrue(key: String) = this[key]?.jsonPrimitive?.content == "true"

    private fun toolButton(name: String) = (hasText(name) or hasContentDescription(name)) and hasClickAction()
}

private const val TIMEOUT_MILLIS = 5_000L
private const val SETTLE_MILLIS = 1_000L
private const val PROBE_GAP = 12f
private const val TOLERANCE = 0.02f
