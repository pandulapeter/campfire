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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_tracks
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.settings_everything_off
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.settings_show_chords
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.tapScrolledTo
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class FeaturesOffFlowTest {

    @Test
    fun `every screen switched off while it is open leaves for the next one still on, across restarts, down to Settings alone`() = runAppTest {
        // Each switch moves the home to the next main screen still on, in the navigation's order.
        switchOff(Res.string.setlists, "areSetlistsEnabled", home = CampfireDestination.Songs)
        switchOff(Res.string.songs, "areSongsEnabled", home = CampfireDestination.Metronome)
        switchOff(Res.string.metronome, "isMetronomeEnabled", home = CampfireDestination.Tuner)

        restart()
        awaitHome(CampfireDestination.Tuner)
        listOf(Res.string.setlists, Res.string.songs, Res.string.metronome).forEach { assertNoItem(it) }

        switchOff(Res.string.tuner, "isTunerEnabled", home = CampfireDestination.Backing)
        switchOff(Res.string.backing, "areBackingTracksEnabled", home = CampfireDestination.Chords, switchTitle = Res.string.backing_tracks)
        switchOff(Res.string.chords, "isChordLibraryEnabled", home = CampfireDestination.Scales)
        switchOff(Res.string.scales, "areScalesEnabled", home = null)
        awaitText(string(Res.string.settings_everything_off))
        repeat(2) { pressBack() }
        awaitHome(CampfireDestination.Settings)

        restart()
        awaitHome(CampfireDestination.Settings)
        // The tab is not handed over, so Settings opens on General.
        tap(features())
        awaitText(string(Res.string.settings_everything_off))
        flip(switch(Res.string.songs))
        // A default is left out of the stored preferences, so the key goes rather than turning true.
        waitForLibrary { stored("areSongsEnabled") == null }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(navigationItem(Res.string.songs)).fetchSemanticsNodes().isNotEmpty() }
        repeat(2) { pressBack() }
        awaitHome(CampfireDestination.Songs)

        openSong()
        awaitChordLines(present = true)
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction())
        tapScrolledTo(hasText(string(Res.string.settings_show_chords)) and isToggleable())
        // Stored inverted: the switch shows chords, the preference keeps lyrics only.
        waitForLibrary { stored("isLyricsOnlyModeEnabled") == true }
        pressBack()
        awaitChordLines(present = false)

        restart()
        openSong()
        awaitChordLines(present = false)
    }

    /**
     * Opens the screen named [title] where it is still a screen of its own, switches it off on Settings' Features tab
     * (its row named [switchTitle] where the feature is named apart from its screen), and leaves Settings: its item is
     * gone, and the app is on [home], or on Settings where nothing else is left.
     */
    private fun AppTestScope.switchOff(
        title: StringResource,
        key: String,
        home: CampfireDestination?,
        switchTitle: StringResource = title,
    ) {
        if (onAllNodes(navigationItem(title)).fetchSemanticsNodes().isNotEmpty()) tap(navigationItem(title))
        openSettingsTab(string(Res.string.settings_features))
        flip(switch(switchTitle))
        waitForLibrary { stored(key) == false }
        if (home == null) return
        repeat(2) { pressBack() }
        awaitHome(home)
        assertNoItem(title)
    }

    /** Flips a Features switch, scrolled into view first: the page's last rows start under the navigation bar. */
    private fun AppTestScope.flip(switch: SemanticsMatcher) {
        onNode(switch).performScrollTo()
        onNode(switch).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun AppTestScope.awaitHome(home: CampfireDestination) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runOnIdle { viewModel.navigator.backStack.toList() } == listOf(home)
    }

    private fun AppTestScope.assertNoItem(title: StringResource) = assertEquals(0, onAllNodes(navigationItem(title)).fetchSemanticsNodes().size)

    private fun AppTestScope.awaitText(text: String) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** Waits for the song's lyrics to show with chord lines among them, or with none: a screen drawing nothing has neither. */
    private fun AppTestScope.awaitChordLines(present: Boolean) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        val descriptions = onAllNodes(SemanticsMatcher("is described") { SemanticsProperties.ContentDescription in it.config }, useUnmergedTree = true)
            .fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        // A line with chords is described with them inline; one without is plain text.
        val isShown = descriptions.any { LYRIC in it } || onAllNodes(hasText(LYRIC, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        isShown && descriptions.any { LYRIC in it && '[' in it } == present
    }

    private fun AppTestScope.stored(key: String) = storedPreferences()[key]?.jsonPrimitive?.boolean

    private fun AppTestScope.switch(title: StringResource) = hasText(string(title)) and isToggleable()

    private fun AppTestScope.features() = hasText(string(Res.string.settings_features)) and hasClickAction()

    /** The navigation's item of a main screen, looked for only outside Settings, whose switches and tabs share its name. */
    private fun AppTestScope.navigationItem(title: StringResource) = hasText(string(title)) and hasClickAction() and !isToggleable()
}

/** Words of the song's first line, which a chord between them would not split. */
private const val LYRIC = "house in"
private const val TIMEOUT_MILLIS = 10_000L
