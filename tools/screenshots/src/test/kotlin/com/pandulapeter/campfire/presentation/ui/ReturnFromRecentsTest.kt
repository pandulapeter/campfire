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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_choose_songs
import com.pandulapeter.campfire.presentation.resources.songs_choose_setlists
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.returnFromRecents
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the user finds on going back to the app from Recents once Android has ended it in the background: what was left. */
@OptIn(ExperimentalTestApi::class)
internal class ReturnFromRecentsTest {

    @Test
    fun `the songs list is where it was`() = runAppTest(libraryFiles = songFiles) {
        onNode(hasScrollToIndexAction()).performScrollToIndex(LIST_INDEX)
        swipeListUp()
        val left = shownSongs()
        kill(isReturnedTo = true)
        assertEquals(left, shownSongs())
    }

    /** Where the list stood is among what the screens save, so without that the list starts as one just opened does. */
    @Test
    fun `the songs list is at its top without what the screens saved`() = runAppTest(libraryFiles = songFiles) {
        val top = shownSongs()
        onNode(hasScrollToIndexAction()).performScrollToIndex(LIST_INDEX)
        waitForIdle()
        returnFromRecents(areScreensSaved = false)
        assertEquals(top, shownSongs())
    }

    @Test
    fun `the setlists list is where it was`() = runAppTest(libraryFiles = songFiles + setlistFile(LONG_SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        assertSetlistsListKept()
    }

    @Test
    fun `the setlists list is where it was, on the setlist chosen to be open`() = runAppTest(
        libraryFiles = songFiles + setlistFile(LONG_SETLIST) + setlistFile(LISTED_FIRST_SETLIST, date = "2020-02-02", songs = songNames.take(3)),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(LONG_SETLIST) and hasClickAction())
        assertSetlistsListKept()
    }

    /** A list barely longer than the window is taken off its end by anything in it that comes back shorter and grows from there. */
    @Test
    fun `the setlists list is at its end, under a summary that waits for the songs`() = runAppTest(
        window = TestWindow(640.dp, 230.dp),
        platform = ImpersonatedPlatform.WINDOWS,
        setlists = listOf(DATED_SETLIST),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        swipeListUp()
        val row = hasText(string(Res.string.setlists_choose_songs)) and hasClickAction()
        val left = onNode(row).fetchSemanticsNode().positionInRoot
        kill(isReturnedTo = true)
        waitForIdle()
        assertEquals(left, onNode(row).fetchSemanticsNode().positionInRoot)
    }

    private fun AppTestScope.assertSetlistsListKept() {
        awaitWholeList()
        onNode(hasScrollToIndexAction()).performScrollToIndex(LIST_INDEX)
        waitForIdle()
        val left = shownSongs()
        kill(isReturnedTo = true)
        awaitWholeList()
        assertEquals(left, shownSongs())
    }

    /** The app is shown while the library is still read, a batch of songs at a time. */
    private fun AppTestScope.awaitWholeList() {
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.setlistsController.setlistsWithSongs.value.isLibraryRead }
        waitForIdle()
    }

    @Test
    fun `the Choose setlists sheet is open`() = runAppTest(libraryFiles = songFiles + setlistFile(LONG_SETLIST)) {
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText(RISING_SUN_TITLE))
        tap(hasContentDescription(string(Res.string.songs_choose_setlists)) and hasAnyAncestor(hasText(RISING_SUN_TITLE)))
        val sheetRow = hasText(LONG_SETLIST) and hasAnyAncestor(isDialog())
        onNode(sheetRow).assertIsDisplayed()
        kill(isReturnedTo = true)
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.savedDialogRestorer.isSettled.value }
        waitForIdle()
        onNode(sheetRow).assertIsDisplayed()
    }

    @Test
    fun `the editor has the text typed into it, with what the screens saved and without`() = runAppTest {
        openEditor()
        onNode(hasSetTextAction()).performTextInput(TYPED)
        // Without first, straight after the typing, when only what the pause stores has it.
        listOf(false, true).forEach { areScreensSaved ->
            returnFromRecents(areScreensSaved)
            onNode(hasSetTextAction() and hasText(TYPED, substring = true)).assertExists()
        }
    }

    private fun AppTestScope.swipeListUp() {
        onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(startY = centerY + 50f, endY = centerY, durationMillis = 500) }
        waitForIdle()
    }

    /** Every generated song on screen and how far down it is. */
    private fun AppTestScope.shownSongs() = onAllNodes(hasText(SONG_TITLE, substring = true) and hasClickAction()).fetchSemanticsNodes()
        .associate { node -> node.config[SemanticsProperties.Text].first().text to node.positionInRoot.y }

    private companion object {
        const val TYPED = "Typed before the app was left"
        const val SONG_TITLE = "Numbered Song"
        /** Past the first two batches of the 64 songs the library is read in, so that the list first comes back too short for it. */
        const val LIST_INDEX = 150
        const val LONG_SETLIST = "The Long Set"
        const val LISTED_FIRST_SETLIST = "The Next Set"
        val songNames = (100..299).map { "campfire_tests-numbered_song_$it.cho" }
        val songFiles = songNames.associate { name -> "songs/$name" to "{title: $SONG_TITLE ${name.filter(Char::isDigit)}}\n{artist: Campfire Tests}\n\n[C]La la".encodeToByteArray() }

        fun setlistFile(title: String, date: String = "2020-01-01", songs: List<String> = songNames.drop(10)) = mapOf(
            "setlists/${title.lowercase().replace(' ', '_')}.setlist.json" to
                """{"title": "$title", "date": "$date", "songs": [${songs.joinToString { """{"file": "$it"}""" }}]}""".encodeToByteArray(),
        )
    }
}
