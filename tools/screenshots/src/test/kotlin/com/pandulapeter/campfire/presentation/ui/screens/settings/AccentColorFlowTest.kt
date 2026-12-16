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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_blue
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_campfire
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_orange
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_red
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_teal
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
internal class AccentColorFlowTest {

    @Test
    fun `an accent is picked beside a plain color alone, matches it until then, and is kept while Campfire is worn`() = runAppTest {
        tap(navigationItem(Res.string.settings))
        // Campfire is drawn with its own orange, which no other accent can replace.
        accent(Res.string.settings_user_interface_theme_color_orange).assertIsSelected().assertIsNotEnabled()

        pick(color(Res.string.settings_user_interface_theme_color_blue))
        waitForLibrary { stored("themeColor") == "blue" }
        accent(Res.string.settings_user_interface_theme_color_blue).assertIsSelected().assertIsEnabled()
        pick(color(Res.string.settings_user_interface_theme_color_red))
        waitForLibrary { stored("themeColor") == "red" && stored("accentColor") == null }
        accent(Res.string.settings_user_interface_theme_color_red).assertIsSelected()

        pick(accent(Res.string.settings_user_interface_theme_color_teal))
        waitForLibrary { stored("accentColor") == "teal" }
        pick(color(Res.string.settings_user_interface_theme_color_campfire))
        waitForLibrary { stored("themeColor") != "red" }
        accent(Res.string.settings_user_interface_theme_color_orange).assertIsSelected().assertIsNotEnabled()

        restart()
        tap(navigationItem(Res.string.settings))
        pick(color(Res.string.settings_user_interface_theme_color_blue))
        waitForLibrary { stored("themeColor") == "blue" }
        accent(Res.string.settings_user_interface_theme_color_teal).assertIsSelected().assertIsEnabled()
    }

    /** The disc of the Color row: the same names are in the Accent color row under it, but for Campfire's. */
    private fun AppTestScope.color(name: StringResource) = onAllNodes(hasContentDescription(string(name)))[0]

    private fun AppTestScope.accent(name: StringResource) = onAllNodes(hasContentDescription(string(name)))[1]

    private fun AppTestScope.pick(disc: SemanticsNodeInteraction) {
        disc.performScrollTo()
        disc.performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun AppTestScope.navigationItem(title: StringResource) = hasText(string(title)) and hasClickAction()

    private fun AppTestScope.stored(key: String) = storedPreferences()[key]?.jsonPrimitive?.contentOrNull
}
