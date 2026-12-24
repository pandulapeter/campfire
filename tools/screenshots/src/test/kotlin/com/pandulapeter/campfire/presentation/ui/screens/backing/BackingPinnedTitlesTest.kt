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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_apart_from_songs
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace_chart
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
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

    @Test
    fun `a mouse wheel over the Backing style title on the transport’s line scrolls the page`() = runAppTest(window = SHORT_PHONE) {
        openBacking()
        val before = pageScroll()
        onNode(style).performMouseInput {
            moveTo(center)
            scroll(WHEEL_DELTA)
        }
        waitForIdle()
        assertTrue(pageScroll() > before, "A wheel turn over the Backing style title moved nothing.")
    }

    @Test
    fun `a pill reached by Shift+Tab under the pinned Chart title is scrolled clear of it`() = runAppTest(window = SHORT_PHONE, platform = ImpersonatedPlatform.WINDOWS) {
        openBacking()
        // Where the chart's first row, the note over Replace the chart, rests once a press on its title has brought the
        // chart's start to the pinned place: clear of the title and the transport's line it stands on.
        onNode(chart).performTouchInput { click() }
        waitForIdle()
        val restingTop = onNode(hasText(string(Res.string.backing_apart_from_songs))).fetchSemanticsNode().boundsInRoot.top
        onNode(page).performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, SCROLLED_TO_THE_END) }
        waitForIdle()
        // The pill after Replace the chart, the key's first button: focused, it is brought into view, and Shift+Tab then
        // goes back to Replace the chart, which the scroll has left above it, under the title.
        val focusable = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.RequestFocus))
        val replace = focusable.fetchSemanticsNodes().indexOfFirst { replaceChart.matches(it) }
        focusable[replace + 1].performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        val focused = onNode(isFocused()).fetchSemanticsNode()
        assertTrue(replaceChart.matches(focused), "Shift+Tab did not reach Replace the chart.")
        assertTrue(focused.boundsInRoot.top >= restingTop, "The focused pill, ${focused.boundsInRoot}, is under the pinned Chart title, clear of which the chart rests at $restingTop.")
    }

    // Not the pill under the heading, which names the chart too.
    private val AppTestScope.chart get() = hasText(string(Res.string.backing_chart), substring = true) and !hasClickAction()

    private val AppTestScope.replaceChart get() = hasText(string(Res.string.backing_chart_replace_chart)) and hasClickAction()

    private val AppTestScope.style get() = hasText(string(Res.string.backing_style)) and !hasClickAction()

    /** The page holding the Chart title. */
    private val AppTestScope.page get() = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(chart)

    /** How far the page holding the Chart title is scrolled. */
    private fun AppTestScope.pageScroll() = onNode(page).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private companion object {
        const val WHEEL_DELTA = 3f
        const val SWIPE_STEPS = 10
        const val SWIPE_STEP = 20f
        const val SCROLLED_TO_THE_END = 10_000f

        /** A phone short enough for the demo backing's chart to pin under the transport. */
        val SHORT_PHONE = TestWindow(width = 360.dp, height = 400.dp)
    }
}
