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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_cut
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.openSong
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.scrollRange
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songScroll
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.unclippedBounds
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A song too long to be laid out whole says where it stops: under its last line shown, over none of its lines, and clear
 * of the step buttons beside it.
 */
@OptIn(ExperimentalTestApi::class)
internal class CutSongNoticeTest {

    @Test
    fun `in pages the notice of a song cut short stands under its last line`() = runAppTest(
        window = DESKTOP_WINDOW,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        assertNoticeUnderLastLine()
    }

    @Test
    fun `in one column the notice of a song cut short stands under its last line`() = runAppTest(
        songLayout = SongLayout.CONTINUOUS,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        assertNoticeUnderLastLine()
    }

    @Test
    fun `by column the notice of a song cut short stands under its last line and over the step buttons`() = runAppTest(
        window = DESKTOP_WINDOW,
        pageTurn = PageTurn.COLUMN,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        assertNoticeUnderLastLine()
    }

    @Test
    fun `on a phone the notice of a song cut short stands under its last line and over the step buttons`() = runAppTest(
        window = TestWindow.PHONE,
        pageTurn = PageTurn.COLUMN,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        assertNoticeUnderLastLine()
    }

    @Test
    fun `the notice of a song cut short is in the last column of one turned column by column`() = runAppTest(
        window = DESKTOP_WINDOW,
        pageTurn = PageTurn.COLUMN,
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n\n${"A line\n".repeat(5_000)}".encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        assertNoticeWholeAtEnd()
    }

    @Test
    fun `by column the notice of a cut song folded to fit the screen stands under it`() = runAppTest(
        window = DESKTOP_WINDOW,
        pageTurn = PageTurn.COLUMN,
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n\n{start_of_verse: Folded}\n${"A line\n".repeat(5_000)}{end_of_verse}\n".encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("Folded") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText("Folded") and hasClickAction()).performClick()
        waitForIdle()
        val notice = onNode(hasText(string(Res.string.song_details_cut)), useUnmergedTree = true).fetchSemanticsNode().unclippedBounds()
        val section = onNode(hasText("Folded") and hasClickAction()).fetchSemanticsNode().unclippedBounds()
        assertTrue(notice.top >= section.bottom, "The notice at $notice covers the song at $section.")
    }

    private fun AppTestScope.assertNoticeUnderLastLine() {
        openSong(TITLE)
        val notice = onNode(hasText(string(Res.string.song_details_cut)), useUnmergedTree = true).fetchSemanticsNode().unclippedBounds()
        val first = onNode(hasText(lineOf(section = 1, line = 1)), useUnmergedTree = true).fetchSemanticsNode().unclippedBounds()
        val last = onNode(hasText(lineOf(section = SHOWN_SECTIONS, line = LINES_PER_SECTION)), useUnmergedTree = true).fetchSemanticsNode().unclippedBounds()
        assertTrue(notice.top >= last.bottom, "The notice at $notice is not under the last line shown at $last.")
        assertTrue(!notice.overlaps(first), "The notice at $notice covers the first line at $first.")
        assertNoticeWholeAtEnd()
    }

    /**
     * Stepped to the song's end, all of the notice is on the screen and no control beside it covers it: only those holding all
     * of it, such as the song's own press, may overlap it.
     */
    private fun AppTestScope.assertNoticeWholeAtEnd() {
        waitUntil(timeoutMillis = 10_000) { songScroll() != null }
        waitForIdle()
        // Hundreds of steps down the screen are passed over; a song in columns side by side has nothing to scroll it by but steps.
        val scroll = checkNotNull(songScroll())
        val length = checkNotNull(scroll.scrollRange()).maxValue()
        scroll.config.getOrNull(SemanticsActions.ScrollBy)?.action?.let { scrollBy -> runOnUiThread { scrollBy(0f, length - STEPPED_LENGTH).let {} } }
        waitForIdle()
        // Where it stands still it has been read: the scroll itself may have a little of the page's padding left to go.
        var presses = 0
        var place = -1f
        while (songPlace() > place) {
            assertTrue(presses++ < MAX_PRESSES, "The song's end is not reached.")
            place = songPlace()
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
        }
        val node = onNode(isNotice(), useUnmergedTree = true).fetchSemanticsNode()
        val shownNotice = node.boundsInRoot
        assertTrue(shownNotice.height > 0f && shownNotice.height >= node.size.height - 1f, "Only $shownNotice of a notice of ${node.size} is on the screen.")
        onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.boundsInRoot }.forEach { control ->
            val holdsNotice = control.contains(shownNotice.topLeft) && control.contains(shownNotice.bottomRight - Offset(1f, 1f))
            assertTrue(holdsNotice || !shownNotice.overlaps(control), "The notice at $shownNotice runs under the control at $control.")
        }
    }

    private fun AppTestScope.songPlace() = checkNotNull(songScroll()?.scrollRange()).value()

    private fun AppTestScope.isNotice() = hasText(string(Res.string.song_details_cut))

    private companion object {
        /** More than the song in columns side by side takes to be read. */
        const val MAX_PRESSES = 400

        /** How much of the end of a song read down the screen is stepped through, in pixels. */
        const val STEPPED_LENGTH = 2_000f

        const val TITLE = "Campfire cut song test"
        const val SONG_PATH = "songs/campfire_tests-cut_song.cho"
        const val LINES_PER_SECTION = 10

        /** As many sections as the song view's budget of lines holds, whole; the song goes on past them. */
        const val SHOWN_SECTIONS = 300

        fun lineOf(section: Int, line: Int) = "Verse $section, line $line"

        val SONG = "{title: $TITLE}\n\n" + (1..SHOWN_SECTIONS + 10).joinToString("\n\n") { section ->
            (1..LINES_PER_SECTION).joinToString("\n") { line -> lineOf(section, line) }
        } + "\n"
    }
}

/** A window wide enough for the step buttons to stand beside the song rather than under it. */
private val DESKTOP_WINDOW = TestWindow(width = 800.dp, height = 600.dp)
