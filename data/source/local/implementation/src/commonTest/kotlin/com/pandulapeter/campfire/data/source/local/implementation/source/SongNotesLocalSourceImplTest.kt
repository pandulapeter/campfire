/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NewerSongNotesException
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SongNotesLocalSourceImplTest {

    private val storage = InMemoryFileStorage()
    private val source = SongNotesLocalSourceImpl(storage, Logger.Standard)

    private fun notesOf(song: String, text: String = "Words", note: String = "Wait") = SongNotes.emptyFor(song).changed(
        song = NotedSong(song, title = song, artist = ""),
        text = text,
        added = listOf(NewSongNote(line = 0, content = SongNote.Content.Text(note))),
        removedIds = emptySet(),
    )

    @Test
    fun `a document that cannot be read costs itself alone and is told of`() = runTest {
        val notes = notesOf("a.cho")
        source.save(notes)
        val damaged = SongNotes.fileNameFor("b.cho")
        val newer = SongNotes.fileNameFor("c.cho")
        storage.writeText(StorageDirectory.NOTES, damaged, "{\"items\": ")
        storage.writeText(StorageDirectory.NOTES, newer, "{\"version\": 2}")
        storage.writeText(StorageDirectory.NOTES, "by hand.notes.json", "{}")

        val loaded = source.loadAll()

        assertEquals(listOf(notes), loaded.readable)
        assertEquals(setOf(damaged, newer), loaded.unreadable)
        assertEquals(notes, source.load(notes.fileName))
        assertNull(source.load(SongNotes.fileNameFor("d.cho")))
        assertFailsWith<IllegalArgumentException> { source.load(damaged) }
        assertFailsWith<NewerSongNotesException> { source.load(newer) }
    }

    @Test
    fun `a copy sync numbered is listed and read and written like its document`() = runTest {
        val notes = notesOf("a.cho")
        val copy = notesOf("a.cho", note = "There").copy(fileName = conflictCopyName(notes.fileName, 2))
        source.save(notes)
        source.save(copy)

        assertEquals(setOf(notes, copy), source.loadAll().readable.toSet())
        assertEquals(copy, source.load(copy.fileName))
    }

    @Test
    fun `notes grown past what can be read again are not written`() = runTest {
        val notes = notesOf("a.cho")
        source.save(notes)

        assertFailsWith<LibraryStorageException> { source.save(notesOf("a.cho", text = "a".repeat(17 * 1024 * 1024))) }

        assertEquals(notes, source.load(notes.fileName))
    }
}
