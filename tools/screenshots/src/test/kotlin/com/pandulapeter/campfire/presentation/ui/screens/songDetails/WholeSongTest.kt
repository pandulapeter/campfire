/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_section
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_scroll_down
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.show
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song read whole has no buttons that step through it, so none are left room for: the same songs are read whole turned
 * by the page, whose buttons stand beside the song, and by the column, whose buttons stand under it, and all of such a
 * song is on the screen. Asked of songs of ever more lines, some of which only just fit.
 */
@OptIn(ExperimentalTestApi::class)
internal class WholeSongTest {

    @Test
    fun `the same songs are read whole on a phone however they are turned`() = assertSameWholeSongs(TestWindow.PHONE)

    @Test
    fun `the same songs are read whole on a phone on its side however they are turned`() = assertSameWholeSongs(TestWindow.PHONE_ON_ITS_SIDE)

    @Test
    fun `the same songs are read whole in a small desktop window however they are turned`() = assertSameWholeSongs(TestWindow(width = 800.dp, height = 600.dp))

    @Test
    fun `the same songs are read whole on a tablet however they are turned`() = assertSameWholeSongs(TestWindow.TABLET)

    @Test
    fun `a song read whole shows no step buttons while the controls under it grow`() = assertNoStepsWhileControlsGrow(next = null)

    @Test
    fun `a song read whole with another after it is only stepped past while the controls under it grow`() = assertNoStepsWhileControlsGrow(next = HOUSE_OF_THE_RISING_SUN)

    private fun assertNoStepsWhileControlsGrow(next: String?) = runAppTest(window = TestWindow(width = 800.dp, height = 600.dp), libraryFiles = stacks.mapKeys { "songs/${it.key}" }) {
        val preferences = checkNotNull(viewModel.preferencesController.userPreferences.value).copy(areBackingTracksEnabled = false)
        var wholeCount = 0
        for (file in stacks.keys) {
            show(preferences.copy(areChordDiagramsEnabled = true), textScale = 1f)
            if (!isReadWhole(file, next)) continue
            wholeCount++
            show(preferences.copy(areChordDiagramsEnabled = false), textScale = 1f)
            // Its columns are set again once the page rests, so for these frames they may be too tall for it.
            mainClock.autoAdvance = false
            runOnUiThread { viewModel.preferencesController.changeUserPreferences { copy(areChordDiagramsEnabled = true) } }
            val nextSongButtons = countOf(Res.string.song_details_next_song)
            repeat(60) { frame ->
                mainClock.advanceTimeByFrame()
                assertTrue(!hasSteps(), "The step buttons are over $file in frame $frame of its chord diagrams arriving.")
                assertTrue(countOf(Res.string.song_details_next_song) == nextSongButtons, "The button does not go on to the next song from $file in frame $frame of its chord diagrams arriving.")
            }
            mainClock.autoAdvance = true
            waitForIdle()
        }
        assertTrue(wholeCount > 1, "$wholeCount of the songs are read whole.")
    }

    private fun AppTestScope.hasSteps() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
        listOf(Res.string.song_details_next_page, Res.string.song_details_next_section, Res.string.song_details_scroll_down).any { countOf(it) > 0 }

    private fun AppTestScope.countOf(description: StringResource) = onAllNodes(hasContentDescription(string(description)), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun assertSameWholeSongs(window: TestWindow) = runAppTest(window = window, libraryFiles = songs.mapKeys { "songs/${it.key}" }) {
        // The button that plays a backing is there whatever the song, and has a room of its own. The dock's chord diagrams are
        // taller for a song turned by the page (dockBudgetOf), which would leave the two songs pages of different heights.
        val preferences = checkNotNull(viewModel.preferencesController.userPreferences.value).copy(areBackingTracksEnabled = false, areChordDiagramsEnabled = false)
        val files = songs.keys.toList()
        val whole = listOf(UserPreferences.MIN_FONT_SCALE, UserPreferences.DEFAULT_FONT_SCALE, UserPreferences.MAX_FONT_SCALE).map { fontScale ->
            val (byPage, byColumn) = listOf(PageTurn.PAGE, PageTurn.COLUMN).map { pageTurn ->
                show(preferences.copy(pageTurn = pageTurn, fontScale = fontScale), textScale = 1f)
                if (System.getProperty(SWEEP).toBoolean()) (files + DEMO_SONGS).filter { isReadWhole(it) } else files.take(wholeCountOf(files))
            }
            assertEquals(byColumn, byPage, "Read whole by the column and by the page at text size $fontScale.")
            byPage
        }
        assertTrue(whole.any { it.isNotEmpty() && it.size < files.size }, "Every song or none is read whole at each text size, so nothing is told apart: $whole")
    }

    /** How many of [files], each longer than the one before it, are read whole, from the few of them it takes to find the last. */
    private fun AppTestScope.wholeCountOf(files: List<String>): Int {
        var whole = 0
        var stepped = files.size
        while (whole < stepped) {
            val middle = (whole + stepped) / 2
            if (isReadWhole(files[middle])) whole = middle + 1 else stepped = middle
        }
        return whole
    }

    /** Opens the song of [file] and answers whether nothing of it is left to step to, having checked that all of it is on screen then. */
    private fun AppTestScope.isReadWhole(file: String, next: String? = null): Boolean {
        runOnIdle {
            viewModel.navigator.updateBackStack {
                removeAll { it is CampfireDestination.SongDetails }
                add(CampfireDestination.SongDetails(listOfNotNull(file, next), setlistFileName = null, initialIndex = 0))
            }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { songScroll() != null }
        waitForIdle()
        if (hasSteps()) return false
        val song = checkNotNull(songScroll())
        val screen = song.boundsInRoot
        val hidden = songPieces(song, 0f).filter { it.bounds.top < screen.top || it.bounds.bottom > screen.bottom || it.bounds.left < screen.left || it.bounds.right > screen.right }
        assertTrue(hidden.isEmpty(), "$file has nothing to step to, and is not whole on the screen: ${hidden.map { it.text }}")
        return true
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L

        /** Whether every song is opened at every size, rather than the few on either side of the last one read whole. */
        const val SWEEP = "campfire.wholeSongSweep"
        val DEMO_SONGS = listOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE)

        /** By file name, four verses of ever more lines, set in as few columns as hold them. */
        val stacks = (3..12).associate { lines ->
            val verse = "{start_of_verse}\n" + "[E] [A] [E]\n".repeat(lines) + "{end_of_verse}\n\n"
            "campfire_tests-stack_of_$lines.cho" to "{title: Stack of $lines}\n{artist: Campfire Tests}\n\n${verse.repeat(4)}".encodeToByteArray()
        }

        /**
         * By file name, two verses of ever more lines of chords, side by side in any window: each is taller than the one
         * before it by less than the row of step buttons at a small text size, so one of them fits the page only without it.
         */
        val songs = (6..54 step 2).associate { lines ->
            val verse = "{start_of_verse}\n" + "[E] [A] [E]\n".repeat(lines) + "{end_of_verse}\n"
            "campfire_tests-of_$lines.cho" to "{title: Of $lines}\n{artist: Campfire Tests}\n\n$verse\n$verse".encodeToByteArray()
        }
    }
}
