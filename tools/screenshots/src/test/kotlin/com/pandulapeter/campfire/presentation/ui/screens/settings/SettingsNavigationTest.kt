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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.settings_group_sync
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_sync_not_connected
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings' categories: the list a narrow window opens on, and the pane a wide one keeps beside their pages. */
@OptIn(ExperimentalTestApi::class)
internal class SettingsNavigationTest {

    @Test
    fun `a narrow window lists every category and a back from one returns to the list before leaving Settings`() = runAppTest {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        assertNull(openCategory())
        listOf(
            Res.string.settings_general,
            Res.string.settings_group_sync,
            Res.string.settings_library,
            Res.string.settings_features,
            Res.string.preferences_page_song,
            Res.string.chords,
            Res.string.metronome,
            Res.string.backing,
            Res.string.settings_about,
        ).forEach { onNode(row(string(it))).assertExists("${string(it)} is not listed.") }

        openSettingsCategory(string(Res.string.settings_features))
        assertEquals(SettingsCategory.FEATURES, openCategory())
        onNode(row(string(Res.string.settings_general))).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.back)) and hasClickAction())
        assertNull(openCategory())
        onNode(row(string(Res.string.settings_general))).assertExists()

        openSettingsCategory(string(Res.string.settings_about))
        pressBack()
        assertNull(openCategory())
        pressBack()
        assertEquals(listOf(CampfireDestination.Songs), runOnIdle { viewModel.navigator.backStack.toList() })
    }

    @Test
    fun `a back gesture shows the list under the page it is dragged off, and one called off keeps the page`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        val general = row(string(Res.string.settings_general))
        startBackGesture()
        waitForIdle()
        dragBackGesture(0.5f)
        waitForIdle()
        onNode(general).assertExists()
        cancelBackGesture()
        waitForIdle()
        assertEquals(SettingsCategory.FEATURES, openCategory())
        onNode(general).assertDoesNotExist()

        swipeBack()
        assertNull(openCategory())
        onNode(general).assertExists()
    }

    @Test
    fun `a page follows the finger as a card over the list which gives way a short way under a scrim`() = runAppTest {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        val general = row(string(Res.string.settings_general))
        val back = hasContentDescription(string(Res.string.back)) and hasClickAction()
        fun start(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().positionInRoot.x
        val listStart = start(general)
        val width = onRoot().fetchSemanticsNode().size.width
        // Above everything either of them draws, where the gesture uncovers the list and where the page still covers it.
        fun brightnessOfListAndPage() = onRoot().captureToImage().toPixelMap().let { it[2, 4].luminance() to it[width * 3 / 4, 4].luminance() }
        val (background, _) = brightnessOfListAndPage()

        openSettingsCategory(string(Res.string.settings_features))
        val pageStart = start(back)
        startBackGesture()
        waitForIdle()
        dragBackGesture(0.5f)
        waitForIdle()
        assertEquals(pageStart + width * 0.5f, start(back), absoluteTolerance = width * 0.02f)
        assertEquals(listStart - width * 0.06f, start(general), absoluteTolerance = width * 0.01f)
        val (list, page) = brightnessOfListAndPage()
        assertTrue(list < background * 0.9f, "The list is not darkened under the page: $list, from $background.")
        assertEquals(background, page, absoluteTolerance = 0.01f, message = "The page is not opaque")
        cancelBackGesture()
        waitForIdle()
        assertEquals(pageStart, start(back))
    }

    @Test
    fun `a press on the list while the page over it is still leaving opens nothing`() = runAppTest {
        openSettingsCategory(string(Res.string.settings_features))
        mainClock.autoAdvance = false
        onNode(hasContentDescription(string(Res.string.back)) and hasClickAction()).performTouchInput { click() }
        repeat(FRAMES_INTO_POP) { mainClock.advanceTimeByFrame() }
        onNode(row(string(Res.string.settings_general))).performTouchInput { click(centerLeft + Offset(20f, 0f)) }
        mainClock.autoAdvance = true
        waitForIdle()
        assertNull(openCategory())
        tap(row(string(Res.string.settings_general)))
        assertEquals(SettingsCategory.GENERAL, openCategory())
    }

    @Test
    fun `the list says that nothing is connected to sync with`() = runAppTest(isSyncConnected = false) {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        onNode(hasText(string(Res.string.settings_group_sync)) and hasText(string(Res.string.settings_sync_not_connected)) and hasClickAction()).assertExists()
    }

    @Test
    fun `a wide window opens on General beside the pane and picking it again leaves no step for a back to take`() = runAppTest(window = WIDE_WINDOW) {
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        val general = hasText(string(Res.string.settings_general)) and isSelectable()
        onNode(general).assertIsSelected()

        tap(hasText(string(Res.string.settings_about)) and isSelectable())
        assertEquals(SettingsCategory.ABOUT, openCategory())
        tap(general)
        onNode(general).assertIsSelected()
        pressBack()
        assertEquals(listOf(CampfireDestination.Songs), runOnIdle { viewModel.navigator.backStack.toList() })
    }

    @Test
    fun `every line of the list is whole on the smallest phone in every language`() = APP_LANGUAGES.forEach { language ->
        runAppTest(appearance = TestAppearance(language = language, textScale = 1.3f)) {
            tap(hasText(string(Res.string.settings)) and hasClickAction())
            val texts = onAllNodes(hasAnyAncestor(hasScrollAction()) and isText, useUnmergedTree = true).fetchSemanticsNodes()
            assertTrue(texts.size >= SettingsCategory.entries.size, "${language.id}: only ${texts.size} texts are listed.")
            texts.forEach { assertTrue(it.textLayout.isWhole, "${language.id}: \"${it.config.getOrNull(SemanticsProperties.Text)}\" is cut short.") }
        }
    }

    /** Switches the backing tracks off and on on the Features page, and follows where About, listed after theirs, is drawn in the pane. */
    @Test
    fun `the categories after one whose feature is switched off or on glide into place in the pane`() = runAppTest(window = WIDE_WINDOW) {
        openSettingsCategory(string(Res.string.settings_features))
        val about = hasText(string(Res.string.settings_about)) and isSelectable()
        fun place() = runWithoutImplicitWait { onNode(about).fetchSemanticsNode().positionInRoot.y }
        val withCategory = place()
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
            assertTrue(if (isEnabled) after == withCategory else after < before, "The category after is at $after, from $before.")
            assertTrue(places.count { it > minOf(before, after) && it < maxOf(before, after) } > 2, "The category after jumped: $places.")
            assertEquals(places.sortedBy { if (isEnabled) it else -it }, places, "The category after went back on its way.")
        }
    }

    private fun AppTestScope.openCategory() = runOnIdle { viewModel.navigator.settingsCategory }

    private fun row(title: String) = hasText(title) and hasClickAction() and hasAnyAncestor(hasScrollAction())

    private companion object {
        /** More frames than a category takes to come or go. */
        const val FRAMES = 60

        /** Enough for the leaving page to have cleared the start of the list's rows, and too few for it to be gone. */
        const val FRAMES_INTO_POP = 12

        /** Wide enough for the category pane. */
        val WIDE_WINDOW = TestWindow(width = 1100.dp, height = 800.dp)

        val isText = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
    }
}
