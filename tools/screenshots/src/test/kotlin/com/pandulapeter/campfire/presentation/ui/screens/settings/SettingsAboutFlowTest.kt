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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.style.TextDirection
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.open_source_licenses_show
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.settings_open_source_licenses
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings' About tab: a component's license opened from the list of open-source licenses, and Settings picked again. */
@OptIn(ExperimentalTestApi::class)
internal class SettingsAboutFlowTest {

    @Test
    fun `a license is written from the left in Hebrew`() = runAppTest(appearance = TestAppearance(language = AppLanguage.HEBREW)) {
        openInterLicense()
        val line = onAllNodes(hasText(INTER_LICENSE_LINE, substring = true) and hasAnyAncestor(isDialog()), useUnmergedTree = true).fetchSemanticsNodes().first()
        assertEquals(TextDirection.Ltr, line.textLayout.layoutInput.style.textDirection)
    }

    @Test
    fun `a component of the open-source list shows its license, and Settings picked again goes back to its first tab`() = runAppTest {
        openInterLicense()
        pressBack()
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }

        // Picking Settings again takes the About tab, scrolled down to the licenses, to its top, and only then to the first tab.
        val settings = hasText(string(Res.string.settings)) and hasClickAction()
        tap(settings)
        val about = hasText(string(Res.string.settings_about)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        onNode(about).assertIsSelected()
        tap(settings)
        val general = hasText(string(Res.string.settings_general)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(general).fetchSemanticsNodes().any { it.config.getOrElse(SemanticsProperties.Selected) { false } }
        }
        onNode(general).assertIsSelected()
    }

    private fun AppTestScope.openInterLicense() {
        openSettingsTab(string(Res.string.settings_about))
        val licenses = hasText(string(Res.string.settings_open_source_licenses)) and hasClickAction()
        onNode(licenses).performScrollTo()
        tap(licenses)
        val inter = hasText(INTER) and hasClickLabel(string(Res.string.open_source_licenses_show))
        val list = hasScrollToNodeAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(list).fetchSemanticsNodes().isNotEmpty() }
        onNode(list).performScrollToNode(inter)
        tap(inter)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(INTER_LICENSE_LINE, substring = true) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val INTER = "Inter"
        const val INTER_LICENSE_LINE = "SIL OPEN FONT LICENSE Version 1.1"
    }
}
