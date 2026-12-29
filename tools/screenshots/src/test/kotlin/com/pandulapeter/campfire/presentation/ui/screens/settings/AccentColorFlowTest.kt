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
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.settings_accent_color
import com.pandulapeter.campfire.presentation.resources.settings_app_icon_launcher
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_blue
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_campfire
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_red
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_teal
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.flipSwitch
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
internal class AccentColorFlowTest {

    @Test
    fun `an accent and the icon switch are there beside a plain color alone, and what they hold is kept while Campfire is worn`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_general))
        assertNoAccents()
        assertNoIconSwitch()

        pick(color(Res.string.settings_user_interface_theme_color_blue))
        waitForLibrary { stored("themeColor") == "blue" }
        accent(Res.string.settings_user_interface_theme_color_blue).assertIsSelected()
        // The icon's switch leaves the theme alone; which icon the two ask for is AppIconColorTest's.
        flipSwitch(Res.string.settings_app_icon_launcher)
        waitForLibrary { stored("isAppIconThemed") == "false" && stored("themeColor") == "blue" }
        pick(color(Res.string.settings_user_interface_theme_color_red))
        waitForLibrary { stored("themeColor") == "red" && stored("accentColor") == null }
        accent(Res.string.settings_user_interface_theme_color_red).assertIsSelected()

        pick(accent(Res.string.settings_user_interface_theme_color_teal))
        waitForLibrary { stored("accentColor") == "teal" }
        pick(color(Res.string.settings_user_interface_theme_color_campfire))
        waitForLibrary { stored("themeColor") != "red" }
        assertNoAccents()
        assertNoIconSwitch()

        restart()
        openSettingsCategory(string(Res.string.settings_general))
        pick(color(Res.string.settings_user_interface_theme_color_blue))
        waitForLibrary { stored("themeColor") == "blue" }
        accent(Res.string.settings_user_interface_theme_color_teal).assertIsSelected()
        onNode(hasText(string(Res.string.settings_app_icon_launcher))).assertIsOff()
        flipSwitch(Res.string.settings_app_icon_launcher)
        // A default is left out of the stored preferences, so the key goes rather than turning true.
        waitForLibrary { stored("isAppIconThemed") == null && stored("themeColor") == "blue" }
        onNode(hasText(string(Res.string.settings_app_icon_launcher))).assertIsOn()
    }

    @Test
    fun `the onboarding offers the accent once a plain color is picked`() = runAppTest(isFirstRun = true) {
        pick(color(Res.string.settings_user_interface_theme_color_blue))
        waitForLibrary { stored("themeColor") == "blue" }
        // The accent is asked with the look of the chords, after the welcome and the instrument's page.
        repeat(2) { tap(hasText(string(Res.string.onboarding_next)) and hasClickAction()) }
        pick(accent(Res.string.settings_user_interface_theme_color_teal))
        waitForLibrary { stored("accentColor") == "teal" }
        accent(Res.string.settings_user_interface_theme_color_teal).assertIsSelected()
    }

    private fun AppTestScope.assertNoAccents() = onNode(hasText(string(Res.string.settings_accent_color))).assertDoesNotExist()

    /** Hidden rather than disabled where the icon is the app's own whichever way it is set. */
    private fun AppTestScope.assertNoIconSwitch() = onNode(hasText(string(Res.string.settings_app_icon_launcher))).assertDoesNotExist()

    private fun AppTestScope.color(name: StringResource) = onNode(hasContentDescription(string(name)))

    /** Told apart from the theme color of the same name by the setting's own in front of it, as a screen reader says it. */
    private fun AppTestScope.accent(name: StringResource) =
        onNode(hasContentDescription(listOf(string(Res.string.settings_accent_color), string(name)).joinIsolated(" · ")))

    private fun AppTestScope.pick(disc: SemanticsNodeInteraction) {
        disc.performScrollTo()
        disc.performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun AppTestScope.stored(key: String) = storedPreferences()[key]?.jsonPrimitive?.contentOrNull
}
