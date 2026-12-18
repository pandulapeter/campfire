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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.song_editor_draft_restored
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_artist
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_title
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.presentation.resources.songs_update_file_name
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openNewSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class SongLifeFlowTest {

    @Test
    fun `a song written, left unsaved, restarted, saved, renamed, and deleted survives each start as the user left it`() = runAppTest {
        openNewSong()
        onNode(hasText(string(Res.string.song_editor_insert_artist), substring = true) and hasSetTextAction()).performTextInput(ARTIST)
        onNode(hasText(string(Res.string.song_editor_insert_title)) and hasSetTextAction()).performTextInput(TITLE)
        tap(hasText(string(Res.string.create)) and hasClickAction())
        waitForLibrary { NAME in songFileNames() }
        awaitText(TITLE)

        val field = onNode(hasSetTextAction())
        field.performTextInputSelection(TextRange(field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.length))
        field.performTextInput("\n$LINE")
        waitForIdle()
        restart()
        // The snackbar is a short one, which the restart's own wait may outlast, so it is looked for at once.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(string(Res.string.song_editor_draft_restored)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText(LINE, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(LINE in File(songsFolder, NAME).readText())

        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { LINE in File(songsFolder, NAME).readText() }
        // The draft goes as soon as nothing is left unsaved, before the editor is closed.
        waitForLibrary { !File(dataDirectory, "preferences/editor-draft.json").exists() }
        tap(hasContentDescription(string(Res.string.close)))

        tap(hasText(TITLE, substring = true) and hasClickAction())
        tap(hasText(string(Res.string.song_details_metadata_edit)) and hasClickAction())
        onNode(hasText(string(Res.string.song_editor_insert_title)) and hasSetTextAction()).performTextReplacement(NEW_TITLE)
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { "{title: $NEW_TITLE}" in File(songsFolder, NAME).readText() }
        tap(hasContentDescription(string(Res.string.close)) and hasAnyAncestor(isDialog()))
        // A tap while the About the song sheet is still sliding away lands on its scrim, not on the screen under it.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        tap(hasContentDescription(string(Res.string.songs_actions)))
        // The entry is offered only once the library has read the saved file again and found its name out of date.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.songs_update_file_name)) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        tap(hasText(string(Res.string.songs_update_file_name)) and hasClickAction())
        waitForLibrary { NEW_NAME in songFileNames() && NAME !in songFileNames() }

        restart()
        awaitText(NEW_TITLE)
        onNodeWithText(TITLE, substring = true).assertDoesNotExist()
        tap(hasText(NEW_TITLE, substring = true) and hasClickAction())
        awaitText(LINE)

        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
        val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(delete).fetchSemanticsNodes().isNotEmpty() }
        tap(delete)
        waitForLibrary { NEW_NAME !in songFileNames() }

        restart()
        awaitText(HOUSE_TITLE)
        onNodeWithText(NEW_TITLE, substring = true).assertDoesNotExist()
        assertEquals(setOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE), songFileNames())
    }

    @Test
    fun `a song saved after its file changed elsewhere keeps both versions and says where the other one is`() = runAppTest {
        openEditor()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        val field = onAllNodes(hasSetTextAction()).onFirst()
        field.performTextInputSelection(TextRange(field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text.length))
        field.performTextInput("\n$LINE")
        val song = File(songsFolder, HOUSE_OF_THE_RISING_SUN)
        // As a sync run or another app writes it while the editor is open.
        song.writeText(song.readText() + "\n$ELSEWHERE\n")
        val before = songFileNames()

        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { LINE in song.readText() && songFileNames().size == before.size + 1 }
        val copy = (songFileNames() - before).single()
        assertTrue(ELSEWHERE in File(songsFolder, copy).readText() && ELSEWHERE !in song.readText())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(copy, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.awaitText(text: String) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }
}

private const val TITLE = "A Flow Song"
private const val ARTIST = "Campfire Tests"
private const val NAME = "campfire_tests-a_flow_song.cho"
private const val NEW_TITLE = "A Renamed Flow Song"
private const val NEW_NAME = "campfire_tests-a_renamed_flow_song.cho"
private const val LINE = "Sung by a flow test"
private const val ELSEWHERE = "Written on another device"
private const val HOUSE_TITLE = "House of the Rising Sun"
private const val TIMEOUT_MILLIS = 10_000L
