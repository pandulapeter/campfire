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

import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The navigation's Metronome icon swings with the Metronome tab's own click only: a backing playing on the Backing screen
 * leaves it at rest, its beats moving the screen's own click toggle instead.
 */
@OptIn(ExperimentalTestApi::class)
internal class ChromeMetronomeIconTest {

    @Test
    fun `the Metronome tab’s click swings the navigation’s Metronome icon`() = runAppTest {
        viewModel.selectTopLevelDestination(CampfireDestination.Metronome)
        settleFor()
        val icon = hasText(string(Res.string.metronome)) and hasClickAction()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        settleFor()
        val atRest = capture(icon)

        metronome.beat(beatIndex = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !capture(icon).matches(atRest) }
    }

    @Test
    fun `a backing playing leaves the navigation’s Metronome icon at rest`() = runAppTest(window = TestWindow.DESKTOP) {
        // A desktop window's rail lists the Metronome beside the Backing screen, which no button group of the tools covers.
        openBacking()
        settleFor()
        val icon = hasText(string(Res.string.metronome)) and hasClickAction()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        settleFor()
        val atRest = capture(icon)

        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        settleFor()
        assertTrue(capture(icon).matches(atRest), "The navigation's Metronome icon moved with the backing.")
    }

    /** Lets whatever a change started run its course, a swing a beat long at most. */
    private fun AppTestScope.settleFor() {
        waitForIdle()
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        waitForIdle()
    }

    /** What the button [matcher] finds shows, taken from the window as drawn. */
    private fun AppTestScope.capture(matcher: SemanticsMatcher): PixelMap {
        val bounds = onNode(matcher).fetchSemanticsNode().boundsInRoot
        return captureWindow().toPixelMap(
            startX = bounds.left.roundToInt(),
            startY = bounds.top.roundToInt(),
            width = bounds.width.roundToInt(),
            height = bounds.height.roundToInt(),
        )
    }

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
private const val TIMEOUT_MILLIS = 10_000L
private const val COLOR_TOLERANCE = 0.02f
