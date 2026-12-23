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
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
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
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class NavigationLabelsTest {

    @Test
    fun `the five item navigation bar cuts no label it shows in any language at the default and a large text size`() {
        LARGE_TEXT_SCALES.forEach { textScale ->
            APP_LANGUAGES.forEach { language ->
                runAppTest(appearance = TestAppearance(language = language, textScale = textScale)) {
                    val labels = listOf(Res.string.songs, Res.string.setlists, Res.string.backing, Res.string.tools, Res.string.settings).map { string(it) }
                    val context = "${language.id} at ${textScale}x"
                    if (shownLabels().size == labels.size) {
                        assertWhole(context)
                    } else {
                        // Only the selected item is named, widened for it, so each is selected in turn.
                        labels.forEach { label ->
                            onAllNodes(hasText(label) and isTab).fetchSemanticsNodes().withIndex().maxBy { it.value.boundsInRoot.bottom }.index
                                .let { onAllNodes(hasText(label) and isTab)[it].performTouchInput { click() } }
                            waitForIdle()
                            assertEquals(listOf(label), shownLabels().map { it.text }, "$context: the bar names other items than the selected one.")
                            assertWhole(context)
                        }
                    }
                    labels.forEach { label ->
                        assertTrue(barItems().any { label in namesOf(it) }, "$context: the navigation item \"$label\" has no name for screen readers.")
                    }
                }
            }
        }
    }

    @Test
    fun `the navigation bar names every item where all of the labels fit and only the selected one where one would be cut`() {
        runAppTest {
            assertEquals(5, barItems().size)
            assertEquals(5, shownLabels().size, "English names every item of a fresh install's bar.")
        }
        runAppTest(appearance = TestAppearance(language = AppLanguage.FRENCH, textScale = 1.3f)) {
            assertEquals(listOf(string(Res.string.songs)), shownLabels().map { it.text }, "French at 1.3x cannot name five items.")
        }
        runAppTest(
            appearance = TestAppearance(language = AppLanguage.FRENCH, textScale = 1.3f),
            extraPreferences = mapOf("areSetlistsEnabled" to JsonPrimitive(false), "areBackingTracksEnabled" to JsonPrimitive(false)),
        ) {
            assertEquals(3, barItems().size)
            assertEquals(3, shownLabels().size, "French at 1.3x names every item of a three item bar.")
        }
    }

    /** The navigation items: tabs, as Settings' are too, which are above them, at the top of the window. */
    private fun AppTestScope.barItems(): List<SemanticsNode> {
        val tabs = onAllNodes(isTab).fetchSemanticsNodes()
        val bottom = tabs.maxOf { it.boundsInRoot.bottom }
        return tabs.filter { it.boundsInRoot.bottom == bottom }
    }

    /** The labels the bar draws: Material composes the ones it does not show too, unplaced, for screen readers. */
    private fun AppTestScope.shownLabels(): List<ShownLabel> {
        val bottom = barItems().first().boundsInRoot.bottom
        return onAllNodes(hasAnyAncestor(isTab) and SemanticsMatcher("has text") { SemanticsProperties.Text in it.config }, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { it.layoutInfo.isPlaced && it.boundsInRoot.bottom <= bottom && it.boundsInRoot.top >= bottom - BAR_HEIGHT && it.boundsInRoot.width > 0f }
            .map { ShownLabel(text = it.config[SemanticsProperties.Text].joinToString { text -> text.text }, node = it) }
    }

    private fun AppTestScope.assertWhole(context: String) = shownLabels().forEach {
        assertTrue(it.node.textLayout.isWhole, "$context: the navigation label \"${it.text}\" is cut short.")
    }

    /** What a screen reader calls the item: Android's do not find a label that is composed but not placed. */
    private fun AppTestScope.namesOf(item: SemanticsNode) = item.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() } +
        shownLabels().filter { it.node.boundsInRoot.center in item.boundsInRoot }.map { it.text }

    private class ShownLabel(val text: String, val node: SemanticsNode)

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private companion object {
        val LARGE_TEXT_SCALES = listOf(1f, 1.3f)

        /** Taller than the bar, shorter than the window above it, where Settings' tabs are. */
        const val BAR_HEIGHT = 120f
    }
}
