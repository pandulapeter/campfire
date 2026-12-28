/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.storage.file

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.CreatedLibraryFiles
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.source.CreatedLibraryFilesImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.LibraryFileLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.SetlistLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.SongLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.StyleLocalSourceImpl
import com.pandulapeter.campfire.data.source.local.implementation.source.SyncIndexLocalSourceImpl
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the user's writes leave marked for sync, through the sources the repositories write by. */
class MarkingFileStorageTest {

    private val writes = mutableListOf<String>()
    private var refusedName: String? = null
    private val memory = InMemoryFileStorage()
    private val disk = object : FileStorage by memory {
        override suspend fun writeText(directory: StorageDirectory, name: String, text: String) {
            if (name == refusedName) throw LibraryStorageException("Full")
            memory.writeText(directory, name, text)
            writes += name
        }
    }
    private var marks = newMarks()
    private var storage = MarkingFileStorage(disk, marks)

    private fun newMarks() = CreatedLibraryFilesImpl(object : PlatformStorage { override val files = disk }, Logger.Standard)

    private suspend fun connect() = SyncIndexLocalSourceImpl(storage).saveSyncIndex("{}")

    private fun relaunch() {
        marks = newMarks()
        storage = MarkingFileStorage(disk, marks)
    }

    private fun song(name: String) = CreatedLibraryFiles.pathOf(LibraryCollections.SONGS, name)

    @Test
    fun `every kind of document written where there was none is marked and a save is not`() = runTest {
        connect()
        val songs = SongLocalSourceImpl(storage, Logger.Standard)
        val created = songs.createSong(title = "Song", artist = "", text = "Words")
        val setlist = SetlistLocalSourceImpl(storage, Logger.Standard)
            .createSetlist(title = "Gig", description = "", date = LocalDate(2026, 12, 28), isCountdownShown = false)
        val style = StyleLocalSourceImpl(storage, Logger.Standard).createStyle("{x_campfire_start_of_style: label=\"Folk\"}")
        val expected = setOf(
            song(created.fileName),
            CreatedLibraryFiles.pathOf(LibraryCollections.SETLISTS, setlist.fileName),
            CreatedLibraryFiles.pathOf(LibraryCollections.STYLES, style.fileName),
        )
        assertEquals(expected, marks.marks().keys)

        marks.forget(marks.marks())
        storage.writeText(StorageDirectory.SONGS, created.fileName, "Other words")
        assertEquals(emptyMap(), marks.marks())
    }

    @Test
    fun `nothing is marked without a connection nor by sync nor for a picture`() = runTest {
        storage.writeText(StorageDirectory.SONGS, "early.cho", "Words")
        connect()
        LibraryFileLocalSourceImpl(disk).writeLibraryFile(LibraryCollections.SONGS, "synced.cho", "Words".encodeToByteArray())
        storage.writeBytes(StorageDirectory.FILES, "0123456789abcdef.png", byteArrayOf(1))

        assertEquals(emptyMap(), marks.marks())
    }

    @Test
    fun `a mark is on the disk before its file and outlives the process`() = runTest {
        connect()
        writes.clear()
        storage.writeText(StorageDirectory.SONGS, "a.cho", "Words")
        assertEquals("a.cho", writes.last())
        assertEquals(2, writes.size)

        relaunch()
        assertEquals(setOf(song("a.cho")), marks.marks().keys)
    }

    @Test
    fun `a file whose mark cannot be written is not written either`() = runTest {
        connect()
        refusedName = "sync-created-files.json"
        assertFailsWith<LibraryStorageException> { storage.writeText(StorageDirectory.SONGS, "a.cho", "Words") }

        assertTrue(memory.list(StorageDirectory.SONGS).isEmpty())
        assertEquals(emptyMap(), marks.marks())
    }

    @Test
    fun `a file put back again since a mark was read keeps the later mark`() = runTest {
        connect()
        storage.writeText(StorageDirectory.SONGS, "a.cho", "Words")
        val settled = marks.marks()
        storage.delete(StorageDirectory.SONGS, "a.cho")
        storage.writeText(StorageDirectory.SONGS, "A.cho", "Words")

        assertNotEquals(settled, marks.marks())
        marks.forget(settled)
        assertEquals(setOf(song("a.cho")), marks.marks().keys)
        marks.forget(marks.marks())
        assertNull(marks.markAt(song("a.cho")))
        relaunch()
        assertEquals(emptyMap(), marks.marks())
    }

    @Test
    fun `an announced import marks its songs in one write and each again as it is written`() = runTest {
        connect()
        writes.clear()
        val names = (1..50).map { "song_$it.cho" }
        storage.noteCreated(StorageDirectory.SONGS, names)
        val announced = marks.marks()
        assertEquals(names.mapTo(mutableSetOf(), ::song), announced.keys)

        names.take(20).forEach { storage.writeText(StorageDirectory.SONGS, it, "Words") }
        assertEquals(1, writes.count { it !in names })
        // What a run that read the marks before the songs were there finds without its file: only those still are.
        marks.forget(announced)
        assertEquals(names.take(20).mapTo(mutableSetOf(), ::song), marks.marks().keys)

        storage.writeText(StorageDirectory.SONGS, names.last(), "Words")
        assertEquals((names.take(20) + names.last()).mapTo(mutableSetOf(), ::song), marks.marks().keys)
    }

    @Test
    fun `a file that is there already is marked where it is said to have been put back`() = runTest {
        storage.writeText(StorageDirectory.SONGS, "a.cho", "Words")
        connect()
        storage.noteCreated(StorageDirectory.SONGS, listOf("a.cho"))
        assertEquals(setOf(song("a.cho")), marks.marks().keys)

        marks.forget(marks.marks())
        assertEquals(emptyMap(), marks.marks())
    }

    @Test
    fun `marks that do not decode are none and a disconnect removes them all`() = runTest {
        connect()
        memory.writeText(StorageDirectory.PREFERENCES, "sync-created-files.json", "not json")
        assertEquals(emptyMap(), marks.marks())

        storage.writeText(StorageDirectory.SONGS, "a.cho", "Words")
        marks.clear()
        assertEquals(emptyMap(), marks.marks())
        relaunch()
        assertEquals(emptyMap(), marks.marks())
    }
}
