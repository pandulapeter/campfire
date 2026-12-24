/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Renames against the real file system of the machine running the tests, which on macOS and Windows is
 * case-insensitive by default: the one kind of file system where a rename that only changes case can go wrong.
 */
class RenameTest {

    private val root: File = Files.createTempDirectory("campfire-rename").toFile()
    private val fileStorage = JvmFileStorage(root)
    private val songLocalSource = SongLocalSourceImpl(fileStorage, Logger.Standard)
    private val setlistLocalSource = SetlistLocalSourceImpl(fileStorage, Logger.Standard)

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `a song whose name differs from its header only in case is not renamed`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "Foo.cho", "{title: Foo}\n")
        val song = songLocalSource.loadSong("Foo.cho")!!

        val renamed = songLocalSource.copySongToItsName(song)?.song

        assertNull(renamed)
        assertEquals(listOf("Foo.cho"), fileStorage.list(StorageDirectory.SONGS).map { it.name })
        assertFalse(songLocalSource.loadSong("Foo.cho")!!.canUpdateFileName)
    }

    @Test
    fun `a renamed song is the same bytes under its new name and the old file stays for the caller to delete`() = runBlocking {
        val text = "{title: Árvíz}\r\n{artist: Tükörfúrógép}\r\n[Am]Őszi szél\r\n"
        fileStorage.writeText(StorageDirectory.SONGS, "Old name.cho", text)
        val original = File(root, "library/songs/Old name.cho").readBytes()

        val renamed = songLocalSource.copySongToItsName(songLocalSource.loadSong("Old name.cho")!!)?.song

        assertEquals("tukorfurogep-arviz.cho", renamed?.fileName)
        assertEquals(listOf("Old name.cho", "tukorfurogep-arviz.cho"), fileStorage.list(StorageDirectory.SONGS).map { it.name }.sorted())
        assertContentEquals(original, File(root, "library/songs/tukorfurogep-arviz.cho").readBytes())
        assertContentEquals(original, File(root, "library/songs/Old name.cho").readBytes())
        assertFalse(renamed!!.canUpdateFileName)
    }

    @Test
    fun `a renamed song keeps the extension of its family it was stored with`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "Old name.crd", "{title: Bar}\n")
        fileStorage.writeText(StorageDirectory.SONGS, "Other.chordpro", "{title: Baz}\n")

        val crd = songLocalSource.copySongToItsName(songLocalSource.loadSong("Old name.crd")!!)?.song
        val chordPro = songLocalSource.copySongToItsName(songLocalSource.loadSong("Other.chordpro")!!)?.song

        assertEquals("bar.crd", crd?.fileName)
        assertEquals("baz.chordpro", chordPro?.fileName)
        assertEquals(listOf("Old name.crd", "Other.chordpro", "bar.crd", "baz.chordpro"), fileStorage.list(StorageDirectory.SONGS).map { it.name }.sorted())
    }

    @Test
    fun `a song whose file is gone is not renamed and nothing is written`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "Old name.cho", "{title: Bar}\n")
        val song = songLocalSource.loadSong("Old name.cho")!!
        fileStorage.delete(StorageDirectory.SONGS, "Old name.cho")

        assertNull(songLocalSource.copySongToItsName(song))
        assertEquals(emptyList(), fileStorage.list(StorageDirectory.SONGS))
    }

    @Test
    fun `a song renamed to a name another song has is numbered`() = runBlocking {
        fileStorage.writeText(StorageDirectory.SONGS, "bar.cho", "{title: Bar}\n")
        fileStorage.writeText(StorageDirectory.SONGS, "Old name.cho", "{title: Bar}\n{subtitle: Live}\n")
        fileStorage.writeText(StorageDirectory.SONGS, "bar_live.cho", "{title: Something else}\n")
        val song = songLocalSource.loadSong("Old name.cho")!!

        val renamed = songLocalSource.copySongToItsName(song)?.song

        assertEquals("bar_live_2.cho", renamed?.fileName)
        assertEquals(listOf("Old name.cho", "bar.cho", "bar_live.cho", "bar_live_2.cho"), fileStorage.list(StorageDirectory.SONGS).map { it.name }.sorted())
    }

    @Test
    fun `a rename that cannot read the moved file back still says where it went`() = runBlocking {
        val failingInfo = object : FileStorage by fileStorage {
            override suspend fun info(directory: StorageDirectory, name: String) =
                if (name == "bar.cho") throw LibraryStorageException("Held open.") else fileStorage.info(directory, name)
        }

        assertRenamedDespite(failingInfo)
    }

    @Test
    fun `a rename whose moved file is not found yet still says where it went`() = runBlocking {
        val lateInfo = object : FileStorage by fileStorage {
            override suspend fun info(directory: StorageDirectory, name: String) =
                if (name == "bar.cho") null else fileStorage.info(directory, name)
        }

        assertRenamedDespite(lateInfo)
    }

    private suspend fun assertRenamedDespite(storage: FileStorage) {
        fileStorage.writeText(StorageDirectory.SONGS, "Old name.cho", "{title: Bar}\n")
        val song = songLocalSource.loadSong("Old name.cho")!!

        val renamed = SongLocalSourceImpl(storage, Logger.Standard).copySongToItsName(song)?.song

        assertEquals("bar.cho", renamed?.fileName)
        assertEquals("Bar", renamed?.title)
        assertEquals(false, renamed?.canUpdateFileName)
        assertEquals(listOf("Old name.cho", "bar.cho"), fileStorage.list(StorageDirectory.SONGS).map { it.name }.sorted())
    }

    @Test
    fun `a setlist retitled only in case keeps its file`() = runBlocking {
        val setlist = Setlist(
            fileName = "Summer.setlist.json",
            title = "Summer",
            description = "",
            date = LocalDate(2026, 1, 1),
            isArchived = false,
            entries = emptyList(),
            size = 0L,
        )
        setlistLocalSource.saveSetlist(setlist)

        val renamed = setlistLocalSource.renameSetlist(setlist, "Summer")

        assertEquals("Summer.setlist.json", renamed.fileName)
        assertEquals(listOf("Summer.setlist.json"), fileStorage.list(StorageDirectory.SETLISTS).map { it.name })
        assertEquals("Summer", setlistLocalSource.loadSetlists().single().setlist.title)
    }
}
