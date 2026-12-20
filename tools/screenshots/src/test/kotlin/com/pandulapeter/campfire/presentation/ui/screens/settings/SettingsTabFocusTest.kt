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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_tooltips
import com.pandulapeter.campfire.presentation.resources.settings_website
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** The keyboard's focus among Settings' tabs, every one of which is composed beside the open one. */
@OptIn(ExperimentalTestApi::class)
internal class SettingsTabFocusTest {

    @Test
    fun `Shift+Tab from a tab’s first row never moves focus into another tab’s page`() = runAppTest(
        window = TestWindow(width = 800.dp, height = 600.dp),
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openSettingsTab(string(Res.string.settings_about))
        onNode(hasText(string(Res.string.settings_website))).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        repeat(2) {
            onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
            waitForIdle()
        }
        val about = hasText(string(Res.string.settings_about)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        onNode(about).assertIsSelected()
        // General's last rows, which focus reached in the page composed off screen, the pager then turning to it.
        assertTrue(onAllNodes(isFocused() and hasText(string(Res.string.settings_tooltips), substring = true)).fetchSemanticsNodes().isEmpty())
    }
}
