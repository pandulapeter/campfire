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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_instrument_title
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_title
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The onboarding in a window tall enough for its mark, the circle drawn over the pages above their titles, and a page
 * turned by a swipe, which the next Next goes on from.
 */
@OptIn(ExperimentalTestApi::class)
internal class OnboardingMarkFlowTest {

    @Test
    fun `a tall window draws the mark above the page, and a swipe turns to the page Next goes on from`() =
        runAppTest(isFirstRun = true, window = TALL_PHONE) {
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onScreen(string(Res.string.onboarding_welcome_title)) }
            waitForIdle()
            val titleTop = onNode(hasText(string(Res.string.onboarding_welcome_title))).fetchSemanticsNode().boundsInRoot.top.roundToInt()
            val pixels = captureWindow().toPixelMap()
            val x = pixels.width / 2
            val background = pixels[x, titleTop - 1]
            val markRows = (0 until titleTop).count { y -> pixels[x, y] != background }
            assertTrue(markRows >= MARK_MIN_ROWS, "Only $markRows rows above the title differ from the page, so no mark is drawn.")

            onRoot().performTouchInput { swipeLeft() }
            waitForIdle()
            tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onScreen(string(Res.string.onboarding_instrument_title)) }
        }

    /** Whether [text] is laid out within the window, rather than on a page the pager keeps beside the one shown. */
    private fun AppTestScope.onScreen(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().any {
        it.boundsInRoot.left >= 0f && it.boundsInRoot.right <= TALL_PHONE.width.value
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MARK_MIN_ROWS = 40
        val TALL_PHONE = TestWindow(width = 411.dp, height = 891.dp)
    }
}
