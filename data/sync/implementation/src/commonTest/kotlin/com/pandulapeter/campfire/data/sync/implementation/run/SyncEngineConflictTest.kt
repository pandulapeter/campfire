/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.HERE
import com.pandulapeter.campfire.data.sync.implementation.ORIGINAL
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.THERE
import com.pandulapeter.campfire.data.sync.implementation.indexOf
import com.pandulapeter.campfire.data.sync.implementation.saveUnderTheLock
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncedIndexOf
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * A file changed on both sides, or changed here while a run is moving it: the version that loses is always kept next
 * to the other, never written over or deleted, and never left only in memory.
 */
class SyncEngineConflictTest {

    @Test
    fun `a song edited while it waits to come down is kept next to the incoming version`() = runTest {
        val original = "Original".encodeToByteArray()
        val edited = "Edited here".encodeToByteArray()
        val incoming = "Edited there".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to original, song(2) to original))
        val provider = FakeSyncProvider(files = mapOf(song(1) to incoming, song(2) to incoming))
        // Both songs were in step at the last run and have since moved on remotely, so both are planned as downloads;
        // the first one's transfer is where the user saves an edit to the second.
        provider.onDownload = { key -> if (key == song(1)) local.files[song(2)] = edited }

        synchronize(local, provider, indexOf(song(1) to original, song(2) to original))

        assertContentEquals(edited, local.files[song(2)])
        assertContentEquals(incoming, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_2 (2).cho")])
        assertContentEquals(edited, provider.files.getValue(song(2)).first)
    }

    @Test
    fun `a song rewritten elsewhere with the same bytes and edited here goes up without a conflict copy`() = runTest {
        val original = "Original".encodeToByteArray()
        val edited = "Edited here".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to edited))
        // The folder's revision moved on since the index's, holding the very bytes the last run saw.
        val provider = FakeSyncProvider(files = mapOf(song(1) to original))
        var uploads = 0
        provider.onUpload = { uploads++ }

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, indexOf(song(1) to original)))

        assertEquals(1, uploads)
        assertEquals(setOf(song(1)), local.files.keys)
        assertEquals(setOf(song(1)), provider.files.keys)
        assertContentEquals(edited, provider.files.getValue(song(1)).first)
        assertTrue(result.summary.conflicts.isEmpty())
    }

    @Test
    fun `a conflict copy never takes the name of a file both sides deleted in the same pass`() = runTest {
        val forgotten = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to "A's edit".encodeToByteArray()))
        val provider = FakeSyncProvider(files = mapOf(song(1) to "B's edit".encodeToByteArray()))
        val original = "Original".encodeToByteArray()

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, indexOf(song(1) to original, forgotten to original)))

        val copy = SyncKey(kind = LibraryCollections.SONGS, name = result.summary.conflicts.single())
        assertContentEquals("B's edit".encodeToByteArray(), local.files[copy])
        assertContentEquals("B's edit".encodeToByteArray(), provider.files.getValue(copy).first)
        assertTrue(copy.path in result.index.entries)
    }

    @Test
    fun `a conflict copy is not written over by a download waiting under its name`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to "A's second edit".encodeToByteArray()))
        val provider = FakeSyncProvider(
            files = mapOf(song(1) to "B's edit".encodeToByteArray(), copy to "A's first edit".encodeToByteArray()),
        )

        val result = synchronize(local, provider, indexOf(song(1) to "Original".encodeToByteArray()))

        val expected = setOf("A's second edit", "B's edit", "A's first edit")
        assertEquals("A's second edit", local.files.getValue(song(1)).decodeToString())
        assertEquals(expected, local.files.values.map { it.decodeToString() }.toSet())
        assertEquals(expected, provider.files.values.map { it.first.decodeToString() }.toSet())
        // The copy takes the first name free on both sides, so the file waiting under "(2)" comes down as it is.
        val nextCopy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (3).cho")
        assertEquals("A's first edit", local.files.getValue(copy).decodeToString())
        assertEquals("A's first edit", provider.files.getValue(copy).first.decodeToString())
        assertEquals("B's edit", local.files.getValue(nextCopy).decodeToString())
        assertEquals("B's edit", provider.files.getValue(nextCopy).first.decodeToString())
        assertEquals(listOf(nextCopy.name), assertIs<SyncEngine.Result.Completed>(result).summary.conflicts)
    }

    @Test
    fun `a conflict copy whose name is taken in the cloud during the run is kept and settled by the next run`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to "A's edit".encodeToByteArray()))
        val provider = FakeSyncProvider(files = mapOf(song(1) to "B's edit".encodeToByteArray()))
        provider.onUpload = { key -> if (key == copy) provider.files[copy] = "C's song".encodeToByteArray() to "r-c" }
        var index = indexOf(song(1) to "Original".encodeToByteArray())

        synchronize(local, provider, index, onIndexChanged = { snapshot -> index = snapshot() })
        provider.onUpload = {}
        synchronize(local, provider, index)

        val expected = setOf("A's edit", "B's edit", "C's song")
        assertEquals("A's edit", local.files.getValue(song(1)).decodeToString())
        assertEquals(expected, local.files.values.map { it.decodeToString() }.toSet())
        assertEquals(expected, provider.files.values.map { it.first.decodeToString() }.toSet())
    }

    @Test
    fun `a song created under a name that is waiting to come down is kept`() = runTest {
        val mine = "Mine".encodeToByteArray()
        val theirs = "Theirs".encodeToByteArray()
        val local = FakeLibraryFileLocalSource()
        val provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray(), song(2) to theirs))
        provider.onDownload = { key -> if (key == song(1)) local.files[song(2)] = mine }

        synchronize(local, provider, SyncIndexDocument())

        assertContentEquals(mine, local.files[song(2)])
        assertContentEquals(theirs, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_2 (2).cho")])
    }

    @Test
    fun `a song saved while its own download is in flight is kept next to the incoming version`() = runTest {
        val original = "Original".encodeToByteArray()
        val edited = "Edited here".encodeToByteArray()
        val incoming = "Edited there".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to original))
        val provider = FakeSyncProvider(files = mapOf(song(1) to incoming))
        provider.onDownload = { key -> if (key == song(1)) local.files[song(1)] = edited }

        synchronize(local, provider, indexOf(song(1) to original))

        assertContentEquals(edited, local.files[song(1)])
        assertContentEquals(incoming, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")])
        assertContentEquals(edited, provider.files.getValue(song(1)).first)
    }

    @Test
    fun `a song saved as the incoming version while its download is in flight is not copied`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to ORIGINAL))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        provider.onDownload = { key -> if (key == song(1)) local.files[song(1)] = THERE }

        val completed = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, indexOf(song(1) to ORIGINAL)))

        assertEquals(emptyList(), completed.summary.conflicts)
        assertEquals(setOf(song(1)), local.files.keys)
        assertEquals(setOf(song(1)), provider.files.keys)
    }

    @Test
    fun `a song created under the name while its download is in flight is kept`() = runTest {
        val mine = "Mine".encodeToByteArray()
        val theirs = "Theirs".encodeToByteArray()
        val local = FakeLibraryFileLocalSource()
        val provider = FakeSyncProvider(files = mapOf(song(2) to theirs))
        provider.onDownload = { key -> if (key == song(2)) local.files[song(2)] = mine }

        synchronize(local, provider, SyncIndexDocument())

        assertContentEquals(mine, local.files[song(2)])
        assertContentEquals(theirs, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_2 (2).cho")])
    }

    @Test
    fun `a song saved between the last check of its download and the write is not written over`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to ORIGINAL))
        val lock = LibraryFileLock()
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        // The save starts once the engine has decided the file is still the one it saw, and gets as far as it can
        // before the engine writes the download.
        var save: Job? = null
        local.onWrite = { key ->
            if (key == song(1) && save == null) {
                save = launch { saveUnderTheLock(lock, local, song(1), HERE) }
                yield()
            }
        }

        synchronize(local, provider, indexOf(song(1) to ORIGINAL), lock = lock)
        save?.join()

        assertContentEquals(HERE, local.files[song(1)])
    }

    @Test
    fun `a song saved between the last check of its deletion and the deletion is not deleted`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to ORIGINAL, song(2) to ORIGINAL))
        val lock = LibraryFileLock()
        val provider = FakeSyncProvider(files = mapOf(song(2) to ORIGINAL))
        var save: Job? = null
        local.onDelete = { key ->
            if (key == song(1) && save == null) {
                save = launch { saveUnderTheLock(lock, local, song(1), HERE) }
                yield()
            }
        }

        synchronize(local, provider, syncedIndexOf(mapOf(song(1) to ORIGINAL, song(2) to ORIGINAL)), lock = lock)
        save?.join()

        assertContentEquals(HERE, local.files[song(1)])
    }

    @Test
    fun `a song edited while it waits to be deleted goes back up instead`() = runTest {
        val original = "Original".encodeToByteArray()
        val edited = "Edited here".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to original, song(2) to original))
        val provider = FakeSyncProvider(files = mapOf(song(1) to "Edited there".encodeToByteArray()))
        // The second song is gone remotely and unchanged here, which plans a local deletion; it is edited while the
        // first one comes down, before the deletions get their turn.
        provider.onDownload = { local.files[song(2)] = edited }

        val result = synchronize(local, provider, indexOf(song(1) to original, song(2) to original))

        assertContentEquals(edited, local.files[song(2)])
        assertContentEquals(edited, provider.files.getValue(song(2)).first)
        assertEquals(0, assertIs<SyncEngine.Result.Completed>(result).summary.deletedLocally)
    }

    @Test
    fun `a conflict that is contested while it is resolved leaves one copy rather than two`() = runTest {
        val original = "Original".encodeToByteArray()
        val here = "Edited here".encodeToByteArray()
        val there = "Edited there".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to here))
        val provider = FakeSyncProvider(files = mapOf(song(1) to there))
        // Another device writes the file once while this one is downloading it, so the first upload is refused.
        var isContested = true
        provider.onDownload = { key ->
            if (isContested) {
                isContested = false
                provider.files[key] = there to "r9"
            }
        }

        synchronize(local, provider, indexOf(song(1) to original))

        assertEquals(setOf("song_1.cho", "song_1 (2).cho"), local.files.keys.map { it.name }.toSet())
        assertContentEquals(here, local.files[song(1)])
    }

    @Test
    fun `a conflict whose copy cannot be written leaves the remote version alone`() = runTest {
        val local = FakeLibraryFileLocalSource(
            files = mapOf(song(1) to HERE),
            onWrite = { key -> if (key != song(1)) throw LibraryStorageException("Full") },
        )
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))

        val result = synchronize(local, provider, indexOf(song(1) to ORIGINAL))

        assertContentEquals(THERE, provider.files.getValue(song(1)).first)
        assertEquals(setOf(song(1)), local.files.keys)
        assertTrue(assertIs<SyncEngine.Result.Completed>(result).summary.conflicts.isEmpty())
    }

    @Test
    fun `an upload that landed before it was reported as contested keeps the copy`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        // The write lands and its answer is lost, so the retry carries a revision that is no longer current.
        var isFirstUpload = true
        provider.onUpload = { key ->
            if (key == song(1) && isFirstUpload) {
                isFirstUpload = false
                provider.files[key] = HERE to "r7"
            }
        }

        val result = synchronize(local, provider, indexOf(song(1) to ORIGINAL))

        assertContentEquals(HERE, local.files[song(1)])
        assertContentEquals(HERE, provider.files.getValue(song(1)).first)
        assertContentEquals(THERE, local.files[copy])
        assertContentEquals(THERE, provider.files.getValue(copy).first)
        assertEquals(listOf(copy.name), assertIs<SyncEngine.Result.Completed>(result).summary.conflicts)
    }

    @Test
    fun `an upload the service refuses takes the copy back`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        provider.onUpload = { key -> if (key == song(1)) throw IllegalStateException("Refused") }

        val result = synchronize(local, provider, indexOf(song(1) to ORIGINAL))

        assertIs<SyncEngine.Result.Completed>(result)
        assertEquals(setOf(song(1)), local.files.keys)
        assertContentEquals(THERE, provider.files.getValue(song(1)).first)
    }

    @Test
    fun `an upload cut off by the network keeps the copy`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        provider.onUpload = { throw SyncNetworkException("Offline") }

        assertFailsWith<SyncNetworkException> {
            synchronize(local, provider, indexOf(song(1) to ORIGINAL))
        }

        assertContentEquals(THERE, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")])
    }

    @Test
    fun `retries cut off by the network leave one copy`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        provider.onUpload = { key -> if (key == song(1)) throw SyncNetworkException("Offline") }
        // What the runner keeps of an attempt that fails: the index as the engine last reported it.
        var index = indexOf(song(1) to ORIGINAL)
        val keepIndex: suspend (() -> SyncIndexDocument) -> Unit = { snapshot -> index = snapshot() }

        repeat(3) {
            assertFailsWith<SyncNetworkException> { synchronize(local, provider, index, onIndexChanged = keepIndex) }
        }
        provider.onUpload = {}
        assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, index, onIndexChanged = keepIndex))

        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        assertEquals(setOf(song(1), copy), local.files.keys)
        assertEquals(setOf(song(1), copy), provider.files.keys)
        assertContentEquals(THERE, local.files[copy])
        assertContentEquals(THERE, provider.files.getValue(copy).first)
        assertContentEquals(HERE, local.files[song(1)])
        assertContentEquals(HERE, provider.files.getValue(song(1)).first)
    }

    @Test
    fun `a contested upload whose check is cut off by the network leaves one copy`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        // Another device writes the file again under the upload, and the download that checks what is there now fails.
        provider.onUpload = { key -> if (key == song(1)) provider.files[key] = THERE to "r9" }
        var downloads = 0
        provider.onDownload = { key -> if (key == song(1) && ++downloads == 2) throw SyncNetworkException("Offline") }

        assertFailsWith<SyncNetworkException> { synchronize(local, provider, indexOf(song(1) to ORIGINAL)) }
        provider.onUpload = {}
        provider.onDownload = {}
        synchronize(local, provider, indexOf(song(1) to ORIGINAL))

        assertEquals(setOf("song_1.cho", "song_1 (2).cho"), local.files.keys.map { it.name }.toSet())
        assertEquals(setOf("song_1.cho", "song_1 (2).cho"), provider.files.keys.map { it.name }.toSet())
    }

    @Test
    fun `a reused copy is not taken back when the service refuses the upload`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        // Left by an earlier attempt that the network cut off.
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE, copy to THERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        provider.onUpload = { key -> if (key == song(1)) throw IllegalStateException("Refused") }

        synchronize(local, provider, indexOf(song(1) to ORIGINAL))

        assertContentEquals(THERE, local.files[copy])
    }

    @Test
    fun `a copy deleted on another device is not reused`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE, copy to THERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))

        val first = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, indexOf(song(1) to ORIGINAL, copy to THERE)))
        synchronize(local, provider, first.index)

        val copies = local.files.filter { (key, bytes) -> key != song(1) && bytes.contentEquals(THERE) }.keys
        assertEquals(1, copies.size)
        assertContentEquals(THERE, provider.files.getValue(copies.single()).first)
        assertContentEquals(HERE, local.files[song(1)])
        assertContentEquals(HERE, provider.files.getValue(song(1)).first)
    }

    @Test
    fun `a numbered file with other bytes is not reused`() = runTest {
        val other = "Another song".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE, song("song_1 (2)") to other))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))

        synchronize(local, provider, indexOf(song(1) to ORIGINAL))

        assertContentEquals(other, local.files[song("song_1 (2)")])
        assertContentEquals(THERE, local.files[song("song_1 (3)")])
    }

    @Test
    fun `a file met for the first time keeps the cloud folder’s version under its name`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, SyncIndexDocument()))

        assertEquals(listOf(copy.name), result.summary.conflicts)
        assertContentEquals(THERE, local.files[song(1)])
        assertContentEquals(HERE, local.files[copy])
        assertEquals("r1", provider.files.getValue(song(1)).second)
        assertContentEquals(HERE, provider.files.getValue(copy).first)
    }

    @Test
    fun `a file met for the first time with a copy of it here already makes no new one`() = runTest {
        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE, copy to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))

        synchronize(local, provider, SyncIndexDocument())

        assertEquals(setOf(song(1), copy), local.files.keys)
        assertContentEquals(THERE, local.files[song(1)])
        assertContentEquals(HERE, provider.files.getValue(copy).first)
    }

    @Test
    fun `a file met for the first time and saved while it is settled keeps the save rather than a copy of what it replaced`() =
        runTest {
            val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
            val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
            val saved = "Saved during the run".encodeToByteArray()
            provider.onDownload = { key -> if (key == song(1)) local.files[song(1)] = saved }

            synchronize(local, provider, SyncIndexDocument())

            val expected = setOf(THERE.decodeToString(), saved.decodeToString())
            assertEquals(expected, local.files.values.map { it.decodeToString() }.toSet())
            assertEquals(expected, provider.files.values.map { it.first.decodeToString() }.toSet())
            assertEquals(2, local.files.size)
        }

    @Test
    fun `a file met for the first time whose copy name is taken in the cloud during the run keeps all three versions`() = runTest {
        val copy = song("song_1 (2)")
        val another = "Another device's song".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to HERE))
        val provider = FakeSyncProvider(files = mapOf(song(1) to THERE))
        provider.onUpload = { key -> if (key == copy && copy !in provider.files) provider.writeElsewhere(copy, another) }

        synchronize(local, provider, SyncIndexDocument())

        val expected = setOf(HERE, THERE, another).map { it.decodeToString() }.toSet()
        assertContentEquals(THERE, local.files[song(1)])
        assertEquals(expected, local.files.values.map { it.decodeToString() }.toSet())
        assertEquals(expected, provider.files.values.map { it.first.decodeToString() }.toSet())
    }

    @Test
    fun `a conflict copy is not given a name the cloud folder already holds`() = runTest {
        val another = "Another song".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song("x") to HERE))
        val provider = FakeSyncProvider(files = mapOf(song("x") to THERE, song("x (2)") to another))

        val completed = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, indexOf(song("x") to ORIGINAL)))

        assertEquals(listOf("x (3).cho"), completed.summary.conflicts)
        assertContentEquals(HERE, local.files.getValue(song("x")))
        assertContentEquals(another, local.files.getValue(song("x (2)")))
        assertContentEquals(THERE, local.files.getValue(song("x (3)")))
        assertContentEquals(HERE, provider.files.getValue(song("x")).first)
        assertContentEquals(another, provider.files.getValue(song("x (2)")).first)
        assertEquals("r1", provider.files.getValue(song("x (2)")).second)
        assertContentEquals(THERE, provider.files.getValue(song("x (3)")).first)
    }

    @Test
    fun `a file edited elsewhere while this device deletes it is brought back rather than deleted`() = runTest {
        val library = (1..10).associate { song(it) to ORIGINAL }
        val local = FakeLibraryFileLocalSource(files = library - song(1))
        val provider = FakeSyncProvider(files = library)
        provider.onDelete = { provider.files[song(1)] = THERE to "r9" }

        val first = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library)))
        provider.onDelete = {}
        synchronize(local, provider, first.index)

        assertContentEquals(THERE, provider.files.getValue(song(1)).first)
        assertContentEquals(THERE, local.files.getValue(song(1)))
    }
}
