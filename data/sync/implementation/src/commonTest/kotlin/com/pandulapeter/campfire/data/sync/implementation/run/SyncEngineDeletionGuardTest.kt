/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.sync.implementation.COLLECTIONS_WITH_MARGINALIA
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.GIG
import com.pandulapeter.campfire.data.sync.implementation.GIG_COPY
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.indexOf
import com.pandulapeter.campfire.data.sync.implementation.librarySongs
import com.pandulapeter.campfire.data.sync.implementation.marginalia
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncedIndexOf
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The question a run asks before it deletes most of the library on either side, the answers to it, and the runs that
 * must not ask.
 */
class SyncEngineDeletionGuardTest {

    @Test
    fun `a run that would delete the whole library stops and asks before anything moves`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)

        val result = synchronize(local, FakeSyncProvider(), indexOf(*library.toList().toTypedArray()))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 10, total = 10, direction = SyncDeletionDirection.LOCAL),
            result,
        )
        assertEquals(library.keys, local.files.keys)
    }

    @Test
    fun `keeping the files a run asked about uploads them again`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider()

        val result = synchronize(local, provider, indexOf(*library.toList().toTypedArray()), deletionPolicy = SyncDeletionPolicy.KEEP_AND_UPLOAD)

        assertEquals(10, assertIs<SyncEngine.Result.Completed>(result).summary.uploaded)
        assertEquals(library.keys, local.files.keys)
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `keeping the files a run asked about forgets their synced preferences`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val songs = (library.keys.map { it.name } + "elsewhere.cho").associateWith { JsonObject(mapOf("capo" to JsonPrimitive(2))) }

        val result = synchronize(
            local = local,
            provider = FakeSyncProvider(),
            document = indexOf(*library.toList().toTypedArray()).copy(
                syncedPreferences = JsonObject(mapOf("version" to JsonPrimitive(1), "songs" to JsonObject(songs))),
            ),
            deletionPolicy = SyncDeletionPolicy.KEEP_AND_UPLOAD,
        )

        val synced = assertIs<SyncEngine.Result.Completed>(result).index.syncedPreferences
        assertEquals(setOf("elsewhere.cho"), (synced?.get("songs") as? JsonObject)?.keys)
    }

    @Test
    fun `deleting the files a run asked about deletes them`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)

        val result = synchronize(
            local = local,
            provider = FakeSyncProvider(),
            document = indexOf(*library.toList().toTypedArray()),
            deletionPolicy = SyncDeletionPolicy.DELETE_LOCALLY,
        )

        assertEquals(10, assertIs<SyncEngine.Result.Completed>(result).summary.deletedLocally)
        assertTrue(local.files.isEmpty())
    }

    @Test
    fun `a run that would empty the cloud folder stops and asks before anything moves`() = runTest {
        val library = librarySongs(10)
        val provider = FakeSyncProvider(files = library)

        val result = synchronize(FakeLibraryFileLocalSource(files = emptyMap()), provider, syncedIndexOf(library))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 10, total = 10, direction = SyncDeletionDirection.REMOTE),
            result,
        )
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `a small library that vanished from this device stops and asks`() = runTest {
        val library = librarySongs(5)
        // Two of the five are gone from the folder as well, so only three would be deleted from it: fewer than the
        // proportional rule asks about, and not the whole index either.
        val provider = FakeSyncProvider(files = library.filterKeys { it != song(1) && it != song(2) })

        val result = synchronize(FakeLibraryFileLocalSource(files = emptyMap()), provider, syncedIndexOf(library))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 3, total = 5, direction = SyncDeletionDirection.REMOTE),
            result,
        )
        assertEquals(3, provider.files.size)
    }

    @Test
    fun `deleting the files a run asked about removes them from the cloud folder`() = runTest {
        val library = librarySongs(10)
        val provider = FakeSyncProvider(files = library)

        val result = synchronize(
            local = FakeLibraryFileLocalSource(files = emptyMap()),
            provider = provider,
            document = syncedIndexOf(library),
            deletionPolicy = SyncDeletionPolicy.DELETE_REMOTELY,
        )

        assertEquals(10, assertIs<SyncEngine.Result.Completed>(result).summary.deletedRemotely)
        assertTrue(provider.files.isEmpty())
        // One request, so that another device listing the folder meanwhile does not see the deletion half done.
        assertEquals(listOf(10), provider.deleteCalls.map { it.size })
    }

    @Test
    fun `a remote deletion the service refuses fails that file and keeps it in the index`() = runTest {
        val library = librarySongs(10)
        val provider = FakeSyncProvider(files = library).apply { refusedDeletions = setOf(library.keys.first().name) }

        val result = synchronize(
            local = FakeLibraryFileLocalSource(files = emptyMap()),
            provider = provider,
            document = syncedIndexOf(library),
            deletionPolicy = SyncDeletionPolicy.DELETE_REMOTELY,
        )

        val completed = assertIs<SyncEngine.Result.Completed>(result)
        assertEquals(9, completed.summary.deletedRemotely)
        assertEquals(listOf(library.keys.first().name), completed.summary.failed)
        assertEquals(setOf(library.keys.first()), provider.files.keys)
        assertEquals(setOf(library.keys.first().path), completed.index.entries.keys)
    }

    @Test
    fun `keeping the files a run asked about downloads them again`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = emptyMap())
        val provider = FakeSyncProvider(files = library)

        val result = synchronize(local, provider, syncedIndexOf(library), deletionPolicy = SyncDeletionPolicy.KEEP_AND_DOWNLOAD)

        assertEquals(10, assertIs<SyncEngine.Result.Completed>(result).summary.downloaded)
        assertEquals(library.keys, local.files.keys)
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `answering about this device does not let a run empty the cloud folder`() = runTest {
        val library = librarySongs(10)
        val provider = FakeSyncProvider(files = library)

        val result = synchronize(
            local = FakeLibraryFileLocalSource(files = emptyMap()),
            provider = provider,
            document = syncedIndexOf(library),
            deletionPolicy = SyncDeletionPolicy.DELETE_LOCALLY,
        )

        assertEquals(SyncDeletionDirection.REMOTE, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(result).direction)
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `answering about the cloud folder does not let a run empty this device`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)

        val result = synchronize(
            local = local,
            provider = FakeSyncProvider(),
            document = indexOf(*library.toList().toTypedArray()),
            deletionPolicy = SyncDeletionPolicy.DELETE_REMOTELY,
        )

        assertEquals(SyncDeletionDirection.LOCAL, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(result).direction)
        assertEquals(library.keys, local.files.keys)
    }

    @Test
    fun `a second pass counts what the first one deleted and asks before most of the library goes`() = runTest {
        val library = librarySongs(12)
        val local = FakeLibraryFileLocalSource(files = library + (song(12) to "Song 12, edited".encodeToByteArray()))
        // Four gone from the folder before the run: a third of the library, which deletes without asking.
        val provider = FakeSyncProvider(files = library.filterKeys { it !in (1..4).map(::song) })
        // Another device writes the song this one uploads, which takes a second pass, and deletes three more meanwhile:
        // fewer than the guard asks about out of the eight the second pass starts from.
        provider.onUpload = { key ->
            if (key == song(12)) {
                provider.onUpload = {}
                provider.writeElsewhere(song(12), "Song 12, edited elsewhere".encodeToByteArray())
                (5..7).forEach { provider.deleteElsewhere(song(it)) }
            }
        }

        val result = synchronize(local, provider, syncedIndexOf(library))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 7, total = 12, direction = SyncDeletionDirection.LOCAL),
            result,
        )
        assertTrue((5..7).all { song(it) in local.files })
    }

    @Test
    fun `songs gone from either side ask however many documents that do not count as the library stay`() = runTest {
        val songs = librarySongs(4)
        val beside = marginalia(6)
        val whole = songs + beside

        val here = FakeLibraryFileLocalSource(files = whole)
        val emptiedThere = synchronize(here, FakeSyncProvider(files = beside), syncedIndexOf(whole), collections = COLLECTIONS_WITH_MARGINALIA)
        assertEquals(SyncEngine.Result.DeletionsNeedConfirmation(count = 4, total = 10, direction = SyncDeletionDirection.LOCAL), emptiedThere)
        assertEquals(whole.keys, here.files.keys)

        // One song is gone from the folder as well, so that only the lost library folder can ask.
        val provider = FakeSyncProvider(files = whole - song(1))
        val lostHere = synchronize(FakeLibraryFileLocalSource(files = beside), provider, syncedIndexOf(whole), collections = COLLECTIONS_WITH_MARGINALIA)
        assertEquals(SyncEngine.Result.DeletionsNeedConfirmation(count = 3, total = 10, direction = SyncDeletionDirection.REMOTE), lostHere)
        assertEquals((whole - song(1)).keys, provider.files.keys)
    }

    @Test
    fun `a missing setlists folder stops a run that would delete its few setlists from the cloud`() = runTest {
        val songs = librarySongs(20)
        val local = FakeLibraryFileLocalSource(files = songs).apply { missingFolders = setOf(LibraryCollections.SETLISTS) }
        val provider = FakeSyncProvider(files = songs + SETLISTS)

        val result = synchronize(local, provider, syncedIndexOf(songs + SETLISTS))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(
                count = 2,
                total = 22,
                direction = SyncDeletionDirection.REMOTE,
                missingFolders = setOf(LibraryCollections.SETLISTS),
            ),
            result,
        )
        assertEquals((songs + SETLISTS).keys, provider.files.keys)
    }

    @Test
    fun `setlists deleted one by one are deleted from the cloud without asking`() = runTest {
        val songs = librarySongs(20)
        val provider = FakeSyncProvider(files = songs + SETLISTS)

        val result = synchronize(FakeLibraryFileLocalSource(files = songs), provider, syncedIndexOf(songs + SETLISTS))

        assertEquals(2, assertIs<SyncEngine.Result.Completed>(result).summary.deletedRemotely)
        assertEquals(songs.keys, provider.files.keys)
    }

    @Test
    fun `an emptied songs folder beside many styles stops and asks`() = runTest {
        val songs = librarySongs(10)
        val styles = (1..12).associate { SyncKey(kind = LibraryCollections.STYLES, name = "style_$it.style") to "Style $it".encodeToByteArray() }
        val provider = FakeSyncProvider(files = songs + styles)

        val result = synchronize(FakeLibraryFileLocalSource(files = styles), provider, syncedIndexOf(songs + styles))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 10, total = 22, direction = SyncDeletionDirection.REMOTE),
            result,
        )
        assertEquals((songs + styles).keys, provider.files.keys)
    }

    /** The rule's cost, on purpose: a tidy-up of a small collection elsewhere is asked about on the device that follows. */
    @Test
    fun `most of a small collection deleted elsewhere asks on the device that follows`() = runTest {
        val songs = librarySongs(30)
        val setlists = (1..6).associate { SyncKey(kind = LibraryCollections.SETLISTS, name = "set_$it.setlist.json") to "{}".encodeToByteArray() }
        val library = songs + setlists

        val gone = setlists.keys.take(5).toSet()
        val local = FakeLibraryFileLocalSource(files = library)
        val result = synchronize(local, FakeSyncProvider(files = library - gone), syncedIndexOf(library))

        assertEquals(
            SyncEngine.Result.DeletionsNeedConfirmation(count = 5, total = 36, direction = SyncDeletionDirection.LOCAL),
            result,
        )
        assertEquals(library.keys, local.files.keys)

        val fewer = setlists.keys.take(4).toSet()
        val following = FakeLibraryFileLocalSource(files = library)
        val completed = synchronize(following, FakeSyncProvider(files = library - fewer), syncedIndexOf(library))

        assertEquals(4, assertIs<SyncEngine.Result.Completed>(completed).summary.deletedLocally)
        assertEquals((library - fewer).keys, following.files.keys)
    }

    @Test
    fun `a missing folder the index knows no file of asks nothing`() = runTest {
        val songs = librarySongs(20)
        val local = FakeLibraryFileLocalSource(files = songs - song(1)).apply { missingFolders = setOf(LibraryCollections.SETLISTS) }

        val result = synchronize(local, FakeSyncProvider(files = songs), syncedIndexOf(songs))

        assertEquals(1, assertIs<SyncEngine.Result.Completed>(result).summary.deletedRemotely)
    }

    @Test
    fun `a song deleted beside a missing folder whose files are gone from the cloud too asks nothing`() = runTest {
        val songs = librarySongs(20)
        val local = FakeLibraryFileLocalSource(files = songs - song(1)).apply { missingFolders = setOf(LibraryCollections.SETLISTS) }

        val result = synchronize(local, FakeSyncProvider(files = songs), syncedIndexOf(songs + SETLISTS))

        assertEquals(1, assertIs<SyncEngine.Result.Completed>(result).summary.deletedRemotely)
    }

    @Test
    fun `keeping the files a run asked about does not ask about the few deleted here`() = runTest {
        val library = librarySongs(30)
        val kept = library - (17..24).map(::song).toSet()
        val local = FakeLibraryFileLocalSource(files = kept)
        val provider = FakeSyncProvider(files = library - (1..16).map(::song).toSet())

        val result = synchronize(local, provider, syncedIndexOf(library), deletionPolicy = SyncDeletionPolicy.KEEP_AND_UPLOAD)

        assertIs<SyncEngine.Result.Completed>(result)
        assertEquals(kept.keys, local.files.keys)
        assertEquals(kept.keys, provider.files.keys)
    }

    @Test
    fun `an answer about the cloud folder moves nothing while the question about this device is open`() = runTest {
        val songs = librarySongs(20)
        val setlist = mapOf(GIG to "{}".encodeToByteArray())
        val remote = librarySongs(30) - (1..12).map(::song).toSet() + setlist
        val local = FakeLibraryFileLocalSource(files = songs).apply { missingFolders = setOf(LibraryCollections.SETLISTS) }
        val provider = FakeSyncProvider(files = remote)
        var document = syncedIndexOf(songs + setlist)
        val question = SyncEngine.Result.DeletionsNeedConfirmation(
            count = 12,
            total = 21,
            direction = SyncDeletionDirection.LOCAL,
            missingFolders = setOf(LibraryCollections.SETLISTS),
        )

        listOf(SyncDeletionPolicy.DELETE_REMOTELY, SyncDeletionPolicy.ASK).forEach { policy ->
            val result = synchronize(local, provider, document, onIndexChanged = { document = it() }, deletionPolicy = policy)

            assertEquals(question, result)
            assertEquals(songs.keys, local.files.keys)
            assertEquals(remote.keys, provider.files.keys)
        }
    }

    @Test
    fun `where each side lost a collection both questions can be answered one after the other`() = runTest {
        val songs = librarySongs(8)
        val setlists = (1..8).associate { SyncKey(LibraryCollections.SETLISTS, "gig_$it.setlist.json") to "{}".encodeToByteArray() }
        val added = mapOf(song(20) to "Song 20".encodeToByteArray())
        val local = FakeLibraryFileLocalSource(files = setlists + songs.filterKeys { it == song(1) })
        val provider = FakeSyncProvider(files = songs + added)
        var document = syncedIndexOf(songs + setlists)
        suspend fun run(policy: SyncDeletionPolicy) =
            synchronize(local, provider, document, onIndexChanged = { document = it() }, deletionPolicy = policy)

        assertEquals(SyncDeletionDirection.LOCAL, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(run(SyncDeletionPolicy.ASK)).direction)
        assertEquals(SyncDeletionDirection.REMOTE, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(run(SyncDeletionPolicy.DELETE_LOCALLY)).direction)
        assertEquals(setOf(song(1)), local.files.keys.toSet(), "A song new to the index waits, since it would dilute the open question")
        assertEquals((songs + added).keys, provider.files.keys.toSet())
        assertEquals(SyncDeletionDirection.REMOTE, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(run(SyncDeletionPolicy.ASK)).direction)
        assertIs<SyncEngine.Result.Completed>(run(SyncDeletionPolicy.DELETE_REMOTELY))
        assertEquals(setOf(song(1), song(20)), local.files.keys.toSet())
        assertEquals(setOf(song(1), song(20)), provider.files.keys.toSet())
    }

    @Test
    fun `an answer to keep what the cloud lost is carried out while everything new to either side waits for the other question`() = runTest {
        val songs = librarySongs(8)
        val setlists = (1..8).associate { SyncKey(LibraryCollections.SETLISTS, "gig_$it.setlist.json") to "{}".encodeToByteArray() }
        val edited = song(1) to "Edited here".encodeToByteArray()
        val made = song(30) to "Made here".encodeToByteArray()
        val here = setlists + edited + made
        val inFolder = songs + (song(1) to "Edited there".encodeToByteArray()) + (song(20) to "Made there".encodeToByteArray())
        val local = FakeLibraryFileLocalSource(files = here)
        val provider = FakeSyncProvider(files = inFolder)
        var document = syncedIndexOf(songs + setlists)

        listOf(SyncDeletionPolicy.KEEP_AND_UPLOAD, SyncDeletionPolicy.ASK).forEach { policy ->
            val result = synchronize(local, provider, document, onIndexChanged = { document = it() }, deletionPolicy = policy)

            assertEquals(SyncDeletionDirection.REMOTE, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(result).direction)
            assertEquals(here.keys, local.files.keys.toSet())
            assertEquals(inFolder.keys + setlists.keys, provider.files.keys.toSet())
        }
    }

    @Test
    fun `the question about a library with no song left stays open though the other answer was carried out`() = runTest {
        val songs = librarySongs(3)
        val notes = marginalia(1)
        val local = FakeLibraryFileLocalSource(files = notes)
        val provider = FakeSyncProvider(files = songs + (song(1) to "Edited there".encodeToByteArray()))
        var document = syncedIndexOf(songs + notes)

        listOf(SyncDeletionPolicy.DELETE_LOCALLY, SyncDeletionPolicy.ASK).forEach { policy ->
            val result = synchronize(local, provider, document, onIndexChanged = { document = it() }, collections = COLLECTIONS_WITH_MARGINALIA, deletionPolicy = policy)

            assertEquals(SyncDeletionDirection.REMOTE, assertIs<SyncEngine.Result.DeletionsNeedConfirmation>(result).direction)
            assertEquals(emptySet(), local.files.keys.toSet())
            assertEquals(songs.keys, provider.files.keys.toSet())
        }
    }

    @Test
    fun `a run with no index never asks`() = runTest {
        val result = synchronize(FakeLibraryFileLocalSource(files = emptyMap()), FakeSyncProvider(), SyncIndexDocument())

        assertIs<SyncEngine.Result.Completed>(result)
    }

    @Test
    fun `a run that deletes a few files out of many does not ask`() = runTest {
        val library = librarySongs(10)
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library.filterKeys { it != song(1) && it != song(2) })

        val result = synchronize(
            local = local,
            provider = provider,
            document = indexOf(*library.toList().toTypedArray()).let { document ->
                // In step with the fake's starting revision, so that only the two missing files make a plan.
                document.copy(entries = document.entries.mapValues { (_, entry) -> entry.copy(remoteRevision = "r1") })
            },
        )

        assertEquals(2, assertIs<SyncEngine.Result.Completed>(result).summary.deletedLocally)
        assertEquals(8, local.files.size)
    }

    /** A phone restored from a backup, which carries the library but not the index, signing in again. */
    @Test
    fun `with no index a file that is the same on both sides moves nothing`() = runTest {
        val library = librarySongs(1)
        val local = FakeLibraryFileLocalSource(files = library)
        var uploads = 0
        val provider = FakeSyncProvider(files = library, onUpload = { uploads++ })

        val completed = assertIs<SyncEngine.Result.Completed>(synchronize(local, provider, SyncIndexDocument()))

        assertFalse(completed.summary.hasChanges)
        assertEquals(0, uploads)
        assertNull(provider.downloadCounts[song(1)])
        assertEquals(setOf(song(1).path), completed.index.entries.keys)
    }

    private companion object {
        val SETLISTS = mapOf(GIG to "{}".encodeToByteArray(), GIG_COPY to "{ }".encodeToByteArray())
    }
}
