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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_group_extras
import com.pandulapeter.campfire.presentation.resources.settings_group_online
import com.pandulapeter.campfire.presentation.resources.settings_group_screens
import com.pandulapeter.campfire.presentation.resources.settings_songs_description
import com.pandulapeter.campfire.presentation.resources.settings_tuner_description
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The titles of a settings tab's sections, pinned at the top of the page while their rows are read. */
@OptIn(ExperimentalTestApi::class)
internal class SettingsStickyTitlesTest {

    @Test
    fun `a section’s title stays at the top of its tab while its rows scroll under it and a press on it goes back to its start`() = runAppTest {
        openSettingsTab(string(Res.string.settings_features))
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

    private fun AppTestScope.topOf(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().boundsInRoot.top

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
