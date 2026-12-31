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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.model.ChordProLink
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.fillSongMetadata
import com.pandulapeter.campfire.presentation.ui.showSongDetailsLookup
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Fields opened on text the library already had, longer than the field lets anybody type. */
@OptIn(ExperimentalTestApi::class)
internal class StoredTextFieldsTest {

    @Test
    fun `a letter typed into an over-long title or description takes nothing out of it`() = runAppTest(
        libraryFiles = mapOf(SETLIST_PATH to """{"title": "$LONG_TITLE", "description": "$LONG_DESCRIPTION", "date": "2020-01-01", "songs": []}""".encodeToByteArray()),
    ) {
        runOnIdle { viewModel.dialogHost.showDialog(DialogType.EditSetlist(viewModel.libraryState.setlists.value.single { it.title == LONG_TITLE })) }
        waitForIdle()
        assertShownFromItsStart(field = 1)
        listOf(0, 1).forEach { typeInto(it, at = 0, words = "x") }
        assertEquals(listOf(LONG_TITLE, LONG_DESCRIPTION), listOf(0, 1).map { textOf(it) })
        // A sentence moved is taken out first, and there is room for it again.
        onAllNodes(formField)[1].performTextInputSelection(TextRange(0, 100))
        onAllNodes(formField)[1].performTextInput("")
        typeInto(1, at = textOf(1).length, words = LONG_DESCRIPTION.take(100))
        assertEquals(LONG_DESCRIPTION.drop(100) + LONG_DESCRIPTION.take(100), textOf(1))
        recreate()
        // A sheet that has just come up takes a press for the second of a double tap.
        mainClock.advanceTimeBy(SHEET_OPENING_MILLIS)
        assertShownFromItsStart(field = 1)
        assertEquals(LONG_DESCRIPTION.drop(100) + LONG_DESCRIPTION.take(100), textOf(1))
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { LONG_DESCRIPTION.drop(100) + LONG_DESCRIPTION.take(100) in File(library, SETLIST_PATH).readText() }
        assertTrue(LONG_TITLE in File(library, SETLIST_PATH).readText())
    }

    @Test
    fun `a duration reached by the keyboard is typed on from its end wherever its caret was sent`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n{duration: 4:28}\n\nWords\n".encodeToByteArray()),
    ) {
        val song = viewModel.libraryState.allSongs.value.single { it.title == TITLE }
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }
        runOnIdle { viewModel.songMetadataEditing.showSongMetadataDialog(song, SongEditTarget.File(song.fileName)) }
        waitForIdle()
        val duration = onAllNodes(formField).fetchSemanticsNodes().lastIndex
        onAllNodes(formField)[duration].performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onAllNodes(formField)[duration].performTextInput("5")
        waitForIdle()
        assertEquals("4285", textOf(duration))
        typeInto(duration, at = 1, words = "7")
        assertEquals("42857", textOf(duration))
    }

    @Test
    fun `what the lookup fills into the form is shown from its start`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n\nWords\n".encodeToByteArray()),
    ) {
        val song = viewModel.libraryState.allSongs.value.single { it.title == TITLE }
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }
        runOnIdle { viewModel.songMetadataEditing.showSongMetadataDialog(song, SongEditTarget.File(song.fileName)) }
        waitForIdle()
        mainClock.advanceTimeBy(SHEET_OPENING_MILLIS)
        val form = viewModel.dialogHost.visibleDialog.value as DialogType.SongMetadata
        runOnIdle { viewModel.showSongDetailsLookup(form, form.values) }
        waitForIdle()
        runOnIdle {
            val lookup = viewModel.dialogHost.visibleDialog.value as DialogType.SongDetailsLookup
            viewModel.fillSongMetadata(lookup, form.values + (ChordProMetadataFields.Field.ALBUM to LONG_TITLE))
            viewModel.dialogHost.dismissSheet(lookup)
        }
        waitForIdle()
        mainClock.advanceTimeBy(SHEET_OPENING_MILLIS)
        val album = onAllNodes(formField).fetchSemanticsNodes().indexOfFirst { it.config[SemanticsProperties.InputText].text == LONG_TITLE }
        assertShownFromItsStart(field = album)
    }

    @Test
    fun `a year no field would take is left as it is by a tap and an arrow key and a keyboard taking it up`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n{year: $DATE}\n\nWords\n".encodeToByteArray()),
    ) {
        val song = viewModel.libraryState.allSongs.value.single { it.title == TITLE }
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }
        runOnIdle { viewModel.songMetadataEditing.showSongMetadataDialog(song, SongEditTarget.File(song.fileName)) }
        waitForIdle()
        mainClock.advanceTimeBy(SHEET_OPENING_MILLIS)
        val year = onAllNodes(formField).fetchSemanticsNodes().indexOfFirst { it.config[SemanticsProperties.InputText].text == DATE }
        fun assertUntouched(by: String) {
            waitForIdle()
            assertEquals(DATE, textOf(year), by)
            onNode(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog())).assertIsNotEnabled()
        }
        onAllNodes(formField)[year].performScrollTo().performTouchInput { click(center) }
        assertUntouched("A tap.")
        onAllNodes(formField)[year].performTextInputSelection(TextRange(3))
        assertUntouched("The caret moved.")
        pressKeyAtOnce(Key.DirectionRight)
        assertUntouched("An arrow key.")
        runOnUiThread { inputMethod.compose(0, 4) }
        assertUntouched("Letters taken up by the keyboard.")
        runOnUiThread { inputMethod.finishComposing() }
        typeInto(year, at = DATE.length, words = "5")
        assertEquals("1969", textOf(year), "A date typed into is its year.")
    }

    @Test
    fun `a letter taken back before the next frame is gone from the form and from an address`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n\nWords\n".encodeToByteArray()),
    ) {
        val song = viewModel.libraryState.allSongs.value.single { it.title == TITLE }
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }
        runOnIdle { viewModel.songMetadataEditing.showSongMetadataDialog(song, SongEditTarget.File(song.fileName)) }
        waitForIdle()
        assertTakenBack(TITLE, field = 0)
        runOnIdle { viewModel.dialogHost.setVisibleDialog(DialogType.SongLinks(song = song, links = listOf(ChordProLink(url = ADDRESS)), target = SongEditTarget.File(song.fileName))) }
        waitForIdle()
        assertTakenBack(ADDRESS, field = 1)
    }

    /** Edits a field whose caret is not at the end of [text], where taking the letter back leaves it: one left where it was is never reported by Compose. */
    private fun AppTestScope.assertTakenBack(text: String, field: Int) {
        onAllNodes(formField)[field].performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        val replace = checkNotNull(onAllNodes(formField)[field].fetchSemanticsNode().config[SemanticsActions.SetText].action)
        runOnUiThread { listOf(text + "d", text).forEach { assertTrue(replace(AnnotatedString(it))) } }
        waitForIdle()
        assertEquals(text, textOf(field))
    }

    private val formField = hasSetTextAction() and hasAnyAncestor(isDialog())

    private fun AppTestScope.typeInto(field: Int, at: Int, words: String) {
        onAllNodes(formField)[field].performTextInputSelection(TextRange(at))
        waitForIdle()
        onAllNodes(formField)[field].performTextInput(words)
        waitForIdle()
    }

    /** A field scrolls to its caret, with the focus or without it. */
    private fun AppTestScope.assertShownFromItsStart(field: Int) =
        assertEquals(TextRange.Zero, onAllNodes(formField)[field].fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange])

    private fun AppTestScope.textOf(field: Int) = onAllNodes(formField)[field].fetchSemanticsNode().config[SemanticsProperties.InputText].text

    private companion object {
        const val TITLE = "Campfire stored test"
        const val DATE = "1969-07-20"
        const val ADDRESS = "https://example.com/picture.png"
        const val SONG_PATH = "songs/stored.cho"
        const val SETLIST_PATH = "setlists/stored.setlist.json"
        const val SHEET_OPENING_MILLIS = 1_000L
        val LONG_TITLE = (1..20).joinToString(" ") { "title$it" }
        val LONG_DESCRIPTION = (1..60).joinToString(" ") { "word$it" }
    }
}
