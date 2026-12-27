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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test
    fun `the tabs after one whose feature is switched off or on glide into place in the tab row`() =
        assertTabsGlide(window = TestWindow.PHONE, position = { it.x })

    @Test
    fun `the tabs after one whose feature is switched off or on glide into place in the category pane`() =
        assertTabsGlide(window = TestWindow(width = 1100.dp, height = 800.dp), position = { it.y })

    /** Switches the backing tracks off and on on the Features tab, and follows where the About tab, one of those after theirs, is drawn. */
    private fun assertTabsGlide(window: TestWindow, position: (Offset) -> Float) = runAppTest(window = window) {
        openSettingsTab(string(Res.string.settings_features))
        val about = hasText(string(Res.string.settings_about)) and isSelectable()
        fun place() = runWithoutImplicitWait { position(onNode(about).fetchSemanticsNode().positionInRoot) }
        val withTab = place()
        listOf(false, true).forEach { isEnabled ->
            val before = place()
            mainClock.autoAdvance = false
            runOnIdle { viewModel.preferencesController.setBackingTracksEnabled(isEnabled) }
            val places = List(FRAMES) {
                mainClock.advanceTimeByFrame()
                place()
            }
            mainClock.autoAdvance = true
            waitForIdle()
            val after = place()
            assertTrue(if (isEnabled) after == withTab else after < before, "The tab after is at $after, from $before.")
            assertTrue(places.count { it > minOf(before, after) && it < maxOf(before, after) } > 2, "The tab after jumped: $places.")
            assertEquals(places.sortedBy { if (isEnabled) it else -it }, places, "The tab after went back on its way.")
        }
    }

    private companion object {
        /** More frames than a tab takes to come or go. */
        const val FRAMES = 60
    }
}
