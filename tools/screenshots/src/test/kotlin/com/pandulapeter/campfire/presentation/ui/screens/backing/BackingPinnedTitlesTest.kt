/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Backing screen's pinned part titles, pressed. */
@OptIn(ExperimentalTestApi::class)
internal class BackingPinnedTitlesTest {

    @Test
    fun `a press on the Chart title brings the chart to the top of the page and a second one leaves it there`() = runAppTest {
        openBacking()
        // Not the pill under the heading, which names the chart too.
        val chart = hasText(string(Res.string.backing_chart), substring = true) and !hasClickAction()
        fun top() = onNode(chart).fetchSemanticsNode().boundsInRoot.top
        onNode(chart).performScrollTo()
        waitForIdle()
        val restingTop = top()

        onNode(chart).performTouchInput { click() }
        waitForIdle()
        val pinnedTop = top()
        assertTrue(pinnedTop < restingTop, "The chart's title has come up from $restingTop to $pinnedTop.")

        onNode(chart).performTouchInput { click() }
        waitForIdle()
        assertEquals(pinnedTop, top())
    }
}
