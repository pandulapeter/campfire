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

import com.pandulapeter.campfire.data.sync.implementation.CAMPFIRE_REFERENCING
import com.pandulapeter.campfire.data.sync.implementation.LocalFileState
import com.pandulapeter.campfire.data.sync.implementation.RemoteFileState
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncOperation
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The whole point of keeping the planner a pure function: every way a file can differ between two devices is one
 * case here, including the ones that would otherwise only show up as a song someone lost.
 */
class SyncPlannerTest {

    @Test
    fun `a file that is new locally goes up`() = assertEquals(
        expected = listOf(SyncOperation.Upload(SONG, expectedRevision = null)),
        actual = SyncPlanner.plan(local = listOf(local(SONG, "a")), remote = emptyList(), index = emptyMap(), referencing = CAMPFIRE_REFERENCING),
    )

    @Test
    fun `a file that is new remotely comes down`() = assertEquals(
        expected = listOf(SyncOperation.Download(SONG, revision = "r1")),
        actual = SyncPlanner.plan(local = emptyList(), remote = listOf(remote(SONG, "r1")), index = emptyMap(), referencing = CAMPFIRE_REFERENCING),
    )

    @Test
    fun `a file that has not moved on either side is left alone`() = assertEquals(
        expected = emptyList(),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "a")),
            remote = listOf(remote(SONG, "r1")),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file edited locally goes up against the revision the last run saw`() = assertEquals(
        expected = listOf(SyncOperation.Upload(SONG, expectedRevision = "r1")),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "b")),
            remote = listOf(remote(SONG, "r1")),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file edited remotely comes down`() = assertEquals(
        expected = listOf(SyncOperation.Download(SONG, revision = "r2")),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "a")),
            remote = listOf(remote(SONG, "r2")),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file edited on both sides is resolved rather than overwritten`() = assertEquals(
        expected = listOf(SyncOperation.Resolve(SONG, revision = "r2")),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "b")),
            remote = listOf(remote(SONG, "r2")),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    /** Both sides hold a file the other has never heard of, which is what connecting a second device looks like. */
    @Test
    fun `a file present on both sides with no index entry is resolved`() = assertEquals(
        expected = listOf(SyncOperation.Resolve(SONG, revision = "r1")),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "a")),
            remote = listOf(remote(SONG, "r1")),
            index = emptyMap(),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file deleted remotely and untouched locally is deleted locally`() = assertEquals(
        expected = listOf(SyncOperation.DeleteLocal(SONG)),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "a")),
            remote = emptyList(),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file deleted locally and untouched remotely is deleted remotely`() = assertEquals(
        expected = listOf(SyncOperation.DeleteRemote(SONG, revision = "r1")),
        actual = SyncPlanner.plan(
            local = emptyList(),
            remote = listOf(remote(SONG, "r1")),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    /** The input a library folder that went missing hands the planner, and what the engine's remote guard keys on. */
    @Test
    fun `every file the index knows becomes a remote deletion when the library folder is gone`() {
        val keys = (1..5).map { SyncKey(LibraryCollections.SONGS, "song_$it.cho") }
        assertEquals(
            expected = keys.map { SyncOperation.DeleteRemote(it, revision = "r1") },
            actual = SyncPlanner.plan(
                local = emptyList(),
                remote = keys.map { remote(it, "r1") },
                index = keys.associateWith { entry(hash = "a", revision = "r1") },
                referencing = CAMPFIRE_REFERENCING,
            ),
        )
    }

    /**
     * The rule that keeps work from disappearing: a song edited on the phone while it was deleted on the laptop
     * comes back, rather than the deletion winning and the edit being lost with nothing to show for it.
     */
    @Test
    fun `a file edited locally and deleted remotely is put back`() = assertEquals(
        expected = listOf(SyncOperation.Upload(SONG, expectedRevision = null)),
        actual = SyncPlanner.plan(
            local = listOf(local(SONG, "b")),
            remote = emptyList(),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file edited remotely and deleted locally is put back`() = assertEquals(
        expected = listOf(SyncOperation.Download(SONG, revision = "r2")),
        actual = SyncPlanner.plan(
            local = emptyList(),
            remote = listOf(remote(SONG, "r2")),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file gone from both sides is forgotten`() = assertEquals(
        expected = listOf(SyncOperation.Forget(SONG)),
        actual = SyncPlanner.plan(
            local = emptyList(),
            remote = emptyList(),
            index = mapOf(SONG to entry(hash = "a", revision = "r1")),
            referencing = CAMPFIRE_REFERENCING,
        ),
    )

    @Test
    fun `a file here whose deletion was already sent goes up again unless the folder has a newer version`() {
        val index = mapOf(SONG to entry(hash = "a", revision = "r1").copy(isDeletionSent = true))
        fun planWith(remote: List<RemoteFileState>) =
            SyncPlanner.plan(local = listOf(local(SONG, "a")), remote = remote, index = index, referencing = CAMPFIRE_REFERENCING)

        assertEquals(listOf<SyncOperation>(SyncOperation.Upload(SONG, expectedRevision = null)), planWith(emptyList()))
        assertEquals(listOf<SyncOperation>(SyncOperation.Upload(SONG, expectedRevision = "r1")), planWith(listOf(remote(SONG, "r1"))))
        assertEquals(listOf<SyncOperation>(SyncOperation.Download(SONG, revision = "r2")), planWith(listOf(remote(SONG, "r2"))))
    }

    /**
     * A song renamed back onto a name the index knows holding the same bytes, while another device deleted that name:
     * following both deletions would leave the song on no device, though nobody deleted it.
     */
    @Test
    fun `a file deleted remotely is put back when the same pass deletes its bytes remotely under another name`() {
        val renamed = SyncKey(LibraryCollections.SONGS, "Artist - Old title.cho")
        assertEquals(
            expected = listOf(
                SyncOperation.Upload(SONG, expectedRevision = null),
                SyncOperation.DeleteRemote(renamed, revision = "r2"),
            ),
            actual = SyncPlanner.plan(
                local = listOf(local(SONG, "a")),
                remote = listOf(remote(renamed, "r2")),
                index = mapOf(SONG to entry(hash = "a", revision = "r1"), renamed to entry(hash = "a", revision = "r2")),
                referencing = CAMPFIRE_REFERENCING,
            ),
        )
    }

    /**
     * A song renamed back onto a name whose download failed, the index still pairing that name with the song's bytes:
     * downloading over it while deleting the renamed file from the folder would leave the song on no device.
     */
    @Test
    fun `a file deleted remotely comes back down when the same pass downloads over its bytes under another name`() {
        val renamed = SyncKey(LibraryCollections.SONGS, "Artist - Old title.cho")
        assertEquals(
            expected = listOf(
                SyncOperation.Download(SONG, revision = "r3"),
                SyncOperation.Download(renamed, revision = "r2"),
            ),
            actual = SyncPlanner.plan(
                local = listOf(local(SONG, "a")),
                remote = listOf(remote(SONG, "r3"), remote(renamed, "r2")),
                index = mapOf(SONG to entry(hash = "a", revision = "r1"), renamed to entry(hash = "a", revision = "r2")),
                referencing = CAMPFIRE_REFERENCING,
            ),
        )
    }

    /**
     * A song renamed back onto a name another device renamed it away from: a listing older than the folder may show that
     * name still, so a twin found there is asked about before it is recorded in step.
     */
    @Test
    fun `a file met for the first time holding bytes the pass deletes remotely under another name is marked to be asked about`() {
        val renamed = SyncKey(LibraryCollections.SONGS, "Artist - Old title.cho")
        assertEquals(
            expected = listOf(
                SyncOperation.Resolve(SONG, revision = "r1", isTwinOfDeletion = true),
                SyncOperation.DeleteRemote(renamed, revision = "r2"),
            ),
            actual = SyncPlanner.plan(
                local = listOf(local(SONG, "a")),
                remote = listOf(remote(SONG, "r1"), remote(renamed, "r2")),
                index = mapOf(renamed to entry(hash = "a", revision = "r2")),
                referencing = CAMPFIRE_REFERENCING,
            ),
        )
    }

    /** Songs and setlists are separate folders, so the same name in each is two different files. */
    @Test
    fun `the same name in the two folders is two files`() {
        val songKey = SyncKey(LibraryCollections.SONGS, "Both.cho")
        val setlistKey = SyncKey(LibraryCollections.SETLISTS, "Both.cho")
        val operations = SyncPlanner.plan(
            local = listOf(LocalFileState(songKey, "a")),
            remote = listOf(RemoteFileState(setlistKey, "r1", contentHash = null)),
            index = emptyMap(),
            referencing = CAMPFIRE_REFERENCING,
        )
        assertEquals(expected = 2, actual = operations.size)
        assertTrue(operations.contains(SyncOperation.Upload(songKey, expectedRevision = null)))
        assertTrue(operations.contains(SyncOperation.Download(setlistKey, revision = "r1")))
    }

    @Test
    fun `an empty library on both sides has nothing to do`() = assertEquals(
        expected = emptyList(),
        actual = SyncPlanner.plan(local = emptyList(), remote = emptyList(), index = emptyMap(), referencing = CAMPFIRE_REFERENCING),
    )

    private companion object {
        val SONG = SyncKey(LibraryCollections.SONGS, "Artist - Title.cho")

        fun local(key: SyncKey, hash: String) = LocalFileState(key = key, hash = hash)

        fun remote(key: SyncKey, revision: String, contentHash: String? = null) =
            RemoteFileState(key = key, revision = revision, contentHash = contentHash)

        fun entry(hash: String, revision: String) = SyncIndexEntry(localHash = hash, remoteRevision = revision)
    }
}
