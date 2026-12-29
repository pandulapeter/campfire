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
import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.images.SaveWithDraftImagesUseCase
import com.pandulapeter.campfire.domain.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.domain.implementation.ImageRepositoryStub
import com.pandulapeter.campfire.domain.implementation.RecordingSharedLinksRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import com.pandulapeter.campfire.domain.implementation.setlists.DeleteSetlistUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.setlists.RestoreSetlistUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.songs.DeleteSongUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.songs.RestoreSongUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import kotlin.test.assertFailsWith
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A deletion is several writes - the record that brings the file back, the file, every setlist naming a song, the
 * preferences - and the process can be killed between any two of them. The dialog promised a copy, so whatever it was
 * killed before, restoring what the next launch lists as deleted, if anything, must make the library what it was.
 */
class DeletionInterruptedTest {

    @Test
    fun `a song’s deletion killed before any of its writes is undone whole by a restore`() = runTest {
        everyKill(delete = ::deleteSong, restore = ::restoreSongs)
    }

    @Test
    fun `a setlist’s deletion killed before any of its writes is undone whole by a restore`() = runTest {
        everyKill(delete = ::deleteSetlist, restore = ::restoreSetlists)
    }

    @Test
    fun `a song and then its setlist deleted are undone whole by restoring them in either order`() = runTest {
        val restores = listOf<suspend (Disk) -> Unit>(::restoreSongs, ::restoreSetlists)
        listOf(restores, restores.reversed()).forEach { inOrder ->
            everyKill(delete = ::deleteSongAndSetlist) { disk -> inOrder.forEach { it(disk) } }
        }
    }

    @Test
    fun `a song’s restore killed before any of its writes is finished by another with its setlist still deleted`() = runTest {
        val writeCount = Disk(writesLeft = Int.MAX_VALUE).let { disk ->
            deleteSongAndSetlist(disk)
            val before = disk.writes
            restoreSongs(disk)
            disk.writes - before
        }
        assertTrue(writeCount > 1)

        (0..writeCount).forEach { writesLeft ->
            val disk = Disk(writesLeft = Int.MAX_VALUE)
            deleteSongAndSetlist(disk)
            disk.relaunch(writesLeft)
            try {
                restoreSongs(disk)
            } catch (_: ProcessKilled) {
                // The song is still listed, and restored again below.
            }
            disk.relaunch()
            restoreSongs(disk)
            restoreSetlists(disk)
            assertWhole(disk, "Killed before write ${writesLeft + 1} of $writeCount.")
        }
    }

    @Test
    fun `a deletion cancelled at any of its writes is undone whole by a restore`() = runTest {
        val deletions = listOf<Pair<suspend (Disk) -> Unit, suspend (Disk) -> Unit>>(::deleteSong to ::restoreSongs, ::deleteSetlist to ::restoreSetlists)
        deletions.forEach { (delete, restore) ->
            val writeCount = Disk(writesLeft = Int.MAX_VALUE).also { delete(it) }.writes
            (1..writeCount).forEach { write ->
                val disk = Disk(writesLeft = Int.MAX_VALUE)
                launch {
                    disk.onWrite = { if (disk.writes == write) cancel() }
                    delete(disk)
                }.join()
                disk.onWrite = {}
                restore(disk)
                assertWhole(disk, "Cancelled at write $write of $writeCount.")
            }
        }
    }

    @Test
    fun `a deletion that failed once the file was gone or where nothing can tell keeps its record`() = runTest {
        listOf(false, true).forEach { isFolderReadable ->
            val disk = Disk(writesLeft = Int.MAX_VALUE)
            disk.isFolderReadable = isFolderReadable
            disk.onWrite = { if (disk.songs.isEmpty()) error("The list could not follow.") }
            assertFailsWith<IllegalStateException> { deleteSong(disk) }
            disk.onWrite = {}
            assertEquals(1, disk.deleted.size)
        }
    }

    private suspend fun everyKill(delete: suspend (Disk) -> Unit, restore: suspend (Disk) -> Unit) {
        val writeCount = Disk(writesLeft = Int.MAX_VALUE).also { delete(it) }.writes
        assertTrue(writeCount > 1)

        (0..writeCount).forEach { writesLeft ->
            val disk = Disk(writesLeft)
            try {
                delete(disk)
            } catch (_: ProcessKilled) {
                // What a kill leaves on disk is what the next launch reads.
            }
            disk.relaunch()
            restore(disk)
            assertWhole(disk, "Killed before write ${writesLeft + 1} of $writeCount.")
        }
    }

    private fun assertWhole(disk: Disk, killedBefore: String) {
        val original = Disk(writesLeft = 0)
        assertEquals(original.songs, disk.songs, killedBefore)
        assertEquals(original.setlists, disk.setlists, killedBefore)
        assertEquals(original.unsavedTexts, disk.unsavedTexts, killedBefore)
        assertEquals(original.preferences, disk.preferences, killedBefore)
        assertEquals(emptyList(), disk.deleted, killedBefore)
    }

    private suspend fun deleteSongAndSetlist(disk: Disk) {
        deleteSong(disk)
        deleteSetlist(disk)
    }

    private suspend fun restoreSongs(disk: Disk) = disk.deleted.filterIsInstance<RecentlyDeleted.Song>().forEach { restoreSong(disk, it) }

    private suspend fun restoreSetlists(disk: Disk) = disk.deleted.filterIsInstance<RecentlyDeleted.Setlist>()
        .forEach { RestoreSetlistUseCaseImpl(disk.recentlyDeleted, DiskSetlistRepository(disk)).invoke(it) }

    private suspend fun deleteSong(disk: Disk) {
        DeleteSongUseCaseImpl(
            songRepository = object : SongRepositoryStub() {
                override suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit) {
                    onBeforeDeletion("Words")
                    disk.write { disk.songs -= fileName }
                    // As the repository's own step does, which finishes whatever happens and then says it was cancelled.
                    currentCoroutineContext().ensureActive()
                }

                override suspend fun loadSongFileSizes() = if (disk.isFolderReadable) disk.songs.associateWith { 1L } else error("Not readable now.")
            },
            recentlyDeletedRepository = disk.recentlyDeleted,
            setlistRepository = DiskSetlistRepository(disk),
            userPreferencesRepository = DiskUserPreferencesRepository(disk),
            sharedLinksRepository = RecordingSharedLinksRepository(),
            logger = Logger.Standard,
        ).invoke("a.cho") { disk.unsavedTexts.toList() }
        disk.write { disk.unsavedTexts.clear() }
    }

    private suspend fun restoreSong(disk: Disk, deleted: RecentlyDeleted.Song) {
        val isWhole = RestoreSongUseCaseImpl(
            recentlyDeletedRepository = disk.recentlyDeleted,
            imageRepository = object : ImageRepositoryStub() {
                override suspend fun releaseDeletedFiles() = Unit

                override suspend fun holdTakenBackFiles(names: Set<String>) = Unit
            },
            songRepository = object : SongRepositoryStub() {
                override suspend fun confirmRestored(fileName: String, text: String) = fileName in disk.songs

                override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song {
                    disk.write { disk.songs += fileName }
                    return testSong(fileName)
                }

                override suspend fun adoptImported(songs: Collection<Song>) = Unit
            },
            setlistRepository = DiskSetlistRepository(disk),
            userPreferencesRepository = DiskUserPreferencesRepository(disk),
            saveWithDraftImages = object : SaveWithDraftImagesUseCase {
                override suspend fun <T> invoke(text: String, save: suspend (text: String) -> T) = save(text)
            },
            logger = Logger.Standard,
        ).invoke(deleted, takeUnsavedTexts = { texts -> disk.write { disk.unsavedTexts += texts } })
        assertTrue(isWhole)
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
        val unsavedTexts = mutableSetOf(EditorDraft(fileName = "a.cho", text = "Typed"))
        var preferences = TEST_PREFERENCES.copy(transpositions = mapOf("a.cho" to 2))
        val recentlyDeleted = FakeRecentlyDeletedRepository(onWrite = { write {} })
        val deleted get() = recentlyDeleted.entries.value.orEmpty()
        var writes = 0
            private set
        private var isDead = false
        var onWrite: () -> Unit = {}
        var isFolderReadable = true

        fun relaunch(writesLeft: Int = Int.MAX_VALUE) {
            isDead = false
            this.writesLeft = writesLeft
        }

        fun write(change: () -> Unit) {
            if (isDead || writesLeft == 0) {
                isDead = true
                throw ProcessKilled()
            }
            writesLeft--
            writes++
            change()
            onWrite()
        }
    }

    private class DiskSetlistRepository(private val disk: Disk) : SetlistRepositoryStub() {

        override suspend fun loadSetlistsNaming(songFileName: String) =
            disk.setlists.values.filter { setlist -> setlist.entries.any { it.songFileName == songFileName } }

        override suspend fun loadSetlistFileSizes() = disk.setlists.mapValues { 1L }

        override suspend fun loadSetlistDocument(fileName: String) = fileName.takeIf { it in disk.setlists }

        override suspend fun confirmRestored(fileName: String, document: String) = fileName in disk.setlists

        override suspend fun parseSetlist(document: String) = ParsedSetlist(disk.setlists.getValue(document), isDated = true)

        override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean): Setlist {
            val name = if (setlist.fileName in disk.setlists) "gig_2.setlist.json" else setlist.fileName
            return setlist.copy(fileName = name).also { disk.write { disk.setlists[name] = it } }
        }

        override suspend fun adoptImported(setlists: Collection<Setlist>) = Unit

        override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist): Setlist? {
            val updated = transform(disk.setlists[fileName] ?: return null)
            disk.write { disk.setlists[fileName] = updated }
            return updated
        }

        override suspend fun deleteSetlist(fileName: String, onBeforeDeletion: suspend (Setlist) -> Unit) {
            onBeforeDeletion(disk.setlists.getValue(fileName))
            disk.write { disk.setlists -= fileName }
            currentCoroutineContext().ensureActive()
        }
    }

    private class DiskUserPreferencesRepository(private val disk: Disk) : UserPreferencesRepositoryStub() {

        override suspend fun loadUserPreferencesIfNeeded() = disk.preferences

        override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) = disk.write { disk.preferences = transform(disk.preferences) }
    }
}
