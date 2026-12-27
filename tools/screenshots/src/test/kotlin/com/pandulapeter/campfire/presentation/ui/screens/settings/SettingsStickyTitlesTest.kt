/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_group_extras
import com.pandulapeter.campfire.presentation.resources.settings_group_online
import com.pandulapeter.campfire.presentation.resources.settings_group_screens
import com.pandulapeter.campfire.presentation.resources.settings_attachments_description
import com.pandulapeter.campfire.presentation.resources.settings_random_picks_description
import com.pandulapeter.campfire.presentation.resources.settings_song_details_lookup_description
import com.pandulapeter.campfire.presentation.resources.settings_songs_description
import com.pandulapeter.campfire.presentation.resources.settings_tuner_description
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The titles of a settings page's sections, pinned at the top of the page while their rows are read. */
@OptIn(ExperimentalTestApi::class)
internal class SettingsStickyTitlesTest {

    @Test
    fun `a section’s title stays at the top of its page while its rows scroll under it and a press on it goes back to its start`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        val screens = hasText(string(Res.string.settings_group_screens))
        val firstRow = hasText(string(Res.string.settings_songs_description))
        val firstRowTop = topOf(firstRow)
        val restingTop = topOf(screens)

        onNode(hasText(string(Res.string.settings_tuner_description))).performScrollTo()
        waitForIdle()
        // The first title is in the pinned place from the start, so it never moves as the page starts scrolling.
        val pinnedTop = topOf(screens)
        assertEquals(restingTop, pinnedTop)
        assertTrue(topOf(firstRow) < firstRowTop, "The page has scrolled.")

        // Further down the same section the title has not moved, and the next section's travels with its rows.
        onNode(hasText(string(Res.string.settings_group_online))).performScrollTo()
        waitForIdle()
        assertEquals(pinnedTop, topOf(screens))
        assertTrue(topOf(hasText(string(Res.string.settings_group_extras))) > pinnedTop)

        onNode(screens).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { topOf(firstRow) == firstRowTop }
    }

    @Test
    fun `a row reached by Shift+Tab under a pinned title is scrolled clear of it`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        val online = hasText(string(Res.string.settings_group_online))
        onNode(online).performScrollTo()
        waitForIdle()
        // The Online section's start brought to the pinned place, so that the row before it, the Extras section's last, is
        // above the page's top and Shift+Tab has to bring it back under the Extras title, whose travel ends over it.
        onNode(online).performTouchInput { click() }
        waitForIdle()
        onNode(hasText(string(Res.string.settings_song_details_lookup_description))).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        val focused = onNode(isFocused()).fetchSemanticsNode().boundsInRoot
        val extras = onNode(hasText(string(Res.string.settings_group_extras))).fetchSemanticsNode().boundsInRoot
        assertTrue(focused.top >= extras.bottom, "The focused row, $focused, is under the pinned Extras title, $extras.")
    }

    @Test
    fun `a section’s first row reached by Shift+Tab brings its title to the pinned place`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        val pinnedTop = topOf(hasText(string(Res.string.settings_group_screens)))
        val extras = hasText(string(Res.string.settings_group_extras))
        onNode(extras).performScrollTo()
        waitForIdle()
        onNode(extras).performTouchInput { click() }
        waitForIdle()
        // Scrolled on slowly, so that the section's first row is under its pinned title, then its second row focused.
        onRoot().performTouchInput { swipe(start = center, end = center.copy(y = center.y - SCROLLED_PAST), durationMillis = 2_000L) }
        waitForIdle()
        assertTrue(topOf(hasText(string(Res.string.settings_random_picks_description))) < pinnedTop, "The section's first row is still in sight.")
        onNode(hasText(string(Res.string.settings_attachments_description))).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        assertEquals(pinnedTop, topOf(extras))
    }

    @Test
    fun `a mouse wheel over a pinned section title scrolls the page`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        val screens = hasText(string(Res.string.settings_group_screens))
        val firstRow = hasText(string(Res.string.settings_songs_description))
        val firstRowTop = topOf(firstRow)
        onNode(screens).performMouseInput {
            moveTo(center)
            scroll(WHEEL_DELTA)
        }
        waitForIdle()
        assertTrue(topOf(firstRow) < firstRowTop, "A wheel turn over the pinned Screens title moved nothing.")
    }

    private fun AppTestScope.topOf(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().boundsInRoot.top

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val WHEEL_DELTA = 3f

        /** Further than the Extras section's first row is tall, less than both its rows. */
        const val SCROLLED_PAST = 150f
    }
}
