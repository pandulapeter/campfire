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
import com.pandulapeter.campfire.data.sync.implementation.DayBlindSetlistComparison
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.GIG
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.indexOf
import com.pandulapeter.campfire.data.sync.implementation.marginalia
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.syncedIndexOf
import com.pandulapeter.campfire.data.sync.implementation.synchronize
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * A demo file this device planted, met in the cloud folder for the first time: still as planted, it takes the folder's
 * version with no copy, and changed here it keeps both like any other file.
 */
class SyncEnginePlantedDemoTest {

    @Test
    fun `an untouched planted demo song takes the cloud folder’s version and keeps no copy`() = runTest {
        val planted = "Demo, as this version plants it".encodeToByteArray()
        val there = "Demo, as an older version planted it".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to planted))
        val provider = FakeSyncProvider(files = mapOf(song(1) to there))

        val result = synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> if (key == song(1)) localContentHash(planted) else null },
        )

        val completed = assertIs<SyncEngine.Result.Completed>(result)
        assertContentEquals(there, local.files[song(1)])
        assertEquals(setOf(song(1)), local.files.keys)
        assertEquals(setOf(song(1)), provider.files.keys)
        assertContentEquals(there, provider.files.getValue(song(1)).first)
        assertEquals(emptyList(), completed.summary.conflicts)
        assertEquals(localContentHash(there), completed.index.entries.getValue(song(1).path).localHash)
    }

    @Test
    fun `a planted demo song put back here before a first run completed goes up where the cloud folder has none`() = runTest {
        val planted = "Demo, as this version plants it".encodeToByteArray()
        val there = "Demo, as an older version planted it".encodeToByteArray()
        val local = FakeLibraryFileLocalSource()
        local.files[song(1)] = planted
        local.files[song(2)] = planted
        val provider = FakeSyncProvider(files = mapOf(song(1) to there))

        synchronize(local = local, provider = provider, document = SyncIndexDocument(), plantedContentHash = { localContentHash(planted) })

        assertEquals(setOf(song(1), song(2)), local.files.keys)
        assertEquals(local.files.keys, provider.files.keys)
        assertContentEquals(there, local.files[song(1)])
    }

    @Test
    fun `a planted demo song goes up into a folder holding only documents that do not count as the library`() = runTest {
        val planted = "Demo".encodeToByteArray()
        val provider = FakeSyncProvider(files = marginalia(2))
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to planted))

        synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> if (key == song(1)) localContentHash(planted) else null },
            collections = COLLECTIONS_WITH_MARGINALIA,
        )

        assertEquals(marginalia(2).keys + song(1), provider.files.keys)
        assertEquals(provider.files.keys, local.files.keys)
    }

    @Test
    fun `a planted demo song edited here is kept next to the cloud folder’s version`() = runTest {
        val planted = "Demo, as this version plants it".encodeToByteArray()
        val edited = "Demo, with the user's own verse".encodeToByteArray()
        val there = "Demo, as an older version planted it".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to edited))
        val provider = FakeSyncProvider(files = mapOf(song(1) to there))

        val result = synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> if (key == song(1)) localContentHash(planted) else null },
        )

        val copy = SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")
        assertContentEquals(there, local.files[song(1)])
        assertContentEquals(edited, local.files[copy])
        assertContentEquals(there, provider.files.getValue(song(1)).first)
        assertContentEquals(edited, provider.files.getValue(copy).first)
        assertEquals(listOf("song_1 (2).cho"), assertIs<SyncEngine.Result.Completed>(result).summary.conflicts)
    }

    @Test
    fun `a file planted under another name does not make this one yield`() = runTest {
        val here = "Song, as written here".encodeToByteArray()
        val there = "Song, as written there".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to here))
        val provider = FakeSyncProvider(files = mapOf(song(1) to there))

        val result = synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> if (key == song(2)) localContentHash(here) else null },
        )

        assertContentEquals(there, local.files[song(1)])
        assertContentEquals(here, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")])
        assertEquals(listOf("song_1 (2).cho"), assertIs<SyncEngine.Result.Completed>(result).summary.conflicts)
    }

    @Test
    fun `a planted demo song changed back here after a synced edit keeps its copy`() = runTest {
        val planted = "Demo, as this version plants it".encodeToByteArray()
        val edited = "Demo, with a tag this device took off again".encodeToByteArray()
        val there = "Demo, with a verse another device edited".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to planted))
        val provider = FakeSyncProvider(files = mapOf(song(1) to there))

        val result = synchronize(
            local = local,
            provider = provider,
            document = indexOf(song(1) to edited),
            plantedContentHash = { key -> if (key == song(1)) localContentHash(planted) else null },
        )

        assertContentEquals(planted, local.files[song(1)])
        assertContentEquals(there, local.files[SyncKey(kind = LibraryCollections.SONGS, name = "song_1 (2).cho")])
        assertEquals(listOf("song_1 (2).cho"), assertIs<SyncEngine.Result.Completed>(result).summary.conflicts)
    }

    @Test
    fun `a planted demo setlist that changed in more than its day takes the folder’s version`() = runTest {
        val here = "Gig;date:2026-10-07;songs:a,b".encodeToByteArray()
        val there = "Gig;date:2026-10-05;songs:a,c".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(GIG to here))
        val provider = FakeSyncProvider(files = mapOf(GIG to there))

        val result = synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> if (key == GIG) localContentHash(here) else null },
        )

        assertContentEquals(there, local.files[GIG])
        assertEquals(setOf(GIG), local.files.keys)
        assertEquals(emptyList(), assertIs<SyncEngine.Result.Completed>(result).summary.conflicts)
    }

    @Test
    fun `an untouched demo library joining a folder that holds documents is removed here and never uploaded`() = runTest {
        val plantedSong = "Demo song, as planted".encodeToByteArray()
        val plantedSetlist = "Gig;date:2026-10-07;songs:song_1".encodeToByteArray()
        val theirs = "A song of the folder's".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to plantedSong, GIG to plantedSetlist))
        var uploads = 0
        val provider = FakeSyncProvider(files = mapOf(song(2) to theirs), onUpload = { uploads++ })

        val result = synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> mapOf(song(1) to plantedSong, GIG to plantedSetlist)[key]?.let(::localContentHash) },
        )

        val completed = assertIs<SyncEngine.Result.Completed>(result)
        assertEquals(0, uploads)
        assertEquals(setOf(song(2)), provider.files.keys)
        assertEquals(setOf(song(2)), local.files.keys)
        assertEquals(setOf(song(2).path), completed.index.entries.keys)
    }

    @Test
    fun `an untouched demo library is still left behind when the first run was cut short after its downloads`() = runTest {
        val plantedSong = "Demo song, as planted".encodeToByteArray()
        val plantedSetlist = "Gig;date:2026-10-07;songs:song_1".encodeToByteArray()
        val theirs = "A song of the folder's".encodeToByteArray()
        val another = "Another song of the folder's".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to plantedSong, GIG to plantedSetlist, song(2) to theirs))
        var uploads = 0
        val provider = FakeSyncProvider(files = mapOf(song(2) to theirs, song(3) to another), onUpload = { uploads++ })

        synchronize(
            local = local,
            provider = provider,
            document = indexOf(song(2) to theirs).copy(lastSyncedAt = 0),
            plantedContentHash = { key -> mapOf(song(1) to plantedSong, GIG to plantedSetlist)[key]?.let(::localContentHash) },
        )

        assertEquals(0, uploads)
        assertEquals(setOf(song(2), song(3)), provider.files.keys)
        assertEquals(setOf(song(2), song(3)), local.files.keys)
    }

    @Test
    fun `an untouched demo library is left behind in a folder joined after another account’s`() = runTest {
        val plantedSong = "Demo song, as planted".encodeToByteArray()
        val plantedSetlist = "Gig;date:2026-10-07;songs:song_1".encodeToByteArray()
        val theirs = "A song of the folder's".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to plantedSong, GIG to plantedSetlist))
        var uploads = 0
        val provider = FakeSyncProvider(files = mapOf(song(2) to theirs), onUpload = { uploads++ })

        synchronize(
            local = local,
            provider = provider,
            document = indexOf(song(2) to theirs).copy(accountId = "another"),
            plantedContentHash = { key -> mapOf(song(1) to plantedSong, GIG to plantedSetlist)[key]?.let(::localContentHash) },
        )

        assertEquals(0, uploads)
        assertEquals(setOf(song(2)), provider.files.keys)
        assertEquals(setOf(song(2)), local.files.keys)
    }

    @Test
    fun `an untouched demo library added back on a device that has synced with the folder is uploaded`() = runTest {
        val plantedSong = "Demo song, as planted".encodeToByteArray()
        val plantedSetlist = "Gig;date:2026-10-07;songs:song_1".encodeToByteArray()
        val theirs = "A song of the folder's".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to plantedSong, GIG to plantedSetlist, song(2) to theirs))
        val provider = FakeSyncProvider(files = mapOf(song(2) to theirs))

        synchronize(
            local = local,
            provider = provider,
            document = indexOf(song(2) to theirs),
            plantedContentHash = { key -> mapOf(song(1) to plantedSong, GIG to plantedSetlist)[key]?.let(::localContentHash) },
        )

        assertEquals(setOf(song(1), song(2), GIG), provider.files.keys)
        assertEquals(setOf(song(1), song(2), GIG), local.files.keys)
    }

    @Test
    fun `an untouched demo song a setlist of the user’s own names is uploaded into a folder that holds documents`() = runTest {
        val plantedFiles = mapOf(
            song(1) to "Demo song, as planted".encodeToByteArray(),
            song(2) to "Another demo song".encodeToByteArray(),
            GIG to "Gig;date:2026-10-07;songs:song_1,song_2".encodeToByteArray(),
        )
        val local = FakeLibraryFileLocalSource(files = plantedFiles + (MINE to "Mine;songs:Song_1".encodeToByteArray()))
        val provider = FakeSyncProvider(files = mapOf(song(3) to "A song of the folder's".encodeToByteArray()))

        synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            setlistComparison = DayBlindSetlistComparison,
            plantedContentHash = { key -> plantedFiles[key]?.let(::localContentHash) },
        )

        assertEquals(setOf(song(1), song(3), MINE), provider.files.keys)
        assertEquals(setOf(song(1), song(3), MINE), local.files.keys)
    }

    @Test
    fun `an unreadable setlist here keeps the untouched demo library`() = runTest {
        val plantedFiles = mapOf(
            song(1) to "Demo song, as planted".encodeToByteArray(),
            song(2) to "Another demo song".encodeToByteArray(),
        )
        val local = FakeLibraryFileLocalSource(
            files = plantedFiles + (MINE to "Mine;songs:song_1".encodeToByteArray()),
            onRead = { key -> if (key == MINE) throw LibraryStorageException("Unreadable") },
        )
        val provider = FakeSyncProvider(files = mapOf(song(3) to "A song of the folder's".encodeToByteArray()))

        synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            setlistComparison = DayBlindSetlistComparison,
            plantedContentHash = { key -> plantedFiles[key]?.let(::localContentHash) },
        )

        assertEquals(setOf(song(1), song(2), song(3), MINE), local.files.keys)
        assertEquals(setOf(song(1), song(2), song(3)), provider.files.keys)
    }

    @Test
    fun `a demo setlist edited here goes up with the untouched demo songs it names into a folder that holds documents`() = runTest {
        val plantedSongs = mapOf(song(1) to "Demo song, as planted".encodeToByteArray(), song(2) to "Another demo song".encodeToByteArray())
        val plantedSetlist = "Gig;date:2026-10-07;songs:song_1,song_2".encodeToByteArray()
        val editedSetlist = "Gig;date:2026-10-07;songs:song_1,song_2,song_3".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = plantedSongs + (GIG to editedSetlist))
        val provider = FakeSyncProvider(files = mapOf(song(3) to "A song of the folder's".encodeToByteArray()))

        synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> (plantedSongs + (GIG to plantedSetlist))[key]?.let(::localContentHash) },
        )

        assertEquals(setOf(song(1), song(2), song(3), GIG), provider.files.keys)
        assertEquals(setOf(song(1), song(2), song(3), GIG), local.files.keys)
    }

    @Test
    fun `an untouched demo library joining an empty folder is uploaded`() = runTest {
        val plantedSong = "Demo song, as planted".encodeToByteArray()
        val plantedSetlist = "Gig;date:2026-10-07;songs:song_1".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to plantedSong, GIG to plantedSetlist))
        val provider = FakeSyncProvider()

        synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> mapOf(song(1) to plantedSong, GIG to plantedSetlist)[key]?.let(::localContentHash) },
        )

        assertEquals(setOf(song(1), GIG), provider.files.keys)
        assertEquals(setOf(song(1), GIG), local.files.keys)
    }

    @Test
    fun `a resumed first run into an empty folder uploads the rest of the demo library`() = runTest {
        val planted = DEMO_LIBRARY
        val local = FakeLibraryFileLocalSource(files = planted)
        val provider = FakeSyncProvider(files = mapOf(song(1) to planted.getValue(song(1))))

        synchronize(
            local = local,
            provider = provider,
            document = syncedIndexOf(mapOf(song(1) to planted.getValue(song(1)))).copy(lastSyncedAt = 0, plantedFilesGoUp = true),
            plantedContentHash = { key -> planted[key]?.let(::localContentHash) },
        )

        assertEquals(planted.keys, provider.files.keys)
        assertEquals(planted.keys, local.files.keys)
    }

    @Test
    fun `a resumed first run uploads the rest of the demo library after the song edited here has gone up`() = runTest {
        val planted = DEMO_LIBRARY
        val inStep = mapOf(
            song(1) to "Demo song, with the user's own verse".encodeToByteArray(),
            song(3) to "A song of the folder's".encodeToByteArray(),
        )
        val local = FakeLibraryFileLocalSource(files = planted + inStep)
        val provider = FakeSyncProvider(files = inStep)

        synchronize(
            local = local,
            provider = provider,
            document = syncedIndexOf(inStep).copy(lastSyncedAt = 0, plantedFilesGoUp = true),
            plantedContentHash = { key -> planted[key]?.let(::localContentHash) },
        )

        assertEquals(planted.keys + song(3), provider.files.keys)
        assertEquals(planted.keys + song(3), local.files.keys)
    }

    @Test
    fun `the decision to upload the demo library is in the index before the first upload starts`() = runTest {
        val planted = DEMO_LIBRARY
        var latestIndex: SyncIndexDocument? = null
        val indexesAtUploads = mutableListOf<SyncIndexDocument?>()
        val provider = FakeSyncProvider(onUpload = { indexesAtUploads += latestIndex })

        val result = synchronize(
            local = FakeLibraryFileLocalSource(files = planted),
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> planted[key]?.let(::localContentHash) },
            onIndexChanged = { snapshot -> latestIndex = snapshot() },
            onTransfersStarting = { snapshot -> latestIndex = snapshot() },
        )

        assertEquals(planted.size, indexesAtUploads.size)
        assertTrue(indexesAtUploads.all { it?.plantedFilesGoUp == true })
        assertTrue(latestIndex?.plantedFilesGoUp == true)
        // Still there for a run stopped while the folder document settles; the final write clears it.
        assertTrue(assertIs<SyncEngine.Result.Completed>(result).index.plantedFilesGoUp)
    }

    @Test
    fun `a first run cut short after an upload into an empty folder is taken up with the rest of the demo library`() = runTest {
        val planted = DEMO_LIBRARY
        val local = FakeLibraryFileLocalSource(files = planted)
        val provider = FakeSyncProvider()
        provider.onUpload = { if (provider.files.isNotEmpty()) throw SyncNetworkException("Offline") }
        var latestIndex = SyncIndexDocument()
        assertFailsWith<SyncNetworkException> {
            synchronize(
                local = local,
                provider = provider,
                document = latestIndex,
                plantedContentHash = { key -> planted[key]?.let(::localContentHash) },
                onIndexChanged = { snapshot -> latestIndex = snapshot() },
            )
        }
        assertEquals(1, provider.files.size)

        provider.onUpload = {}
        synchronize(
            local = local,
            provider = provider,
            document = latestIndex,
            plantedContentHash = { key -> planted[key]?.let(::localContentHash) },
        )

        assertEquals(planted.keys, provider.files.keys)
        assertEquals(planted.keys, local.files.keys)
    }

    @Test
    fun `a demo song edited here and joining a folder that holds documents is uploaded`() = runTest {
        val planted = "Demo song, as planted".encodeToByteArray()
        val edited = "Demo song, with the user's own verse".encodeToByteArray()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to edited))
        val provider = FakeSyncProvider(files = mapOf(song(2) to "A song of the folder's".encodeToByteArray()))

        synchronize(
            local = local,
            provider = provider,
            document = SyncIndexDocument(),
            plantedContentHash = { key -> if (key == song(1)) localContentHash(planted) else null },
        )

        assertContentEquals(edited, provider.files.getValue(song(1)).first)
        assertEquals(setOf(song(1), song(2)), local.files.keys)
    }

    private companion object {
        val MINE = SyncKey(kind = LibraryCollections.SETLISTS, name = "mine.setlist.json")
        val DEMO_LIBRARY = mapOf(
            song(1) to "Demo song, as planted".encodeToByteArray(),
            song(2) to "Another demo song".encodeToByteArray(),
            GIG to "Gig;date:2026-10-07;songs:song_1,song_2".encodeToByteArray(),
        )
    }
}
