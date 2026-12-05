/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.firstRun

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_skip
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_title
import com.pandulapeter.campfire.presentation.resources.whats_new_title
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class FirstRunTest {

    @Test
    fun `a first run opens the onboarding over the planted demo library, and What's new waits`() = runAppTest(isFirstRun = true) {
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertExists()
        waitForLibrary { libraryFiles() == DEMO_LIBRARY }
        onNode(hasText(string(Res.string.onboarding_skip)) and hasClickAction()).performClick()
        waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) {
            listOf(HOUSE_TITLE, HOME_TITLE).all { onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
        waitForIdle()
        // The version a first run installs is recorded as seen rather than shown, so nothing follows the onboarding out.
        val whatsNew = string(Res.string.whats_new_title, System.getProperty("campfire.screenshots.versionName"))
        onNodeWithText(whatsNew).assertDoesNotExist()
        assertEquals(DEMO_LIBRARY, libraryFiles())
    }

    @Test
    fun `the onboarding stays owed until it is finished or skipped`() = runAppTest(isFirstRun = true) {
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertExists()
        waitForLibrary { isOnboardingPending() == true }
        onNode(hasText(string(Res.string.onboarding_skip)) and hasClickAction()).performClick()
        waitForLibrary { isOnboardingPending() == false }
    }

    @Test
    fun `an onboarding left unfinished opens again at the next start, and once skipped it stays gone`() = runAppTest(isFirstRun = true) {
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertExists()
        // The planting must be over before the restart, or the next start races it.
        waitForLibrary { isOnboardingPending() == true }
        waitForLibrary { libraryFiles() == DEMO_LIBRARY }
        restart()
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertExists()
        assertEquals(DEMO_LIBRARY, libraryFiles())
        onNode(hasText(string(Res.string.onboarding_skip)) and hasClickAction()).performClick()
        waitForLibrary { isOnboardingPending() == false }
        restart()
        waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) {
            listOf(HOUSE_TITLE, HOME_TITLE).all { onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
        waitForIdle()
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertDoesNotExist()
        onNodeWithText(string(Res.string.whats_new_title, System.getProperty("campfire.screenshots.versionName"))).assertDoesNotExist()
        assertEquals(DEMO_LIBRARY, libraryFiles())
    }

    @Test
    fun `What's new is recorded as seen on a first run without being shown`() = runAppTest(isFirstRun = true) {
        val version = System.getProperty("campfire.screenshots.versionName")
        waitForLibrary { seenWhatsNewVersions().contains(version) }
        onNodeWithText(string(Res.string.whats_new_title, version)).assertDoesNotExist()
    }
}
