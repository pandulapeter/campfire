/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_above
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_within_background
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.resources.settings_chord_backgrounds
import com.pandulapeter.campfire.presentation.resources.settings_show_chords
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Background behind chords: its switch in the settings, its question in the onboarding, and what it draws on an open song. */
@OptIn(ExperimentalTestApi::class)
internal class ChordBackgroundDisplayTest {

    @Test
    fun `the switch is off by default and stays with inline chords but leaves with the chords`() = runAppTest {
        openSettingsTab(string(Res.string.preferences_page_song))
        val switch = hasText(string(Res.string.settings_chord_backgrounds)) and isToggleable()
        onNode(switch).assertIsOff()
        tap(switch)
        onNode(switch).assertIsOn()
        tap(hasText(string(Res.string.settings_show_chords_inline)) and isToggleable())
        onNode(switch).assertIsOn()
        tap(hasText(string(Res.string.settings_show_chords)) and isToggleable())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(switch).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `chords over the words and among them stand on their color once switched on`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG_TEXT.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(CHORDED_LINE), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        listOf(false, true).forEach { isInline ->
            viewModel.preferencesController.setChordsShownInline(isInline)
            viewModel.preferencesController.setChordBackgroundsShown(false)
            val bare = chordColoredPixels()
            viewModel.preferencesController.setChordBackgroundsShown(true)
            val onBackgrounds = chordColoredPixels()
            assertTrue(bare > 0, "No chord is drawn in its color.")
            assertTrue(onBackgrounds > bare * 2, "$onBackgrounds pixels are in the chords' color on backgrounds, and $bare without them (inline: $isInline).")
        }
    }

    @Test
    fun `the chords of a grid and of a tab stand on their color as those of the lyrics do`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to GRID_AND_TAB_TEXT.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(TAB_CHORDS, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        val bare = pixelsByColor()
        viewModel.preferencesController.setChordBackgroundsShown(true)
        val onBackgrounds = pixelsByColor()
        // Drawn in the theme's color of chords, which a song's own reaches only over its lyrics.
        val (color, count) = onBackgrounds.maxBy { (color, count) -> count - (bare[color] ?: 0) }
        val before = bare[color] ?: 0
        assertTrue(before > 0, "The backgrounds are in a color no chord was drawn in.")
        assertTrue(count > before * 2, "$count pixels are in the chords' color on backgrounds, and $before without them.")
    }

    @Test
    fun `the onboarding asks for one look of the chords`() = runAppTest(isFirstRun = true) {
        // Look, Instrument, Features, and Chords: the page about how chords look is the fourth after the welcome.
        repeat(4) { tap(hasText(string(Res.string.onboarding_next)) and hasClickAction()) }
        onNode(hasText(string(Res.string.onboarding_chords_above))).assertIsSelected()
        val card = hasText(string(Res.string.onboarding_chords_within_background))
        tap(card)
        onNode(card).assertIsSelected()
        onNode(hasText(string(Res.string.onboarding_chords_above))).assertIsNotSelected()
        val preferences = viewModel.userPreferences.value
        assertEquals(true to true, preferences?.areChordsShownInline to preferences?.areChordBackgroundsShown)
    }

    /** How much of the window is in the song's `{chordcolour}` once it has settled, which nothing but its chords are in. */
    private fun AppTestScope.chordColoredPixels() = pixelsByColor()[Color.Red.toArgb()] ?: 0

    private fun AppTestScope.pixelsByColor(): Map<Int, Int> {
        waitForIdle()
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        waitForIdle()
        val pixels = captureWindow().toPixelMap()
        return (0 until pixels.height).flatMap { y -> (0 until pixels.width).map { x -> pixels[x, y].toArgb() } }.groupingBy { it }.eachCount()
    }
}

private const val TITLE = "Chord background test"
private const val SONG_PATH = "songs/campfire_tests-chord_background_test.cho"
private const val CHORDED_LINE = "[G]Amazing [D]grace"
private const val SONG_TEXT = "{title: $TITLE}\n{chordcolour: red}\n$CHORDED_LINE\n"
private const val TAB_CHORDS = "Am      C"
private const val GRID_AND_TAB_TEXT =
    "{title: $TITLE}\n{start_of_grid}\n| G . D . |\n{end_of_grid}\n{start_of_tab}\n  $TAB_CHORDS\ne|--5---|--3---|\nB|--5---|--1---|\n{end_of_tab}\n"
private const val SETTLING_MILLIS = 3_000L
private const val TIMEOUT_MILLIS = 10_000L
