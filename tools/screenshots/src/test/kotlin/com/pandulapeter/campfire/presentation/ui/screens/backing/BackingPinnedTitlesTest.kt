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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.screenshots.AppTestScope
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

    @Test
    fun `a mouse wheel over the Chart title scrolls the page`() = runAppTest {
        openBacking()
        onNode(chart).performScrollTo()
        waitForIdle()
        val before = pageScroll()
        onNode(chart).performMouseInput {
            moveTo(center)
            scroll(WHEEL_DELTA)
        }
        waitForIdle()
        assertTrue(pageScroll() > before, "A wheel turn over the Chart title moved nothing.")
    }

    @Test
    fun `a swipe that starts on the Chart title scrolls the page`() = runAppTest {
        openBacking()
        onNode(chart).performScrollTo()
        waitForIdle()
        val before = pageScroll()
        onNode(chart).performTouchInput {
            down(center)
            repeat(SWIPE_STEPS) { moveBy(Offset(0f, -SWIPE_STEP)) }
            up()
        }
        waitForIdle()
        assertTrue(pageScroll() > before, "A swipe begun on the Chart title moved nothing.")
    }

    // Not the pill under the heading, which names the chart too.
    private val AppTestScope.chart get() = hasText(string(Res.string.backing_chart), substring = true) and !hasClickAction()

    /** How far the page holding the Chart title is scrolled. */
    private fun AppTestScope.pageScroll() = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(chart))
        .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private companion object {
        const val WHEEL_DELTA = 3f
        const val SWIPE_STEPS = 10
        const val SWIPE_STEP = 20f
    }
}
