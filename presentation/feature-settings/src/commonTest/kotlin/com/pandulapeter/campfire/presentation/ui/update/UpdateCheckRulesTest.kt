/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateCheckRulesTest {

    @Test
    fun `versions are compared part by part as numbers`() {
        assertTrue(isNewerVersion("5.8.3", "5.8.2"))
        assertTrue(isNewerVersion("5.10.0", "5.9.2"))
        assertTrue(isNewerVersion("6.0", "5.99.99"))
        assertTrue(isNewerVersion("5.8.2.1", "5.8.2"))
        assertFalse(isNewerVersion("5.8.2", "5.8.2"))
        assertFalse(isNewerVersion("5.8.2.0", "5.8.2"))
        assertFalse(isNewerVersion("5.8.1", "5.8.2"))
        assertFalse(isNewerVersion("5.9.0", "5.10.0"))
    }

    @Test
    fun `a version nobody can read is never newer`() {
        assertFalse(isNewerVersion("latest", "5.8.2"))
        assertFalse(isNewerVersion("", "5.8.2"))
        assertFalse(isNewerVersion("5..9", "5.8.2"))
        assertTrue(isNewerVersion("5.9.0-beta", "5.8.2"))
    }

    @Test
    fun `only a version newer than the running one is offered`() {
        assertEquals("5.8.3", offered(latest = "5.8.3", dismissed = null))
        assertNull(offered(latest = "5.8.2", dismissed = null))
        assertNull(offered(latest = null, dismissed = null))
    }

    @Test
    fun `a dismissed version rests for three days but a newer one is offered at once`() {
        val justBefore = DISMISSAL_LIFETIME.inWholeMilliseconds - 1
        assertNull(offered(latest = "5.8.3", dismissed = "5.8.3", dismissedAgo = justBefore))
        assertNull(offered(latest = "5.8.3", dismissed = "5.9.0", dismissedAgo = justBefore))
        assertEquals("5.8.4", offered(latest = "5.8.4", dismissed = "5.8.3", dismissedAgo = 0))
        assertEquals("5.8.3", offered(latest = "5.8.3", dismissed = "5.8.3", dismissedAgo = DISMISSAL_LIFETIME.inWholeMilliseconds))
    }

    @Test
    fun `a dismissal with no time stored has expired`() {
        assertEquals("5.8.3", offeredUpdateVersion("5.8.3", "5.8.2", "5.8.3", dismissedAtEpochMillis = null, nowEpochMillis = NOW))
    }

    private fun offered(latest: String?, dismissed: String?, dismissedAgo: Long = 0) = offeredUpdateVersion(
        latest = latest,
        current = "5.8.2",
        dismissed = dismissed,
        dismissedAtEpochMillis = NOW - dismissedAgo,
        nowEpochMillis = NOW,
    )

    @Test
    fun `Android shows the prompt only where Play’s own check failed`() {
        assertFalse(isUpdatePromptAllowed(AppBuild.ANDROID, hasStoreCheckFailed = false))
        assertTrue(isUpdatePromptAllowed(AppBuild.ANDROID, hasStoreCheckFailed = true))
    }

    @Test
    fun `the prompt waits for the app on screen and for no dialog or onboarding or unsaved editor in front of it`() {
        fun shown(
            isAppOnScreen: Boolean = true,
            isDialogShown: Boolean = false,
            isOnboardingOpen: Boolean = false,
            hasUnsavedEditorChanges: Boolean = false,
            isAllowed: Boolean = true,
        ) = isNewVersionPromptShown(
            isAppOnScreen = isAppOnScreen,
            isDialogShown = isDialogShown,
            isOnboardingOpen = isOnboardingOpen,
            hasUnsavedEditorChanges = hasUnsavedEditorChanges,
            isAllowed = isAllowed,
        )
        assertTrue(shown())
        assertFalse(shown(isAppOnScreen = false), "Shown over the launch screen.")
        assertFalse(shown(isDialogShown = true), "Shown together with another dialog.")
        assertFalse(shown(isOnboardingOpen = true), "Shown over the onboarding.")
        assertFalse(shown(hasUnsavedEditorChanges = true), "Shown over unsaved editor text.")
        assertFalse(shown(isAllowed = false), "Shown by a build that never shows it.")
    }

    @Test
    fun `the other native builds show the prompt and the web never does`() {
        listOf(AppBuild.IOS, AppBuild.MACOS, AppBuild.WINDOWS, AppBuild.LINUX).forEach { build ->
            assertTrue(isUpdatePromptAllowed(build, hasStoreCheckFailed = false))
        }
        assertFalse(isUpdatePromptAllowed(AppBuild.WEB, hasStoreCheckFailed = true))
    }

    @Test
    fun `Update opens the build’s own store and the GitHub release on Linux`() {
        assertEquals("https://apps.apple.com/app/id6815160850", updatePageUrl(AppBuild.IOS))
        assertEquals("https://apps.apple.com/app/id6815160850", updatePageUrl(AppBuild.MACOS))
        assertEquals("https://apps.microsoft.com/detail/9MSR62F288M1", updatePageUrl(AppBuild.WINDOWS))
        assertEquals("https://github.com/pandulapeter/campfire/releases/latest", updatePageUrl(AppBuild.LINUX))
        assertEquals("https://play.google.com/store/apps/details?id=com.pandulapeter.campfire", updatePageUrl(AppBuild.ANDROID))
    }

    @Test
    fun `only Windows asks to close Campfire before the Store updates it`() {
        assertTrue(isClosingBeforeUpdateAsked(AppBuild.WINDOWS))
        AppBuild.entries.filter { it != AppBuild.WINDOWS }.forEach { build -> assertFalse(isClosingBeforeUpdateAsked(build)) }
    }

    @Test
    fun `every native build names its platform and the web sends nothing`() {
        assertEquals(UpdatePlatform.IOS, updatePlatformOf(AppBuild.IOS))
        assertEquals(UpdatePlatform.LINUX, updatePlatformOf(AppBuild.LINUX))
        assertNull(updatePlatformOf(AppBuild.WEB))
    }

    @Test
    fun `the Update check switch is offered by every native build and never on the web`() {
        listOf(AppBuild.ANDROID, AppBuild.IOS, AppBuild.MACOS, AppBuild.WINDOWS, AppBuild.LINUX).forEach { build ->
            assertTrue(hasUpdateCheckSwitch(build))
        }
        assertFalse(hasUpdateCheckSwitch(AppBuild.WEB))
    }

    private companion object {
        const val NOW = 1_765_000_000_000L
    }
}
