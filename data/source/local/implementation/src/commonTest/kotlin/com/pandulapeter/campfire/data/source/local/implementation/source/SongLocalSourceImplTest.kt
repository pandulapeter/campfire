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
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.ScanEntry
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** A scan of a library read before opens only the files that are not as it read them. */
class SongLocalSourceImplTest {

    private val storage = DatedStorage()
    private val localSource = SongLocalSourceImpl(storage, Logger.Standard)

    @Test
    fun `a library nothing changed in is the list read before and opens no file`() = runTest {
        storage.write("a.cho", "{title: A}", date = 1)
        storage.write("b.cho", "{title: B}", date = 1)
        val known = localSource.loadSongs {}
        storage.readNames.clear()

        assertSame(known, localSource.loadSongs(known = known) {})
        assertEquals(emptyList(), storage.readNames)
    }

    @Test
    fun `changed and new files are read and deleted ones are dropped`() = runTest {
        listOf("a.cho", "b.cho", "c.cho", "d.cho").forEach { storage.write(it, "{title: Old}", date = 1) }
        val known = localSource.loadSongs {}
        storage.readNames.clear()
        storage.write("b.cho", "{title: New}", date = 2)
        storage.write("c.cho", "{title: Longer}", date = 1)
        storage.write("e.cho", "{title: Added}", date = 1)
        storage.delete(StorageDirectory.SONGS, "d.cho")

        val songs = localSource.loadSongs(known = known) {}

        assertEquals(mapOf("a.cho" to "Old", "b.cho" to "New", "c.cho" to "Longer", "e.cho" to "Added"), songs.associate { it.fileName to it.title })
        assertEquals(setOf("b.cho", "c.cho", "e.cho"), storage.readNames.toSet())
    }

    @Test
    fun `a file the storage has no date for is always read`() = runTest {
        storage.write("a.cho", "{title: A}", date = 0)
        val known = localSource.loadSongs {}
        storage.write("a.cho", "{title: B}", date = 0)

        assertEquals(listOf("B"), localSource.loadSongs(known = known) {}.map { it.title })
    }

    @Test
    fun `a library emptied since is an empty list`() = runTest {
        storage.write("a.cho", "{title: A}", date = 1)
        val known = localSource.loadSongs {}
        storage.delete(StorageDirectory.SONGS, "a.cho")

        assertEquals(emptyList(), localSource.loadSongs(known = known) {})
    }

    @Test
    fun `another version of a song is copied byte for byte under the first free number`() = runTest {
        val bytes = byteArrayOf(0x7B, 0xFF.toByte(), 0x0D, 0x0A)
        storage.writeBytes(StorageDirectory.SONGS, "a.cho", bytes)
        storage.write("A (2).cho", "{title: Taken}", date = 1)

        assertEquals("a (3).cho", localSource.copySongAsOtherVersion("a.cho"))
        assertContentEquals(bytes, storage.readBytes(StorageDirectory.SONGS, "a (3).cho"))
        assertNull(localSource.copySongAsOtherVersion("gone.cho"))
    }

    /** A storage whose files have the dates they are written with, telling which of them were read. */
    private class DatedStorage(private val files: InMemoryFileStorage = InMemoryFileStorage()) : FileStorage by files {
        private val dates = mutableMapOf<String, Long>()
        private val readNamesLock = Mutex()
        val readNames = mutableListOf<String>()

        suspend fun write(name: String, text: String, date: Long) {
            files.writeText(StorageDirectory.SONGS, name, text)
            dates[name] = date
        }

        override suspend fun list(directory: StorageDirectory) = files.list(directory).map(::dated)

        override suspend fun info(directory: StorageDirectory, name: String) = files.info(directory, name)?.let(::dated)

        // The source reads its files in parallel on Dispatchers.Default, so two reads can land here at once.
        override suspend fun readText(directory: StorageDirectory, name: String) =
            files.readText(directory, name).also { readNamesLock.withLock { readNames += name } }

        override suspend fun listForScan(directory: StorageDirectory) = super.listForScan(directory)

        override suspend fun readScan(directory: StorageDirectory, entries: List<ScanEntry>, maxSize: Long) =
            super.readScan(directory, entries, maxSize)

        private fun dated(info: StoredFileInfo) = info.copy(lastModified = dates[info.name] ?: 0)
    }
}
