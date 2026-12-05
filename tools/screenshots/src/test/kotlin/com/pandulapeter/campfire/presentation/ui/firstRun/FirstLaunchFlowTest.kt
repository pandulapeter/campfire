/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.firstRun

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chord_names_title
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.confirm
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_start_playing
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_title
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.song_layout_title
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song

import com.pandulapeter.campfire.presentation.resources.whats_new_title
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.openOnboardingLastPage
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class FirstLaunchFlowTest {

    @Test
    fun `a first launch finished with its answers keeps them, and a demo song deleted, across every start`() = runAppTest(isFirstRun = true) {
        waitForLibrary { libraryFiles() == DEMO_LIBRARY }
        // Welcome, Look, and Instrument always show; the pager builds the next page ahead, so the Features page's title
        // exists before it is on screen and cannot tell when to stop.
        repeat(3) { tap(hasText(string(Res.string.onboarding_next)) and hasClickAction()) }
        tap(hasText(string(Res.string.metronome)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
        waitForLibrary { preferencesOrNull()?.get("isMetronomeEnabled")?.jsonPrimitive?.boolean == false }

        restart()
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertExists()
        openOnboardingLastPage()
        tap(hasText(string(Res.string.onboarding_start_playing)) and hasClickAction())
        waitForLibrary { isOnboardingPending() == false }
        awaitSongs(HOUSE_TITLE)

        tap(hasText(HOME_TITLE, substring = true) and hasClickAction())
        answerFirstSongQuestions()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
        deleteConfirmed()
        waitForLibrary { "songs/$HOME_ON_THE_RANGE" !in libraryFiles() }

        restart()
        awaitSongs(HOUSE_TITLE)
        onNodeWithText(string(Res.string.onboarding_welcome_title)).assertDoesNotExist()
        onNodeWithText(string(Res.string.whats_new_title, System.getProperty("campfire.screenshots.versionName"))).assertDoesNotExist()
        onNodeWithText(HOME_TITLE, substring = true).assertDoesNotExist()
        assertTrue("songs/$HOME_ON_THE_RANGE" !in libraryFiles())
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        // The tab row is not lazy, so a neighbour being there means the Metronome's would be too.
        onNode(settingsTab(string(Res.string.chords))).assertExists()
        onNode(settingsTab(string(Res.string.metronome))).assertDoesNotExist()
    }

    private fun AppTestScope.awaitSongs(title: String) {
        waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) { onAllNodesWithText(title, substring = true).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    /**
     * The two questions a first run asks over its first song, each confirmed: the layout, then, the song having a capo,
     * the chord names, which comes a moment after the first is put away and would otherwise cover what is tapped next.
     */
    private fun AppTestScope.answerFirstSongQuestions() {
        // The second can come up before the first has slid away, so each is told apart by its own title.
        listOf(Res.string.song_layout_title, Res.string.chord_names_title).forEach { title ->
            val question = hasText(string(title))
            val confirm = hasText(string(Res.string.confirm)) and hasClickAction() and hasAnyAncestor(isDialog() and hasAnyDescendant(question))
            waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) { onAllNodes(confirm).fetchSemanticsNodes().isNotEmpty() }
            tap(confirm)
            waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isEmpty() }
        }
        waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.deleteConfirmed() {
        val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = SONGS_TIMEOUT_MILLIS) { onAllNodes(delete).fetchSemanticsNodes().isNotEmpty() }
        tap(delete)
    }

    private fun settingsTab(name: String) = hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
}
