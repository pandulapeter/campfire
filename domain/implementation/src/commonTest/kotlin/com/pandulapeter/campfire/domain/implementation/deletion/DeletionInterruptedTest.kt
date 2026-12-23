/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.deletion

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.domain.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.domain.implementation.RecordingSharedLinksRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import com.pandulapeter.campfire.domain.implementation.setlists.DeleteSetlistUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.songs.DeleteSongUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.testSetlist
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A deletion is several writes - the record that brings the file back, the file, every setlist naming a song, the
 * preferences, the record again - and the process can be killed between any two of them. The dialog promised a copy, so
 * whatever it was killed before, the next launch must find the file in the library or its record, or both.
 */
class DeletionInterruptedTest {

    @Test
    fun `a song’s deletion killed before any of its writes leaves the song in the library or among the deleted ones`() = runTest {
        everyKill(delete = ::deleteSong) { disk, killedBefore ->
            assertTrue("a.cho" in disk.songs || disk.deletedSongs.any { it.text == "Words" }, "The song is gone, $killedBefore.")
        }
    }

    @Test
    fun `a setlist’s deletion killed before any of its writes leaves the setlist in the library or among the deleted ones`() = runTest {
        everyKill(delete = ::deleteSetlist) { disk, killedBefore ->
            assertTrue("gig.setlist.json" in disk.setlists || disk.deletedSetlists.any { it.entries.size == 2 }, "The setlist is gone, $killedBefore.")
        }
    }

    @Test
    fun `a deletion that is not killed keeps one record with the song’s place in every setlist`() = runTest {
        val disk = Disk(writesLeft = Int.MAX_VALUE)

        deleteSong(disk)

        assertEquals(emptySet(), disk.songs)
        assertEquals(setOf("gig.setlist.json", "other.setlist.json"), disk.deletedSongs.single().setlists.keys)
        assertEquals(2, disk.deletedSongs.single().overrides.transposition)
    }

    private suspend fun everyKill(delete: suspend (Disk) -> Unit, check: (disk: Disk, killedBefore: String) -> Unit) {
        val writeCount = Disk(writesLeft = Int.MAX_VALUE).also { delete(it) }.writes
        assertTrue(writeCount > 1)

        (0..writeCount).forEach { writesLeft ->
            val disk = Disk(writesLeft)
            try {
                delete(disk)
            } catch (_: ProcessKilled) {
                // What a kill leaves on disk is what the next launch reads.
            }
            check(disk, "killed before write ${writesLeft + 1} of $writeCount")
        }
    }

    private suspend fun deleteSong(disk: Disk) {
        DeleteSongUseCaseImpl(
            songRepository = object : SongRepositoryStub() {
                override suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit) {
                    onBeforeDeletion("Words")
                    disk.write { disk.songs -= fileName }
                }
            },
            recentlyDeletedRepository = disk.recentlyDeleted,
            setlistRepository = DiskSetlistRepository(disk),
            userPreferencesRepository = object : UserPreferencesRepositoryStub() {
                override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) = disk.write { disk.preferences = transform(disk.preferences) }
            },
            sharedLinksRepository = RecordingSharedLinksRepository(),
            logger = Logger.Standard,
        ).invoke("a.cho")
    }

    private suspend fun deleteSetlist(disk: Disk) {
        DeleteSetlistUseCaseImpl(
            recentlyDeletedRepository = disk.recentlyDeleted,
            setlistRepository = DiskSetlistRepository(disk),
            sharedLinksRepository = RecordingSharedLinksRepository(),
        ).invoke("gig.setlist.json")
    }

    /** Not an exception: nothing in the app catches the end of its process. */
    private class ProcessKilled : Error("The process was killed.")

    /** What is stored, which dies before the write after the first [writesLeft] and refuses everything from then on. */
    private class Disk(private var writesLeft: Int) {
        val songs = mutableSetOf("a.cho")
        val setlists = listOf("gig.setlist.json", "other.setlist.json")
            .associateWithTo(mutableMapOf()) { testSetlist(it, entries = listOf("a.cho", "b.cho")) }
        var preferences = TEST_PREFERENCES.copy(transpositions = mapOf("a.cho" to 2))
        val recentlyDeleted = FakeRecentlyDeletedRepository(onWrite = { write {} })
        val deletedSongs get() = recentlyDeleted.entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Song>().map { it.song }
        val deletedSetlists get() = recentlyDeleted.entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Setlist>().map { it.setlist }
        var writes = 0
            private set
        private var isDead = false

        fun write(change: () -> Unit) {
            if (isDead || writesLeft == 0) {
                isDead = true
                throw ProcessKilled()
            }
            writesLeft--
            writes++
            change()
        }
    }

    private class DiskSetlistRepository(private val disk: Disk) : SetlistRepositoryStub() {

        override suspend fun loadSetlistFileNamesNaming(songFileName: String) =
            disk.setlists.values.filter { setlist -> setlist.entries.any { it.songFileName == songFileName } }.map { it.fileName }

        override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist): Setlist? {
            val updated = transform(disk.setlists[fileName] ?: return null)
            disk.write { disk.setlists[fileName] = updated }
            return updated
        }

        override suspend fun deleteSetlist(fileName: String, onBeforeDeletion: suspend (Setlist) -> Unit) {
            onBeforeDeletion(disk.setlists.getValue(fileName))
            disk.write { disk.setlists -= fileName }
        }
    }
}
