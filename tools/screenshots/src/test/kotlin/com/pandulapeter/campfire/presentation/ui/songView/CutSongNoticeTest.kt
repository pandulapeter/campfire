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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_cut
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.openSong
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
        // Where the notice is read, at the song's end, no control beside it covers it: only those holding all of it, such
        // as the song's own press, may overlap it.
        onNode(hasText(string(Res.string.song_details_cut)), useUnmergedTree = true).performScrollTo()
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(hasText(string(Res.string.song_details_cut))), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> scrollBy(0f, 1_000f).let {} }
        waitForIdle()
        val shownNotice = onNode(hasText(string(Res.string.song_details_cut)), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.boundsInRoot }.forEach { control ->
            val holdsNotice = control.contains(shownNotice.topLeft) && control.contains(shownNotice.bottomRight - Offset(1f, 1f))
            assertTrue(holdsNotice || !shownNotice.overlaps(control), "The notice at $shownNotice runs under the control at $control.")
        }
    }

    private companion object {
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
