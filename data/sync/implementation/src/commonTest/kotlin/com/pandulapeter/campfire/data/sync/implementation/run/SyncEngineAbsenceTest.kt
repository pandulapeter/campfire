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

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.librarySongs
import com.pandulapeter.campfire.data.sync.implementation.renamedIndexOf
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncedIndexOf
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * A listing that leaves out a file the folder holds, and the question the engine asks the folder before it deletes such
 * a file here ([SyncFolder.stillHolds]).
 */
class SyncEngineAbsenceTest {

    @Test
    fun `a listing that leaves out a file the folder holds deletes nothing here`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library, confirmsAbsences = true)
        provider.listingFault = FakeSyncProvider.ListingFault.Partial { it == song(3).path }

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library)))

        assertEquals(library.keys, local.files.keys)
        assertEquals(library.keys, provider.files.keys)
        assertEquals(0, result.summary.deletedLocally)
        assertEquals(listOf(listOf(RemoteDeletion(LibraryCollections.SONGS, song(3).name, expectedRevision = "r1"))), provider.stillHoldsCalls)
        assertEquals(syncedIndexOf(library).entries, result.index.entries)
    }

    @Test
    fun `a listing that leaves out a whole collection asks nothing and deletes nothing here`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library, confirmsAbsences = true)
        provider.listingFault = FakeSyncProvider.ListingFault.Partial { it.startsWith("${LibraryCollections.SONGS.id}/") }

        val result = synchronize(local, provider, syncedIndexOf(library))

        assertIs<SyncEngine.Result.Completed>(result)
        assertEquals(library.keys, local.files.keys)
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `the mark of a file put here stays where the folder has moved on from the revision listed`() = runTest {
        val library = librarySongs(2)
        val provider = FakeSyncProvider(files = library, confirmsAbsences = true)
        val listed = provider.list().files
        provider.upload(LibraryCollections.SONGS, song(1).name, "An edit".encodeToByteArray(), expectedRevision = "r1")

        val settled = provider.marksInStep(marks = mapOf(song(1) to 1L, song(2) to 2L), index = syncedIndexOf(library).toIndex(LibraryCollections.all), listed = listed, logger = {})

        assertEquals(mapOf(song(2) to 2L), settled)
    }

    @Test
    fun `a file the folder confirms gone is still deleted here`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library - song(3), confirmsAbsences = true)

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library)))

        assertEquals(1, result.summary.deletedLocally)
        assertEquals(library.keys - song(3), local.files.keys)
    }

    @Test
    fun `a provider whose listings are whole is never asked and its listing decides`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library)
        provider.listingFault = FakeSyncProvider.ListingFault.Partial { it == song(3).path }

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library)))

        // The default answers none without a request: what the engine did before it asked at all.
        assertEquals(1, result.summary.deletedLocally)
        assertEquals(library.keys - song(3), local.files.keys)
    }

    @Test
    fun `a run with nothing to delete here asks the folder nothing`() = runTest {
        val library = librarySongs(3)
        val provider = FakeSyncProvider(files = library, confirmsAbsences = true)

        synchronize(FakeLibraryFileLocalSource(files = library), provider, syncedIndexOf(library))

        assertTrue(provider.stillHoldsCalls.isEmpty())
    }

    /**
     * Another device renamed the song away from a name, and this one renamed it back while its listing still showed the
     * old name, deleted since, beside the new one: recorded in step, the old name would read as deleted from the folder
     * by the next run, which would delete the only copy left here, the rename's new name being gone from the folder too.
     */
    @Test
    fun `a song renamed back onto a name a stale listing still shows goes up again`() = runTest {
        val bytes = "Song".encodeToByteArray()
        val provider = FakeSyncProvider(files = mapOf(song("hallelujah") to bytes), confirmsAbsences = true)
        provider.upload(LibraryCollections.SONGS, song("cafe").name, bytes, expectedRevision = null)
        provider.delete(listOf(RemoteDeletion(LibraryCollections.SONGS, song("hallelujah").name, expectedRevision = "r1")))
        val local = FakeLibraryFileLocalSource(files = mapOf(song("hallelujah") to bytes))
        val index = renamedIndexOf(song("cafe") to bytes, revision = provider.files.getValue(song("cafe")).second)
        provider.listingFault = FakeSyncProvider.ListingFault.Stale(writesAgo = 1, notBefore = 0)

        // The rename's old name is the whole index, which the deletion guard would otherwise ask about.
        val first = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, index, deletionPolicy = SyncDeletionPolicy.DELETE_REMOTELY))
        synchronize(local, provider, first.index)

        assertEquals(mapOf(song("hallelujah") to "Song"), local.files.mapValues { it.value.decodeToString() })
        assertEquals(mapOf(song("hallelujah") to "Song"), provider.files.mapValues { it.value.first.decodeToString() })
    }

    @Test
    fun `a song put back while a stale listing still shows the one deleted goes up again`() = runTest {
        val library = librarySongs(5)
        val provider = FakeSyncProvider(files = library, confirmsAbsences = true)
        provider.delete(listOf(RemoteDeletion(LibraryCollections.SONGS, song(1).name, expectedRevision = "r1")))
        val local = FakeLibraryFileLocalSource(files = library - song(1))
        local.files[song(1)] = library.getValue(song(1))
        provider.listingFault = FakeSyncProvider.ListingFault.Stale(writesAgo = 1, notBefore = 0)

        val first = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library - song(1))))
        synchronize(local, provider, first.index)

        assertEquals(library.keys, local.files.keys)
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `a song deleted and put back while the run is about to delete it goes up again`() = runTest {
        val library = librarySongs(5)
        val local = FakeLibraryFileLocalSource(files = library)
        val folder = FakeSyncProvider(files = library - song(3), confirmsAbsences = true)
        val provider = object : SyncFolder by folder {
            override suspend fun stillHolds(files: List<RemoteDeletion>, onAnswered: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> {
                local.files -= song(3)
                local.files[song(3)] = library.getValue(song(3))
                return emptyMap()
            }
        }

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library)))

        assertEquals(library.keys, local.files.keys)
        assertEquals(library.keys, folder.files.keys)
        assertEquals(setOf(song(3)), result.index.settledMarks.keys)
    }

    @Test
    fun `a question the folder fails to answer keeps every file here`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = object : SyncFolder by FakeSyncProvider(files = library - song(3)) {
            override suspend fun stillHolds(files: List<RemoteDeletion>, onAnswered: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> = error("Refused")
        }

        val result = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, syncedIndexOf(library)))

        assertEquals(0, result.summary.deletedLocally)
        assertEquals(library.keys, local.files.keys)
    }

    @Test
    fun `a folder that cannot be reached when asked ends the run`() = runTest {
        val library = librarySongs(10)
        val provider = object : SyncFolder by FakeSyncProvider(files = library - song(3)) {
            override suspend fun stillHolds(files: List<RemoteDeletion>, onAnswered: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> = throw SyncNetworkException("Offline")
        }

        assertFailsWith<SyncNetworkException> { synchronize(FakeLibraryFileLocalSource(files = library), provider, syncedIndexOf(library)) }
    }
}
