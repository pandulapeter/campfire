/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.presentation.ui.state.songText.FakeSongFiles
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.songs.SongFileRename
import com.pandulapeter.campfire.domain.api.songs.CreateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.DuplicateSongUseCase
import com.pandulapeter.campfire.domain.api.songs.RenameSongFileUseCase
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.launch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongFilesControllerTest {

    private val calls = mutableListOf<String>()
    private var songTextKeysWhenScreensFollowed: Set<String>? = null
    private var songsBeingRenamedWhenRenamed: Map<String, Song>? = null
    private var rename: suspend (Song) -> SongFileRename? = { null }
    private var duplicate: suspend (fileName: String) -> Song = { error("Not used.") }
    private val libraryFileNames = MutableStateFlow(setOf("new.cho"))
    private lateinit var songTextStore: SongTextStore
    private lateinit var messageSink: MessageSink

    private fun TestScope.controller(): SongFilesController {
        messageSink = MessageSink(backgroundScope)
        val files = FakeSongFiles()
        songTextStore = files.songTextStore(backgroundScope, messageSink)
        return SongFilesController(
            messageSink = messageSink,
            songTextStore = songTextStore,
            dialogHost = DialogHost(backgroundScope),
            duplicateSongDialog = { _, _ -> error("Not used.") },
            openEditor = { _, _ -> },
            followPlayingRename = { _, _ -> calls += "metronome" },
            followScreensRename = { _, _ ->
                songTextKeysWhenScreensFollowed = songTextStore.songTexts.value.keys
                calls += "screens"
            },
            awaitInLibrary = { fileName -> libraryFileNames.first { fileName in it } },
            followReportedFileNames = { calls += "reported" },
            getSongContent = files,
            createSongFile = object : CreateSongUseCase {
                override suspend fun invoke(title: String, artist: String) = song("old.cho").also { calls += "created" }
            },
            duplicateSongFile = object : DuplicateSongUseCase {
                override suspend fun invoke(fileName: String, changes: Map<ChordProMetadataFields.Field, String>) = duplicate(fileName)
            },
            renameSongFile = object : RenameSongFileUseCase {
                override suspend fun invoke(song: Song): SongFileRename? {
                    songsBeingRenamedWhenRenamed = songTextStore.songsBeingRenamed.value
                    return rename(song)
                }
            },
        )
    }

    @Test
    fun `a song is held as being renamed from before the file moves until the screens have followed`() = runTest {
        val controller = controller()
        songTextStore.updateSongTexts { mapOf("old.cho" to "{title: Old}") }
        rename = { SongFileRename(fileName = "new.cho", haveReferencesFollowed = true) }
        controller.updateSongFileName(song("old.cho"))
        runCurrent()
        assertEquals(setOf("old.cho"), songsBeingRenamedWhenRenamed?.keys)
        assertEquals(listOf("metronome", "screens", "reported"), calls)
        assertEquals(setOf("new.cho"), songTextKeysWhenScreensFollowed)
        assertTrue(songTextStore.songsBeingRenamed.value.isEmpty())
    }

    @Test
    fun `nothing written or created during a rename lands on the old name`() = runTest {
        val controller = controller()
        val gate = CompletableDeferred<Unit>()
        rename = {
            gate.await()
            SongFileRename(fileName = "new.cho", haveReferencesFollowed = true)
        }
        controller.updateSongFileName(song("old.cho"))
        controller.createSong(emptyMap())
        val file = songTextStore.following("old.cho")
        backgroundScope.launch { songTextStore.inTurn(file) { calls += "written to $it" } }
        runCurrent()
        assertEquals(emptyList(), calls)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("metronome", "screens", "reported", "created", "written to new.cho"), calls)
    }

    @Test
    fun `a form waiting for a rename is answered for what became of its own write and holds up no other`() = runTest {
        val controller = controller()
        val gate = CompletableDeferred<Unit>()
        rename = {
            gate.await()
            SongFileRename(fileName = "new.cho", haveReferencesFollowed = true)
        }
        duplicate = { fileName ->
            calls += "duplicated $fileName"
            if ("duplicated $fileName" in calls.dropLast(1)) error("The disk is full.")
            song("copy.cho")
        }
        controller.updateSongFileName(song("old.cho"))
        val first = controller.duplicateSong(song = song("old.cho"), values = emptyMap(), offeredValues = emptyMap())
        val second = controller.duplicateSong(song = song("old.cho"), values = emptyMap(), offeredValues = emptyMap())
        val created = controller.createSong(emptyMap())
        runCurrent()
        assertFalse(first.isCompleted || second.isCompleted || created.isCompleted)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("duplicated new.cho", "duplicated new.cho", "created"), calls.takeLast(3))
        assertEquals(listOf(true, false, true), listOf(first, second, created).map { it.await() })
    }

    @Test
    fun `a rename asked for as the song is being deleted leaves whatever has its name next alone`() = runTest {
        val controller = controller()
        var renames = 0
        rename = {
            renames++
            null
        }
        songTextStore.songWriteMutex.lock()
        controller.updateSongFileName(song("old.cho"))
        runCurrent()
        songTextStore.followFileName(from = "old.cho", to = null)
        songTextStore.songWriteMutex.unlock()
        runCurrent()
        assertEquals(0, renames)
        assertEquals(emptyMap(), songTextStore.songsBeingRenamed.value)
    }

    @Test
    fun `a renamed song is held under its new name until the library holds it`() = runTest {
        val controller = controller()
        libraryFileNames.value = setOf("old.cho")
        rename = { SongFileRename(fileName = "new.cho", haveReferencesFollowed = true) }
        controller.updateSongFileName(song("old.cho"))
        runCurrent()
        assertTrue("screens" in calls)
        assertEquals("new.cho", songTextStore.songsBeingRenamed.value["new.cho"]?.fileName)
        libraryFileNames.value = setOf("new.cho")
        runCurrent()
        assertTrue(songTextStore.songsBeingRenamed.value.isEmpty())
    }

    @Test
    fun `a renamed song the library never holds is let go of`() = runTest {
        val controller = controller()
        libraryFileNames.value = emptySet()
        rename = { SongFileRename(fileName = "new.cho", haveReferencesFollowed = true) }
        controller.updateSongFileName(song("old.cho")).join()
        assertTrue(songTextStore.songsBeingRenamed.value.isEmpty())
    }

    @Test
    fun `a rename that moves nothing or fails lets go of the song and follows nothing`() = runTest {
        val controller = controller()
        controller.updateSongFileName(song("old.cho"))
        runCurrent()
        assertTrue(songTextStore.songsBeingRenamed.value.isEmpty())
        rename = { error("The file could not be moved.") }
        controller.updateSongFileName(song("old.cho"))
        runCurrent()
        assertTrue(songTextStore.songsBeingRenamed.value.isEmpty())
        assertEquals(emptyList(), calls)
        assertEquals(Message.OperationFailed, messageSink.messageQueue.value.last().value)
    }

    @Test
    fun `a rename whose references did not all follow says so after the screens followed`() = runTest {
        val controller = controller()
        rename = { SongFileRename(fileName = "new.cho", haveReferencesFollowed = false) }
        controller.updateSongFileName(song("old.cho"))
        runCurrent()
        assertEquals(Message.SongFileRenamedPartly, messageSink.messageQueue.value.last().value)
    }

    private fun song(fileName: String) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = true, lastModified = 0, size = 0,
    )
}
