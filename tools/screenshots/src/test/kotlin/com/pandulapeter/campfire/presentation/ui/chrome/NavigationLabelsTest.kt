/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class NavigationLabelsTest {

    @Test
    fun `the selected item of the five item navigation bar is named whole at a large text size in every language`() {
        APP_LANGUAGES.forEach { language ->
            runAppTest(appearance = TestAppearance(language = language, textScale = 1.3f)) {
                val labels = listOf(Res.string.songs, Res.string.setlists, Res.string.backing, Res.string.tools, Res.string.settings).map { string(it) }
                labels.forEach { label ->
                    onAllNodes(barItem(label))[barItemIndex(label)].performTouchInput { click() }
                    waitForIdle()
                    val shown = onAllNodes(hasText(label) and hasAnyAncestor(isTab and isSelected()), useUnmergedTree = true)
                        .fetchSemanticsNodes()
                        .maxBy { it.boundsInRoot.bottom }
                    assertTrue(shown.textLayout.isWhole, "${language.id}: the navigation label \"$label\" is cut short.")
                    // The others show no label, which Material composes anyway, unplaced, for screen readers to read.
                    labels.filter { it != label }.forEach { other ->
                        assertNotNull(
                            onAllNodes(barItem(other) and !isSelected()).fetchSemanticsNodes().maxByOrNull { it.boundsInRoot.bottom },
                            "${language.id}: the unselected navigation item \"$other\" has no name for screen readers.",
                        )
                    }
                }
            }
        }
    }

    /** The navigation items are tabs, and so are Settings' (one named Backing too), which are above the bar. */
    private fun barItem(label: String) = hasText(label) and isTab

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun AppTestScope.barItemIndex(label: String) =
        onAllNodes(barItem(label)).fetchSemanticsNodes().withIndex().maxBy { it.value.boundsInRoot.bottom }.index
}
