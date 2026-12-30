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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_pause
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_play
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.label
import com.pandulapeter.campfire.screenshots.leaves
import com.pandulapeter.campfire.screenshots.runAppTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** A song laid out by the window it is read in, the window changing under it as a foldable's or a desktop's does. */
@OptIn(ExperimentalTestApi::class)
internal class AutomaticSongLayoutTest {

    @Test
    fun `an open song goes from one column to pages and back as its window does, the choice staying automatic`() = runAppTest(
        window = TestWindow.PHONE,
        songs = listOf(LONG_SONG_FILE),
        songLayout = SongLayout.AUTOMATIC,
    ) {
        openSong(LONG_SONG_TITLE)
        assertTrue(isShown(Res.string.song_details_auto_scroll_play), "A narrow window has no column that scrolls by itself.")
        unfold()
        waitForIdle()
        assertFalse(isShown(Res.string.song_details_auto_scroll_play), "An unfolded window taller than wide is not set in pages.")
        fold()
        waitForIdle()
        assertTrue(isShown(Res.string.song_details_auto_scroll_play), "The window folded again did not bring the column back.")
        assertEquals(SongLayout.AUTOMATIC, viewModel.preferencesController.userPreferences.value?.songLayout)
    }

    @Test
    fun `unfolding stops a song scrolling by itself, and folding again does not start it`() = runAppTest(
        window = TestWindow.PHONE,
        songs = listOf(LONG_SONG_FILE),
        songLayout = SongLayout.AUTOMATIC,
    ) {
        openSong(LONG_SONG_TITLE)
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeBy(CHANGE_MILLIS)
            assertTrue(isShown(Res.string.song_details_auto_scroll_pause), "The song does not scroll by itself.")
            val top = linesInPlace()
            mainClock.advanceTimeBy(LEAD_IN_MILLIS)
            assertNotEquals(top, linesInPlace(), "The song has not moved by the time its lead-in is over.")
            unfold()
            mainClock.advanceTimeBy(CHANGE_MILLIS)
            val unfolded = linesInPlace()
            mainClock.advanceTimeBy(LEAD_IN_MILLIS)
            assertEquals(unfolded, linesInPlace(), "The pages move by themselves.")
            fold()
            mainClock.advanceTimeBy(CHANGE_MILLIS)
            assertTrue(isShown(Res.string.song_details_auto_scroll_play), "The song scrolls on after its pages.")
        } finally {
            mainClock.autoAdvance = true
        }
    }

    private fun AppTestScope.isShown(description: StringResource) =
        onAllNodes(hasContentDescription(string(description))).fetchSemanticsNodes().isNotEmpty()

    private fun AppTestScope.linesInPlace() = songScroll()?.leaves().orEmpty().map { it.label() to it.boundsInRoot }

    private fun AppTestScope.unfold() = resizeWindow(680.dp, 840.dp)

    private fun AppTestScope.fold() = resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height)

    private companion object {
        const val CHANGE_MILLIS = 1_500L

        /** Longer than the lines above the reading line take to play, which the song holds still for. */
        const val LEAD_IN_MILLIS = 40_000L
    }
}

private const val LONG_SONG_FILE = "campfire_tests-the_long_road_north.cho"
private const val LONG_SONG_TITLE = "The Long Road North"
