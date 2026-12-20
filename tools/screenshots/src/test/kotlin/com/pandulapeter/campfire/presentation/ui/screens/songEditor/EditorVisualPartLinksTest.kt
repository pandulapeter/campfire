/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_go_to_part
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * On the editor's Visual pane, in a phone's window, the names of parts in a head's notes are links: a hidden grid's name
 * of a part heard under it takes the page down to the part, and the part's name of the grid it is played over takes it
 * back up to the grid.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualPartLinksTest {

    @Test
    fun `a grid’s link to a part and the part’s link to the grid each bring the other into view`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        val toPart = hasContentDescription(text(Res.string.backing_go_to_part, PART)) and hasClickAction()
        val toGrid = hasContentDescription(text(Res.string.backing_go_to_part, GRID)) and hasClickAction()
        val lastLine = hasContentDescription(LAST_LINE)
        assertTrue(!isOnScreen(lastLine), "The part was on the screen from the start.")
        tap(toPart)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(lastLine) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !isOnScreen(toPart) }
        tap(toGrid)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(toPart) }
    }

    @Test
    fun `a rename of a part undone on the Visual pane gives the grid’s link back its longer name and redone takes it again`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openVisualPane()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(linkTo(PART)).fetchSemanticsNodes().isNotEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        onNode(hasSetTextAction()).performTextReplacement(SONG.replace(PART, SHORTER_PART))
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        // Visual comes back to the part holding the caret, at the song's end, far below the grid: up there as a user scrolls,
        // from the page's middle, under the bars.
        waitForIdle()
        repeat(MAX_SWIPES) { if (onAllNodes(linkTo(SHORTER_PART)).fetchSemanticsNodes().isEmpty()) onRoot().performTouchInput { swipeDown(startY = centerY, endY = bottom) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(linkTo(SHORTER_PART)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(linkTo(PART)).fetchSemanticsNodes().isNotEmpty() }
        onNode(linkTo(SHORTER_PART)).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.song_editor_redo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(linkTo(SHORTER_PART)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.linkTo(part: String) = hasContentDescription(text(Res.string.backing_go_to_part, part)) and hasClickAction()

    /** Whether a node [matcher] matches is drawn whole inside the window. */
    private fun AppTestScope.isOnScreen(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().any { node ->
        val bounds = node.boundsInRoot
        bounds.height > 0f && bounds.top >= 0f && bounds.bottom <= windowSize.height
    }

    private fun AppTestScope.openVisualPane() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_SWIPES = 10
        const val TITLE = "Campfire visual part links test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_part_links.cho"
        const val GRID = "Groundwork"
        const val PART = "Last verse"
        const val SHORTER_PART = "End"
        const val VERSES = 8
        const val LAST_LINE = "[G]Embers in the [C]morning"
        val SONG = buildString {
            append("{title: $TITLE}\n{artist: Campfire Tests}\n\n")
            append("{start_of_grid: label=\"$GRID\"}\n{x_campfire_hidden}\n| G . . . | C . . . |\n{end_of_grid}\n\n")
            repeat(VERSES) { verse -> append("{start_of_verse}\nPaper boats number ${verse + 1} on the river\nLanterns drifting on the water\n{end_of_verse}\n\n") }
            append("{start_of_verse: $PART}\n{x_campfire_over: $GRID}\n$LAST_LINE\n{end_of_verse}\n")
        }
    }
}
