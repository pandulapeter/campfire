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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_title
import com.pandulapeter.campfire.presentation.resources.onboarding_features_title
import com.pandulapeter.campfire.presentation.resources.onboarding_look_title
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_notation_title
import com.pandulapeter.campfire.presentation.resources.onboarding_start_playing
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_title
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test

/** The onboarding's pages turned by the arrow keys. */
@OptIn(ExperimentalTestApi::class)
internal class OnboardingArrowKeysFlowTest {

    @Test
    fun `the arrows turn the pages both ways and never leave the onboarding`() = runAppTest(isFirstRun = true, window = TestWindow.DESKTOP) {
        waitForPage(Res.string.onboarding_welcome_title)
        press(Key.DirectionLeft)
        waitForPage(Res.string.onboarding_welcome_title)
        press(Key.DirectionRight)
        waitForPage(Res.string.onboarding_look_title)
        press(Key.DirectionLeft)
        waitForPage(Res.string.onboarding_welcome_title)
        // An answer picked holds the focus, on a page the arrows then turn away from.
        repeat(4) { tap(hasText(string(Res.string.onboarding_next)) and hasClickAction()) }
        waitForPage(Res.string.onboarding_chords_title)
        tap(hasText(string(Res.string.settings_show_chords_inline)) and isToggleable())
        press(Key.DirectionRight)
        waitForPage(Res.string.onboarding_notation_title)
        repeat(2) { press(Key.DirectionLeft) }
        waitForPage(Res.string.onboarding_features_title)
        repeat(9) { press(Key.DirectionRight) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.onboarding_start_playing)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun AppTestScope.waitForPage(title: StringResource) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(hasText(string(title))).fetchSemanticsNodes().any { it.boundsInRoot.left >= 0f && it.boundsInRoot.right <= TestWindow.DESKTOP.width.value && it.boundsInRoot.width > 0f }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
