/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.input.ImeAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_clear
import com.pandulapeter.campfire.presentation.resources.songs_create_song
import com.pandulapeter.campfire.presentation.resources.songs_duplicate_song
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class NewSongDialogTest {

    @Test
    fun `a cancelled new song writes nothing`() = runAppTest {
        val before = songFileNames()
        openNewSong()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(TITLE)
        onNodeWithContentDescription(string(Res.string.close)).performClick()
        waitForIdle()
        onNodeWithText(string(Res.string.create)).assertDoesNotExist()
        // A write goes to the disk after the sheet is gone, so a second song created the same way is what tells that the
        // first one would have arrived by now.
        openNewSong()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(OTHER_TITLE)
        onNodeWithText(string(Res.string.create)).performClick()
        waitForLibrary { songFileNames().size > before.size }
        assertEquals(before + "another_song_from_a_test.cho", songFileNames())
    }

    @Test
    fun `a field emptied with its clear button is the one typed in next`() = runAppTest {
        openNewSong()
        onAllNodes(hasSetTextAction())[1].performTextInput("Artist")
        onAllNodes(hasSetTextAction())[0].performTextInput(TITLE)
        waitForIdle()
        onAllNodesWithContentDescription(string(Res.string.songs_clear))[1].performClick()
        onAllNodes(hasSetTextAction())[1].assertIsFocused()
    }

    @Test
    fun `a double-tapped create writes one file`() = runAppTest {
        val before = songFileNames()
        openNewSong()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(TITLE)
        onNodeWithText(string(Res.string.create)).performTouchInput { doubleClick() }
        waitForLibrary { songFileNames().size > before.size }
        // The song opens in the editor once it is written, which is as long as a second write would take as well.
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodesWithText(TITLE).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertEquals(before + "new_song_from_a_test.cho", songFileNames())
    }

    @Test
    fun `closing a new song's editor lands on the song rather than on the list`() = runAppTest {
        val before = songFileNames()
        openNewSong()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(TITLE)
        onNodeWithText(string(Res.string.create)).performClick()
        waitForLibrary { songFileNames().size > before.size }
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodesWithContentDescription(string(Res.string.close)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription(string(Res.string.close)).performClick()
        waitForIdle()
        // The song list's New song button is only there on the list; the song's own screen shows its title.
        onNodeWithContentDescription(string(Res.string.songs_new_song)).assertDoesNotExist()
        onAllNodesWithText(TITLE).onFirst().assertExists()
    }

    @Test
    fun `a double click on what opens the sheet leaves it open and a later press beside it closes it`() = listOf(3, 6, 12, 20, 30).forEach { framesBetween ->
        runAppTest(window = TestWindow.TABLET) {
            onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
            val item = onNode(hasText(string(Res.string.songs_create_song)) and hasClickAction())
            val beside = item.fetchSemanticsNode().boundsInRoot.center
            mainClock.autoAdvance = false
            item.performClick()
            repeat(framesBetween) { mainClock.advanceTimeByFrame() }
            pressAt(beside)
            mainClock.autoAdvance = true
            waitForIdle()
            onNodeWithText(string(Res.string.create)).assertExists("Closed by a second press $framesBetween frames after the first.")
            // The open sheet covers where the menu was, and never the window's top edge.
            pressAt(Offset(x = beside.x, y = 2f))
            waitForIdle()
            onNodeWithText(string(Res.string.create)).assertDoesNotExist()
        }
    }

    @Test
    fun `a new song asks for its title and artist alone and the keyboard's Done creates it`() = runAppTest {
        val before = songFileNames()
        openNewSong()
        val fields = onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        fields.assertCountEquals(2)
        fields[0].performTextInput(TITLE)
        assertEquals(ImeAction.Next, fields[0].fetchSemanticsNode().config[SemanticsProperties.ImeAction])
        fields[1].performTextInput("Campfire Tests")
        fields[1].performImeAction()
        waitForLibrary { songFileNames().size > before.size }
        assertEquals(before + "campfire_tests-new_song_from_a_test.cho", songFileNames())
    }

    @Test
    fun `a duplicate is told apart by its subtitle and keeps what the form does not ask for`() = runAppTest(
        libraryFiles = mapOf("songs/original.cho" to "{title: $TITLE}\n{artist: Campfire Tests}\n{album: Embers}\n\nWords\n".encodeToByteArray()),
    ) {
        val before = songFileNames()
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(TITLE)))
        tap(hasText(string(Res.string.songs_duplicate_song)) and hasClickAction())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        val fields = onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        fields.assertCountEquals(3)
        fields[1].performTextInput("Live")
        fields[2].performImeAction()
        waitForLibrary { songFileNames().size > before.size }
        val copy = songFileNames().single { it !in before }
        assertEquals(
            "{title: $TITLE}\n{subtitle: Live}\n{artist: Campfire Tests}\n{album: Embers}\n\nWords\n",
            File(songsFolder, copy).readText(),
        )
    }

    /** A press at [position] of the window, on whatever is on top there. */
    private fun AppTestScope.pressAt(position: Offset) = onAllNodes(isRoot()).onLast().performTouchInput { click(position) }

    private fun AppTestScope.openNewSong() {
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        onNode(hasText(string(Res.string.songs_create_song)) and hasClickAction()).performClick()
    }
}

private const val TITLE = "New Song from a Test"
private const val OTHER_TITLE = "Another Song from a Test"
private const val EDITOR_TIMEOUT_MILLIS = 10_000L
