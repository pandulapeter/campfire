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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.CreateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.DuplicateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveSongContentUseCase
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cover_art_address_mode
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.error_storage_full
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every form that writes a file, on a device with no room for it: it stays as it was typed, and can be confirmed again. */
@OptIn(ExperimentalTestApi::class)
internal class FullDiskFormsTest {

    private var refusedWrites = 0

    private fun refuse(): Nothing {
        refusedWrites++
        throw OutOfSpaceException()
    }

    private val fullDisk = module {
        factory<CreateSongUseCase> {
            object : CreateSongUseCase {
                override suspend fun invoke(title: String, artist: String) = refuse()
            }
        }
        factory<DuplicateSongUseCase> {
            object : DuplicateSongUseCase {
                override suspend fun invoke(fileName: String, changes: Map<Field, String>) = refuse()
            }
        }
        factory<SaveSongContentUseCase> {
            object : SaveSongContentUseCase {
                override suspend fun invoke(content: SongContent, expectedText: String) = refuse()
            }
        }
        factory<CreateSetlistUseCase> {
            object : CreateSetlistUseCase {
                override suspend fun invoke(title: String, description: String, date: LocalDate, isCountdownShown: Boolean, entries: List<Setlist.Entry>, closingBreaks: List<Setlist.Break>) = refuse()
            }
        }
        factory<EditSetlistUseCase> {
            object : EditSetlistUseCase {
                override suspend fun invoke(fileName: String, title: String, description: String, date: LocalDate, isCountdownShown: Boolean) = refuse()
            }
        }
    }

    @Test
    fun `a form whose write finds no room keeps what was typed`() = runAppTest(
        libraryFiles = mapOf("setlists/gig.setlist.json" to """{"title": "Gig", "date": "2020-01-01", "songs": []}""".encodeToByteArray()),
        extraFakes = listOf(fullDisk),
        isCoverArtEnabled = true,
    ) {
        val song = viewModel.libraryState.allSongs.value.first { it.fileName == HOUSE_OF_THE_RISING_SUN }
        val setlist = viewModel.libraryState.setlists.value.single { it.title == "Gig" }
        val file = SongEditTarget.File(song.fileName)
        runBlocking { viewModel.songTextStore.loadSongContent(song.fileName).join() }

        assertFormKept(Res.string.create) { viewModel.dialogHost.showDialog(DialogType.NewSong) }
        assertFormKept(Res.string.duplicate) { viewModel.songFilesController.showDuplicateSongDialog(song) }
        assertFormKept(Res.string.save) { viewModel.songMetadataEditing.showSongMetadataDialog(song, file) }
        assertFormKept(Res.string.save, typed = "https://example.com/typed") { viewModel.songMetadataEditing.showSongLinksDialog(song, file) }
        assertFormKept(Res.string.save, typed = "F#m") { viewModel.songMetadataEditing.showSongPlayingDialog(song, setlistFileName = null, target = file) }
        assertFormKept(
            confirmLabel = Res.string.save,
            typed = "https://covers.example.com/typed.jpg",
            beforeTyping = { tap(hasText(string(Res.string.cover_art_address_mode)) and hasClickAction() and hasAnyAncestor(isDialog())) },
        ) { viewModel.songMetadataEditing.showSongCoverArtDialog(song, file) }
        assertFormKept(Res.string.create) { viewModel.dialogHost.showDialog(DialogType.NewSetlist) }
        assertFormKept(Res.string.save) { viewModel.dialogHost.showDialog(DialogType.EditSetlist(setlist)) }
        assertFormKept(Res.string.duplicate) { viewModel.dialogHost.showDialog(DialogType.DuplicateSetlist(setlist)) }
    }

    @Test
    fun `a setlist named in the Choose setlists sheet keeps its name where there is no room for it`() = runAppTest(extraFakes = listOf(fullDisk)) {
        val song = viewModel.libraryState.allSongs.value.first { it.fileName == HOUSE_OF_THE_RISING_SUN }
        assertFormKept(Res.string.create) { viewModel.dialogHost.showDialog(DialogType.SetlistPicker(song, setlistFileName = null)) }
    }

    /** Opens a form, types into its first field, and confirms it twice, each time to be told that there is no room. */
    private fun AppTestScope.assertFormKept(
        confirmLabel: StringResource,
        typed: String = "Typed on a full disk",
        beforeTyping: () -> Unit = {},
        open: () -> Unit,
    ) {
        runOnIdle(open)
        val field = hasSetTextAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        beforeTyping()
        waitForIdle()
        onAllNodes(field).onFirst().performTextReplacement(typed)
        val writesBefore = refusedWrites
        repeat(2) { confirmation ->
            tap(hasText(string(confirmLabel)) and hasClickAction() and hasAnyAncestor(isDialog()))
            waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { refusedWrites == writesBefore + confirmation + 1 }
            waitForIdle()
            onNode(hasText(string(Res.string.error_storage_full))).assertExists()
            onNode(field and hasText(typed)).assertExists()
        }
        assertEquals(writesBefore + 2, refusedWrites)
        runOnIdle { viewModel.dialogHost.setVisibleDialog(null) }
        waitForIdle()
    }
}
