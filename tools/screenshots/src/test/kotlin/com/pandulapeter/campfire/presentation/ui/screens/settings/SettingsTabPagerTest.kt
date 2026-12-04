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

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
internal class SettingsTabPagerTest {

    @Test
    fun `a tab that comes with a feature leaves every other tab reachable`() = runAppTest(
        extraPreferences = mapOf("isMetronomeEnabled" to JsonPrimitive(false)),
    ) {
        openSettingsTab(string(Res.string.settings_features))
        runOnIdle { viewModel.preferencesController.setMetronomeEnabled(true) }
        waitForIdle()
        val features = hasText(string(Res.string.settings_features)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        onNode(features).assertIsSelected()
        val about = hasText(string(Res.string.settings_about)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        onNode(about).performScrollTo()
        tap(about)
        onNode(about).assertIsSelected()
    }
}
