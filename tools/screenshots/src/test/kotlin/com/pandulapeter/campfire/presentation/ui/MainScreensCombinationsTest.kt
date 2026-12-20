/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesContext
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.CrashRecorder
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.checkCombinations
import com.pandulapeter.campfire.screenshots.cutTexts
import com.pandulapeter.campfire.screenshots.leaves
import com.pandulapeter.campfire.screenshots.misplaced
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.show
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test

/**
 * The main screens, the song editor, and the Preferences sheet under every pair of their settings
 * ([mainScreensSettings]): each screen left on is reached from the navigation and each one switched off is not, and
 * nothing on any of them is drawn over another or out of the window.
 */
@OptIn(ExperimentalTestApi::class)
internal class MainScreensCombinationsTest {

    @Test
    fun `every pair of settings keeps the main screens whole and within reach on a phone`() = checkIn(TestWindow.PHONE)

    @Test
    fun `every pair of settings keeps the main screens whole and within reach on a phone on its side`() = checkIn(TestWindow.PHONE_ON_ITS_SIDE)

    @Test
    fun `every pair of settings keeps the main screens whole and within reach on a tablet`() = checkIn(TestWindow.TABLET)

    @Test
    fun `every pair of settings keeps the main screens whole and within reach on a desktop`() = checkIn(TestWindow.DESKTOP)

    private fun checkIn(window: TestWindow) = CrashRecorder().use { crashes ->
        runAppTest(window = window, songs = SONGS, setlists = listOf(DATED_SETLIST)) {
            val start = MainScreens(checkNotNull(viewModel.preferencesController.userPreferences.value))
            checkCombinations(mainScreensSettings, start, crashes, isShownHere = { it.window === window }) { screens, _ ->
                show(screens.preferences, screens.textScale)
                // Worked out of the preferences on the app's own threads, so a moment after them.
                val expected = CampfireDestination.TopLevel.entries.filter { it.isOn(screens) }
                waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.preferencesController.topLevelDestinations.value == expected }
                // Settings' tabs are named as some of the navigation's items are, so it is left first, and where it is all
                // there is, the others are not looked for.
                runOnIdle { viewModel.navigator.updateBackStack { if (size > 1) removeAll { it == CampfireDestination.Settings } } }
                waitForIdle()
                val screensToOpen = MAIN_SCREENS.filter { (destination, _) -> expected.size > 1 || destination == CampfireDestination.Settings }
                screensToOpen.flatMap { (destination, name) -> problemsOf(screens, destination, string(name)) } + editorProblems(screens) + preferencesProblems()
            }
        }
    }

    private fun AppTestScope.problemsOf(screens: MainScreens, destination: CampfireDestination.TopLevel, name: String): List<String> {
        val isExpected = destination.isOn(screens)
        val items = navigationItems(name)
        // A bar with no room for every tool holds them behind one item, which opens the last of them used.
        if (items.isEmpty() && destination in CampfireDestination.TopLevel.tools) navigationItems(string(Res.string.tools)).firstOrNull()?.let { press(it) }
        val item = navigationItems(name).firstOrNull() ?: return if (isExpected) listOf("$name is not in the navigation.") else emptyList()
        if (!isExpected) return listOf("$name is in the navigation though switched off.")
        press(item)
        val top = runOnIdle { viewModel.navigator.backStack.last() }
        return if (top == destination) onRoot(useUnmergedTree = true).fetchSemanticsNode().problems(this, name) else listOf("$name opens $top.")
    }

    private fun CampfireDestination.TopLevel.isOn(screens: MainScreens) = with(screens.preferences) {
        when (this@isOn) {
            CampfireDestination.Songs -> areSongsEnabled
            CampfireDestination.Setlists -> areSongsEnabled && areSetlistsEnabled
            CampfireDestination.Backing -> areBackingTracksEnabled
            CampfireDestination.Metronome -> isMetronomeEnabled
            CampfireDestination.Tuner -> isTunerEnabled
            CampfireDestination.Chords -> isChordLibraryEnabled
            CampfireDestination.Scales -> areScalesEnabled
            CampfireDestination.Settings -> true
        }
    }

    private fun AppTestScope.editorProblems(screens: MainScreens): List<String> {
        if (!screens.preferences.areSongsEnabled || screens.preferences.isPerformanceModeEnabled) return emptyList()
        runOnIdle { viewModel.navigator.updateBackStack { add(CampfireDestination.SongEditor(fileName = HOUSE_OF_THE_RISING_SUN)) } }
        waitForIdle()
        return onRoot(useUnmergedTree = true).fetchSemanticsNode().problems(this, "The editor").also { pressBack() }
    }

    private fun AppTestScope.preferencesProblems() = PreferencesPage.entries.flatMap { page ->
        val sheet = DialogType.Preferences(PreferencesContext.SONG_DETAILS, page)
        runOnIdle { viewModel.dialogHost.showDialog(sheet) }
        waitForIdle()
        onNode(isDialog(), useUnmergedTree = true).fetchSemanticsNode().problems(this, "Preferences' $page page").also { pressBack() }
    }

    private fun SemanticsNode.problems(test: AppTestScope, screen: String): List<String> {
        val nodes = leaves()
        return (misplaced(nodes, test.windowSize) + cutTexts(nodes)).map { "$screen: $it" }
    }

    /** The navigation's items called [name], none of Settings' tabs, which are above them and share some names. */
    private fun AppTestScope.navigationItems(name: String) = onAllNodes((hasText(name) or hasContentDescription(name)) and hasClickAction() and isChoice)
        .fetchSemanticsNodes()

    private fun AppTestScope.press(node: SemanticsNode) {
        onNode(SemanticsMatcher("is the item pressed") { it.id == node.id }).performTouchInput { click() }
        waitForIdle()
    }

    private companion object {
        val SONGS = listOf("campfire_tests-the_long_road_north.cho", "campfire_tests-shir_aroch.cho", "campfire_tests-spoken_word_around_the_fire.cho")

        const val TIMEOUT_MILLIS = 10_000L

        val MAIN_SCREENS: List<Pair<CampfireDestination.TopLevel, StringResource>> = listOf(
            CampfireDestination.Songs to Res.string.songs,
            CampfireDestination.Setlists to Res.string.setlists,
            CampfireDestination.Backing to Res.string.backing,
            CampfireDestination.Metronome to Res.string.metronome,
            CampfireDestination.Tuner to Res.string.tuner,
            CampfireDestination.Chords to Res.string.chords,
            CampfireDestination.Scales to Res.string.scales,
            CampfireDestination.Settings to Res.string.settings,
        )

        val isChoice = SemanticsMatcher("is one of a few to pick") { it.config.getOrNull(SemanticsProperties.Role) in listOf(Role.Tab, Role.RadioButton) }
    }
}
