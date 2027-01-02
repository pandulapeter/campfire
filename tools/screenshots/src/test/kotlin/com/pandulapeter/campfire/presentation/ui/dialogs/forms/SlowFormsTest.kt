/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.CreateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveSongContentUseCase
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_link_add
import com.pandulapeter.campfire.presentation.resources.song_details_lookup
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.KEYBOARD_HEIGHT
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The forms while what they write takes long, as it does while a sync run holds the library's files. */
@OptIn(ExperimentalTestApi::class)
internal class SlowFormsTest {

    /** Completed once the write under way is to end. */
    private val written = CompletableDeferred<Unit>()

    private val slowDisk = module {
        factory<CreateSongUseCase> {
            object : CreateSongUseCase {
                override suspend fun invoke(title: String, artist: String): Song {
                    written.await()
                    return Song(
                        fileName = "first.cho", title = title, artist = artist, key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
                        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
                    )
                }
            }
        }
        factory<SaveSongContentUseCase> {
            object : SaveSongContentUseCase {
                override suspend fun invoke(content: SongContent, expectedText: String): Nothing {
                    written.await()
                    throw OutOfSpaceException()
                }
            }
        }
        factory<EditSetlistUseCase> {
            object : EditSetlistUseCase {
                override suspend fun invoke(fileName: String, title: String, description: String, date: LocalDate, isCountdownShown: Boolean): Setlist {
                    written.await()
                    return Setlist(fileName = fileName, title = title, description = description, date = date, isArchived = false, entries = emptyList(), size = 0)
                }
            }
        }
        factory<CreateSetlistUseCase> {
            object : CreateSetlistUseCase {
                override suspend fun invoke(title: String, description: String, date: LocalDate, isCountdownShown: Boolean, entries: List<Setlist.Entry>, closingBreaks: List<Setlist.Break>): Setlist {
                    written.await()
                    return Setlist(
                        fileName = "first.setlist.json", title = title, description = description, date = date,
                        isCountdownShown = isCountdownShown, isArchived = false, entries = entries, size = 0,
                    )
                }
            }
        }
    }

    @Test
    fun `a new setlist's form gives its place to the song picker once written`() = runAppTest(extraFakes = listOf(slowDisk)) {
        openAndType(DialogType.NewSetlist, "First")
        tap(createButton())
        assertEquals(DialogType.NewSetlist, viewModel.dialogHost.visibleDialog.value)
        finishWriting()
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.dialogHost.visibleDialog.value is DialogType.SongPicker }
    }

    @Test
    fun `a second form keeps what is typed into it as the first one's setlist is written`() = assertSecondFormKept(DialogType.NewSetlist)

    @Test
    fun `a second form keeps what is typed into it as the first one's song is written`() = assertSecondFormKept(DialogType.NewSong)

    @Test
    fun `a form rests while it is written and is itself again where that fails`() = runAppTest(extraFakes = listOf(slowDisk)) {
        val song = viewModel.libraryState.allSongs.value.first { it.fileName == HOUSE_OF_THE_RISING_SUN }
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }
        runOnIdle { viewModel.songMetadataEditing.showSongMetadataDialog(song, SongEditTarget.File(song.fileName)) }
        val form = viewModel.dialogHost.visibleDialog.value
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(formField()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(formField()).onFirst().performTextReplacement("Typed")
        val field = onNode(formField() and hasText("Typed"))
        val save = onNode(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        val lookup = onNode(hasContentDescription(string(Res.string.song_details_lookup)) and hasClickAction() and hasAnyAncestor(isDialog()))

        save.assertIsEnabled().performClick()
        // Before the form is drawn again too, which is when the next press of a quick hand comes.
        field.performKeyInput { pressKey(Key.Backspace) }
        mainClock.advanceTimeBy(LONG_WAIT_MILLIS)
        waitForIdle()
        save.assertIsNotEnabled()
        assertFalse(viewModel.dialogHost.overlayState.hasUnsavedForm)
        lookup.performClick()
        field.performClick()
        waitForIdle()
        field.assertIsNotFocused()
        repeat(HEADER_BUTTONS + 1) {
            field.performKeyInput {
                pressKey(Key.Tab)
                pressKey(Key.Backspace)
            }
        }
        waitForIdle()
        assertEquals(form, viewModel.dialogHost.visibleDialog.value)
        field.assertTextContains("Typed")

        runOnIdle { written.complete(Unit) }
        waitForIdle()
        save.assertIsEnabled()
        assertTrue(viewModel.dialogHost.overlayState.hasUnsavedForm)
        field.performClick()
        field.performKeyInput { pressKey(Key.Backspace) }
        waitForIdle()
        onNode(formField() and hasText("Typed")).assertDoesNotExist()
        lookup.performClick()
        waitForIdle()
        assertNotEquals(form, viewModel.dialogHost.visibleDialog.value)
    }

    @Test
    fun `a row is not added to a form that is being written`() = runAppTest(extraFakes = listOf(slowDisk)) {
        val song = viewModel.libraryState.allSongs.value.first { it.fileName == HOUSE_OF_THE_RISING_SUN }
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }
        runOnIdle { viewModel.songMetadataEditing.showSongLinksDialog(song, SongEditTarget.File(song.fileName)) }
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(formField()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(formField()).onFirst().performTextReplacement("https://example.com/typed")
        waitForIdle()
        val rows = onAllNodes(formField()).fetchSemanticsNodes().size
        val add = onNode(hasContentDescription(string(Res.string.song_details_link_add)) and hasClickAction() and hasAnyAncestor(isDialog()))
        onNode(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        add.performClick()
        // As a screen reader presses it, and Enter or Space.
        add.performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(rows, onAllNodes(formField()).fetchSemanticsNodes().size)
        runOnIdle { written.complete(Unit) }
        waitForIdle()
        add.performClick()
        waitForIdle()
        assertTrue(onAllNodes(formField()).fetchSemanticsNodes().size > rows)
    }

    @Test
    fun `a form written under a question put over it is not open once that is answered`() = runAppTest(extraFakes = listOf(slowDisk)) {
        openAndType(DialogType.NewSetlist, "First")
        tap(createButton())
        val question = DialogType.LeaveForLink(isImport = false) {}
        runOnIdle { viewModel.dialogHost.showDialog(question) }
        assertEquals(listOf(DialogType.NewSetlist, question), viewModel.dialogHost.openDialogs.value)
        finishWriting()
        assertEquals(listOf<DialogType>(question), viewModel.dialogHost.openDialogs.value)
    }

    /** The keyboard, up while the form was typed into, goes as slowly as a phone's once no field has the focus. */
    @Test
    fun `a form written at once leaves as fast with the keyboard up as without`() = runAppTest(
        libraryFiles = mapOf("setlists/gig.setlist.json" to """{"title": "Gig", "date": "2020-01-01", "songs": []}""".encodeToByteArray()),
        extraFakes = listOf(slowDisk),
    ) {
        val form = DialogType.EditSetlist(viewModel.libraryState.setlists.value.single { it.title == "Gig" })
        written.complete(Unit)
        fun framesToLeave(keyboard: Dp): Int {
            openAndType(form, "Typed $keyboard")
            onAllNodes(formField()).onFirst().performClick()
            keyboardHeight = keyboard
            waitForIdle()
            val isFocused = isFocused() and formField()
            mainClock.autoAdvance = false
            // Not a click, with which the button of a desktop takes the focus from the field, as that of a phone does not.
            onNode(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog())).performSemanticsAction(SemanticsActions.OnClick)
            var frames = 0
            while (viewModel.dialogHost.visibleDialog.value != null && frames < MOST_FRAMES) {
                mainClock.advanceTimeByFrame()
                if (keyboardHeight > 0.dp && onAllNodes(isFocused).fetchSemanticsNodes().isEmpty()) keyboardHeight = maxOf(keyboardHeight - keyboard / KEYBOARD_SLIDE_FRAMES, 0.dp)
                frames++
            }
            mainClock.autoAdvance = true
            keyboardHeight = 0.dp
            waitForIdle()
            return frames
        }
        val withoutKeyboard = framesToLeave(0.dp)
        assertTrue(withoutKeyboard < MOST_FRAMES)
        assertEquals(withoutKeyboard, framesToLeave(KEYBOARD_HEIGHT))
    }

    private fun assertSecondFormKept(form: DialogType) = runAppTest(extraFakes = listOf(slowDisk)) {
        openAndType(form, "First")
        tap(createButton())
        tap(hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.dialogHost.visibleDialog.value == null }
        openAndType(form, "Second")
        finishWriting()
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), viewModel.navigator.backStack.toList())
        assertEquals(form, viewModel.dialogHost.visibleDialog.value)
        onNode(formField() and hasText("Second")).assertExists()
    }

    private fun AppTestScope.finishWriting() {
        runOnIdle { written.complete(Unit) }
        waitForIdle()
        mainClock.advanceTimeBy(SLIDE_MILLIS)
        waitForIdle()
    }

    private fun AppTestScope.openAndType(form: DialogType, typed: String) {
        runOnIdle { viewModel.dialogHost.showDialog(form) }
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(formField()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(formField()).onFirst().performTextReplacement(typed)
        waitForIdle()
    }

    private fun formField() = hasSetTextAction() and hasAnyAncestor(isDialog())

    private fun AppTestScope.createButton() = hasText(string(Res.string.create)) and hasClickAction() and hasAnyAncestor(isDialog())

    private companion object {
        /** Longer than a sheet takes to slide away. */
        const val SLIDE_MILLIS = 1_000L

        /** Longer than a form waits before it shows that it does. */
        const val LONG_WAIT_MILLIS = 500L

        /** How long a phone's keyboard takes to go, at sixty frames a second. */
        const val KEYBOARD_SLIDE_FRAMES = 18
        const val MOST_FRAMES = 300

        /** The close, lookup, and Save buttons, which Tab goes through on its way to the form's first field. */
        const val HEADER_BUTTONS = 3
    }
}
