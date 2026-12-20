/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_tooltips
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.songs_choose_setlists
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.resources.songs_sort
import com.pandulapeter.campfire.presentation.resources.songs_sorting_mode_by_title
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class TooltipTest {

    @Test
    fun `resting the mouse on an icon button shows its name after a moment`() = runAppTest {
        mainClock.autoAdvance = false
        sortButton().performMouseInput { enter(center) }
        mainClock.advanceTimeBy(PASSING_MILLIS)
        assertFalse(isTooltipShown(), "A pointer only passing over the button shows its tooltip.")
        mainClock.autoAdvance = true
        waitUntil { isTooltipShown() }
        sortButton().performMouseInput { exit() }
        waitUntil { !isTooltipShown() }
    }

    @Test
    fun `a pointer that rested elsewhere waits out the delay again after a tooltip`() = runAppTest {
        sortButton().performMouseInput { enter(center) }
        waitUntil { isTooltipShown() }
        sortButton().performMouseInput { exit() }
        waitUntil { !isTooltipShown() }
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(RESTING_MILLIS)
        val search = onNodeWithContentDescription(string(Res.string.songs_search))
        search.performMouseInput { enter(center) }
        mainClock.advanceTimeBy(PASSING_MILLIS)
        assertFalse(onAllNodes(hasText(string(Res.string.songs_search))).fetchSemanticsNodes().isNotEmpty(), "The delay was skipped.")
    }

    @Test
    fun `a long press on an icon button shows its name instead of pressing it`() = runAppTest {
        sortButton().performTouchInput { longClick() }
        waitUntil { isTooltipShown() }
        // The sort menu would list its orders.
        onNode(hasText(string(Res.string.songs_sorting_mode_by_title))).assertDoesNotExist()
    }

    @Test
    fun `with tooltips switched off a long press presses the button`() = runAppTest {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        val tooltipsSwitch = hasText(string(Res.string.settings_tooltips)) and hasClickAction()
        onNode(hasScrollToIndexAction()).performScrollToNode(tooltipsSwitch)
        tap(tooltipsSwitch)
        // The navigation item, not Features' Songs switch beside it on a wide settings page.
        tap(hasText(string(Res.string.songs)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        sortButton().performTouchInput { longClick() }
        // No tooltip takes the press, so the sort menu opens and lists its orders.
        waitUntil { onAllNodes(hasText(string(Res.string.songs_sorting_mode_by_title))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `on a phone without a keyboard a tooltip names no keys`() = runAppTest {
        val searchName = string(Res.string.songs_search)
        onNodeWithContentDescription(searchName).performTouchInput { longClick() }
        waitUntil { onAllNodes(hasText(searchName)).fetchSemanticsNodes().isNotEmpty() }
        val keys = keys(KeyShortcut.FIND)
        assertFalse(onAllNodes(hasText(keys, substring = true)).fetchSemanticsNodes().isNotEmpty(), "A phone without a keyboard is shown \"$keys\".")
    }

    @Test
    fun `on a desktop resting the mouse on an icon button shows its name and its keys`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        val searchName = string(Res.string.songs_search)
        onNodeWithContentDescription(searchName).performMouseInput { enter(center) }
        val tooltip = hasText(searchName, substring = true) and hasText(keys(KeyShortcut.FIND), substring = true)
        waitUntil { onAllNodes(tooltip).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `on a desktop the keys of a navigation item show beside it rather than over the item above`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        val item = onNode(hasText(string(Res.string.setlists)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        item.performMouseInput { enter(center) }
        val tooltip = hasText(keys(KeyShortcut.SCREEN_2), substring = true)
        waitUntil { onAllNodes(tooltip).fetchSemanticsNodes().isNotEmpty() }
        val itemBounds = item.fetchSemanticsNode().boundsInWindow
        val tooltipBounds = onNode(tooltip).fetchSemanticsNode().boundsInWindow
        assertTrue(tooltipBounds.left >= itemBounds.right, "The tooltip at $tooltipBounds is not beside the item at $itemBounds.")
    }

    @Test
    fun `an icon button never hovered or held shows no tooltip and presses as before`() = runAppTest {
        val label = string(Res.string.songs_choose_setlists)
        onAllNodesWithContentDescription(label)[0].performTouchInput { click() }
        // The test library has no setlist to choose, so the press asks for a new one's name.
        waitUntil { onAllNodes(hasText(string(Res.string.setlists_new_setlist))).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty(), "A press showed the star's tooltip.")
    }

    private fun AppTestScope.sortButton() = onNodeWithContentDescription(string(Res.string.songs_sort))

    /** Whether the sort button's name is written anywhere on screen, which only its tooltip writes it. */
    private fun AppTestScope.isTooltipShown() = onAllNodes(hasText(string(Res.string.songs_sort))).fetchSemanticsNodes().isNotEmpty()
}

/** Well short of the hover delay: a pointer on its way across the button. */
private const val PASSING_MILLIS = 200L

/** A pause between two buttons, well past the moment after a tooltip in which the next one shows at once. */
private const val RESTING_MILLIS = 1000L
