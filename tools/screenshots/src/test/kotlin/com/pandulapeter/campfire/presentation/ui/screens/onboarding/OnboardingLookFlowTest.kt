/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.settings_background_warmth
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_blue
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/** The onboarding's Look page in a window wide enough to set its song preview beside the background warmth. */
@OptIn(ExperimentalTestApi::class)
internal class OnboardingLookFlowTest {

    @Test
    fun `a wide window draws the song preview beside the background warmth while an accent is offered`() = runAppTest(isFirstRun = true, window = TestWindow.DESKTOP) {
        tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())
        val slider = hasContentDescription(string(Res.string.settings_background_warmth))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(slider).fetchSemanticsNodes().any { it.boundsInRoot.left >= 0f && it.boundsInRoot.right <= TestWindow.DESKTOP.width.value }
        }
        waitForIdle()
        assertTrue(pixelsBesideWarmth() < MIN_PREVIEW_PIXELS, "A preview is drawn beside the warmth slider with no accent to show.")
        tap(hasContentDescription(string(Res.string.settings_user_interface_theme_color_blue)))
        waitForLibrary { storedPreferences()["themeColor"] != null }
        waitForIdle()
        val drawn = pixelsBesideWarmth()
        assertTrue(drawn >= MIN_PREVIEW_PIXELS, "Only $drawn pixels right of the warmth slider differ from the page, so no preview is drawn there.")
    }

    /** How many pixels right of the slider differ from the page. */
    private fun AppTestScope.pixelsBesideWarmth(): Int {
        val slider = hasContentDescription(string(Res.string.settings_background_warmth))
        val bounds = onAllNodes(slider).fetchSemanticsNodes().first { it.boundsInRoot.left >= 0f }.boundsInRoot
        val pixels = captureWindow().toPixelMap()
        // The page is narrower than the window, so its right edge is the page's background; the preview is a picture
        // without semantics, found as what differs from that background right of the slider.
        return (bounds.top.roundToInt() - SEARCHED_ROWS_ABOVE until bounds.bottom.roundToInt()).sumOf { y ->
            val background = pixels[pixels.width - 1, y]
            (bounds.right.roundToInt() + 1 until pixels.width).count { x -> pixels[x, y] != background }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SEARCHED_ROWS_ABOVE = 40
        const val MIN_PREVIEW_PIXELS = 2_000
    }
}
