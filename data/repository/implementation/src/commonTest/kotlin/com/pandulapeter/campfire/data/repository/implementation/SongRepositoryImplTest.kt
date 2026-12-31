/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.data.repository.implementation.base.RecordingLogger
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The guard that keeps an edit built on an old copy of a song from being written over a newer file: the only thing
 * standing between a tag toggled on an open song and the version a sync run has just brought in.
 */
class SongRepositoryImplTest {

    @Test
    fun `a song is confirmed as restored only while its file holds the text`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "restored"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        assertFalse(repository.confirmRestored(FILE_NAME, text = "another"))
        assertFalse(repository.confirmRestored("gone.cho", text = "restored"))
        assertEquals(emptyList(), localSource.created)

        assertTrue(repository.confirmRestored(FILE_NAME, text = "restored"))
        assertEquals(listOf(FILE_NAME), localSource.created)
    }

    @Test
    fun `a guarded save over a file that changed underneath it writes nothing`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "synced"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        val isWritten = repository.saveSong(SongContent(FILE_NAME, "opened with a tag"), expectedText = "opened")

        assertFalse(isWritten)
        assertEquals("synced", localSource.files[FILE_NAME])
    }

    @Test
    fun `a refused save drops the cached text so that the next read reaches the file`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "opened"))
        val songContentRepository = SongContentRepositoryImpl(localSource, Logger.Standard)
        val repository = SongRepositoryImpl(localSource, songContentRepository, LibraryFileLock(), LibraryChanges(), Logger.Standard)
        songContentRepository.loadSongContent(FILE_NAME)
        localSource.files[FILE_NAME] = "synced"
        val invalidations = mutableListOf<Long>()
        backgroundScope.launch(Dispatchers.Unconfined) { songContentRepository.invalidations.collect { invalidations += it } }

        repository.saveSong(SongContent(FILE_NAME, "opened with a tag"), expectedText = "opened")

        assertEquals("synced", songContentRepository.loadSongContent(FILE_NAME)?.text)
        assertEquals(2, invalidations.size)
    }

    @Test
    fun `a guarded save over the text it was built on is written`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "opened"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        val isWritten = repository.saveSong(SongContent(FILE_NAME, "opened with a tag"), expectedText = "opened")

        assertTrue(isWritten)
        assertEquals("opened with a tag", localSource.files[FILE_NAME])
    }

    @Test
    fun `a save of the editor over a song changed elsewhere keeps that version as a copy written first`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "synced"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()

        val copyName = repository.saveEditedSong(SongContent(FILE_NAME, "typed"), startingTextHash = songTextHash("opened"))

        val expectedCopy = conflictCopyName(FILE_NAME, 2)
        assertEquals(expectedCopy, copyName)
        assertEquals(mapOf(FILE_NAME to "typed", expectedCopy to "synced"), localSource.files.toMap())
        assertEquals(listOf("write $expectedCopy", "write $FILE_NAME"), localSource.events)
        assertEquals(setOf("typed", "synced"), repository.songs.first().data?.map { it.title }?.toSet())

        // The text just written is what typing starts from now.
        assertNull(repository.saveEditedSong(SongContent(FILE_NAME, "typed more"), startingTextHash = songTextHash("typed")))
        assertEquals(setOf(FILE_NAME, expectedCopy), localSource.files.keys.toSet())
    }

    @Test
    fun `a save of the editor that nothing says the start of keeps what the file held as a copy`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "synced"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        assertEquals(conflictCopyName(FILE_NAME, 2), repository.saveEditedSong(SongContent(FILE_NAME, "shown"), startingTextHash = null))

        assertEquals(mapOf(FILE_NAME to "shown", conflictCopyName(FILE_NAME, 2) to "synced"), localSource.files.toMap())
    }

    @Test
    fun `a save of the editor keeps no copy where nothing is lost`() = runTest {
        val unchanged = listOf(
            "opened" to songTextHash("opened"),
            "op\r\nened" to songTextHash("op\nened"),
            "typed" to songTextHash("opened"),
            "typed" to null,
            null to songTextHash("opened"),
        )
        unchanged.forEach { (held, startingTextHash) ->
            val localSource = FakeSongLocalSource(held?.let { mapOf(FILE_NAME to it) }.orEmpty())
            val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

            assertNull(repository.saveEditedSong(SongContent(FILE_NAME, "typed"), startingTextHash))

            assertEquals(mapOf(FILE_NAME to "typed"), localSource.files.toMap(), "Over $held")
        }
    }

    @Test
    fun `a save of the editor writes nothing over a version it cannot keep and leaves no copy where it fails itself`() = runTest {
        listOf(FILE_NAME, conflictCopyName(FILE_NAME, 2)).forEach { unwritable ->
            val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "synced")).apply { unwritableFileNames += unwritable }
            val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

            assertFailsWith<IllegalStateException> { repository.saveEditedSong(SongContent(FILE_NAME, "typed"), startingTextHash = songTextHash("opened")) }

            assertEquals(mapOf(FILE_NAME to "synced"), localSource.files.toMap(), unwritable)
        }
    }

    @Test
    fun `two songs created at once get a name each`() = runTest {
        val localSource = FakeSongLocalSource(emptyMap())
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        val created = listOf(
            async { repository.createSong("song", "", "a") },
            async { repository.createSong("song", "", "b") },
        ).awaitAll()

        assertEquals(listOf("song.cho", "song_2.cho"), created.map { it.fileName })
        assertEquals(mapOf("song.cho" to "a", "song_2.cho" to "b"), localSource.files)
        assertEquals(listOf("song.cho", "song_2.cho"), repository.songs.first().data?.map { it.fileName }?.sorted())
    }

    @Test
    fun `a created song whose name the list already holds is listed once`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "old"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        localSource.files.remove(FILE_NAME)

        repository.createSong("song", "", "new")

        assertEquals(listOf(FILE_NAME), repository.songs.first().data?.map { it.fileName })
    }

    @Test
    fun `a deletion whose caller is cancelled after the file went is gone from the list too`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "text"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        val gate = CompletableDeferred<Unit>().also { localSource.afterWriteGate = it }

        val job = launch { repository.deleteSong(FILE_NAME) {} }
        runCurrent()
        job.cancel()
        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(FILE_NAME !in localSource.files)
        assertEquals(emptyList(), repository.loadSongsIfNeeded()?.map { it.fileName })
    }

    @Test
    fun `deleting every song goes past a file that fails and keeps only that one listed`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b", "c.cho" to "c"))
        localSource.undeletableFileName = "b.cho"
        val logger = RecordingLogger()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), logger)
        repository.loadSongsIfNeeded()

        val failure = runCatching { repository.deleteAllSongs() }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(1, logger.lines.count { "\"b.cho\"" in it })
        assertEquals(setOf("b.cho"), localSource.files.keys)
        assertEquals(listOf("b.cho"), repository.loadSongsIfNeeded()?.map { it.fileName })
    }

    @Test
    fun `a guarded save cancelled after it wrote updates the list`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "opened"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        val gate = CompletableDeferred<Unit>().also { localSource.afterWriteGate = it }

        val job = launch { repository.saveSong(SongContent(FILE_NAME, "retitled"), expectedText = "opened") }
        runCurrent()
        job.cancel()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("retitled", localSource.files[FILE_NAME])
        assertEquals(listOf("retitled"), repository.loadSongsIfNeeded()?.map { it.title })
    }

    @Test
    fun `a save made while a refresh reads is not undone by it`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "old", "b.cho" to "b"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        val gate = CompletableDeferred<Unit>().also { localSource.loadGates["b.cho"] = it }

        val refresh = launch { repository.refresh(setOf("a.cho", "b.cho")) }
        runCurrent()
        localSource.loadGates.clear()
        val save = launch { repository.saveSong(SongContent("a.cho", "new"), expectedText = "old") }
        runCurrent()
        gate.complete(Unit)
        refresh.join()
        save.join()

        assertEquals("new", repository.loadSongsIfNeeded()?.first { it.fileName == "a.cho" }?.title)
    }

    @Test
    fun `a deletion made while a refresh reads is not undone by it`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        val gate = CompletableDeferred<Unit>().also { localSource.loadGates["b.cho"] = it }

        val refresh = launch { repository.refresh(setOf("a.cho", "b.cho")) }
        runCurrent()
        val deletion = launch { repository.deleteSong("a.cho") {} }
        runCurrent()
        gate.complete(Unit)
        refresh.join()
        deletion.join()

        assertEquals(listOf("b.cho"), repository.loadSongsIfNeeded()?.map { it.fileName })
    }

    @Test
    fun `a save waits for the library lock that a sync run holds`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "original"))
        val lock = LibraryFileLock()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), lock, LibraryChanges(), Logger.Standard)
        val release = CompletableDeferred<Unit>()
        launch { lock.withLock { release.await() } }
        runCurrent()

        val write = launch { repository.saveSong(SongContent(FILE_NAME, "saved"), expectedText = "original") }
        runCurrent()

        assertEquals("original", localSource.files[FILE_NAME])
        release.complete(Unit)
        write.join()
        assertEquals("saved", localSource.files[FILE_NAME])
    }

    @Test
    fun `a deletion waits for the library lock that a sync run holds`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "original"))
        val lock = LibraryFileLock()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), lock, LibraryChanges(), Logger.Standard)
        val release = CompletableDeferred<Unit>()
        launch { lock.withLock { release.await() } }
        runCurrent()

        val deletion = launch { repository.deleteSong(FILE_NAME) {} }
        runCurrent()

        assertTrue(FILE_NAME in localSource.files)
        release.complete(Unit)
        deletion.join()
        assertTrue(FILE_NAME !in localSource.files)
    }

    @Test
    fun `a deletion hands over the text a sync run wrote while it waited`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "original"))
        val lock = LibraryFileLock()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), lock, LibraryChanges(), Logger.Standard)
        val release = CompletableDeferred<Unit>()
        launch {
            lock.withLock {
                release.await()
                localSource.files[FILE_NAME] = "synced"
            }
        }
        runCurrent()

        var text: String? = null
        val deletion = launch { repository.deleteSong(FILE_NAME) { text = it } }
        runCurrent()
        release.complete(Unit)
        deletion.join()

        assertEquals("synced", text)
        assertTrue(FILE_NAME !in localSource.files)
    }

    @Test
    fun `a song whose file cannot be read is deleted all the same and hands over no text`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "text")).apply { unreadableFileName = FILE_NAME }
        val logger = RecordingLogger()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), logger)
        repository.loadSongsIfNeeded()
        val announced = mutableListOf<String>()

        repository.deleteSong(FILE_NAME) { announced += it }

        assertTrue(FILE_NAME !in localSource.files)
        assertEquals(emptyList(), repository.loadSongsIfNeeded())
        assertEquals(emptyList(), announced)
        assertEquals(1, logger.lines.count { FILE_NAME in it })
    }

    @Test
    fun `a deletion waits for what is kept of the text before the file goes`() = runTest {
        val localSource = FakeSongLocalSource(mapOf(FILE_NAME to "text"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val gate = CompletableDeferred<Unit>()

        val deletion = launch { repository.deleteSong(FILE_NAME) { gate.await() } }
        runCurrent()
        val isFileThereMeanwhile = FILE_NAME in localSource.files
        gate.complete(Unit)
        deletion.join()

        assertTrue(isFileThereMeanwhile)
        assertTrue(FILE_NAME !in localSource.files)
    }

    @Test
    fun `a renamed song is listed under its old name until the rename finishes and then under its new name alone`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val song = repository.loadSongsIfNeeded()!!.single()

        val copy = repository.copySongToItsName(song)

        assertEquals("new.cho", copy?.song?.fileName)
        assertEquals(setOf("old.cho", "new.cho"), localSource.files.keys)
        assertEquals(listOf("old.cho"), repository.songs.first().data?.map { it.fileName })

        repository.finishSongRename(fileName = "old.cho", copy = copy!!, shouldKeepOldFile = false)

        assertEquals(setOf("new.cho"), localSource.files.keys)
        assertEquals(listOf("new.cho"), repository.songs.first().data?.map { it.fileName })
    }

    @Test
    fun `a rename that keeps the old file lists both`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!

        repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = true)

        assertEquals(setOf("old.cho", "new.cho"), localSource.files.keys)
        assertEquals(setOf("old.cho", "new.cho"), repository.songs.first().data?.map { it.fileName }?.toSet())
    }

    @Test
    fun `a rename whose old file cannot be deleted throws and lists both`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        localSource.undeletableFileName = "old.cho"
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!

        assertFailsWith<IllegalStateException> { repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = false) }

        assertEquals(setOf("old.cho", "new.cho"), repository.songs.first().data?.map { it.fileName }?.toSet())
    }

    @Test
    fun `an edit reaching the old file before the rename finishes follows it under the new name`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val songContentRepository = SongContentRepositoryImpl(localSource, Logger.Standard)
        val repository = SongRepositoryImpl(localSource, songContentRepository, LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!
        songContentRepository.loadSongContent("new.cho")
        localSource.files["old.cho"] = "edited on another device"

        repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = false)

        assertEquals(mapOf("new.cho" to "edited on another device"), localSource.files.toMap())
        assertEquals("edited on another device", repository.songs.first().data?.single()?.title)
        assertEquals("edited on another device", songContentRepository.loadSongContent("new.cho")?.text)
    }

    @Test
    fun `a rename keeps both files where each was changed before it finished`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!
        localSource.files["old.cho"] = "one edit"
        localSource.files["new.cho"] = "another edit"

        repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = false)

        assertEquals(mapOf("old.cho" to "one edit", "new.cho" to "another edit"), localSource.files.toMap())
        assertEquals(setOf("old.cho", "new.cho"), repository.songs.first().data?.map { it.fileName }?.toSet())
    }

    @Test
    fun `a rename whose new file alone was changed before it finished leaves no copy under the old name`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!
        localSource.files["new.cho"] = "edited on another device"

        repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = false)

        assertEquals(mapOf("new.cho" to "edited on another device"), localSource.files.toMap())
        assertEquals(listOf("edited on another device"), repository.songs.first().data?.map { it.title })
    }

    @Test
    fun `a rename whose new file is gone before it finished keeps the old one`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!
        localSource.files.remove("new.cho")

        repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = false)

        assertEquals(mapOf("old.cho" to "text"), localSource.files.toMap())
    }

    @Test
    fun `a rename keeps an old file it cannot read or whose edit it cannot write`() = runTest {
        listOf<Pair<Boolean, (FakeSongLocalSource) -> Unit>>(
            false to { it.unreadableFileName = "old.cho" },
            true to { it.unwritableFileNames += "new.cho" },
        ).forEach { (isThrown, breakStorage) ->
            val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
            localSource.renames["old.cho"] = "new.cho"
            val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
            val copy = repository.copySongToItsName(repository.loadSongsIfNeeded()!!.single())!!
            localSource.files["old.cho"] = "edited"
            breakStorage(localSource)

            val result = runCatching { repository.finishSongRename(fileName = "old.cho", copy = copy, shouldKeepOldFile = false) }

            assertEquals(isThrown, result.isFailure)
            assertEquals("edited", localSource.files["old.cho"])
            assertEquals(setOf("old.cho", "new.cho"), repository.songs.first().data?.map { it.fileName }?.toSet())
        }
    }

    @Test
    fun `a rename that changes only the case deletes nothing and lists the new spelling alone`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("Song.cho" to "text"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        // What the storage leaves after moving the file whole, as a case-insensitive file system holds it.
        localSource.files["song.cho"] = localSource.files.remove("Song.cho")!!
        localSource.undeletableFileName = "Song.cho"

        repository.finishSongRename(fileName = "Song.cho", copy = SongCopy(localSource.song("song.cho"), text = "text"), shouldKeepOldFile = false)

        assertEquals(listOf("song.cho"), repository.songs.first().data?.map { it.fileName })
    }

    @Test
    fun `a rename drops the cached text of the old name`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("old.cho" to "text"))
        localSource.renames["old.cho"] = "new.cho"
        val songContentRepository = SongContentRepositoryImpl(localSource, Logger.Standard)
        val repository = SongRepositoryImpl(localSource, songContentRepository, LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val song = repository.loadSongsIfNeeded()!!.single()
        songContentRepository.loadSongContent("old.cho")

        repository.finishSongRename(fileName = "old.cho", copy = repository.copySongToItsName(song)!!, shouldKeepOldFile = false)

        assertEquals(null, songContentRepository.loadSongContent("old.cho"))
    }

    @Test
    fun `a song the local source does not copy leaves the list as it was`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        val before = repository.loadSongsIfNeeded()

        assertNull(repository.copySongToItsName(before!!.first()))
        assertEquals(before, repository.songs.first().data)
    }

    @Test
    fun `a refresh lists the named files as they are now and leaves the others alone`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b", "c.cho" to "c"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        localSource.files["a.cho"] = "a, edited elsewhere"
        localSource.files.remove("b.cho")
        localSource.files["c.cho"] = "c, not named"
        localSource.files["d.cho"] = "d"

        repository.refresh(setOf("a.cho", "b.cho", "d.cho"))

        assertEquals(
            listOf("a, edited elsewhere", "c", "d"),
            repository.songs.first().data?.map { it.title }?.sorted(),
        )
    }

    @Test
    fun `a refresh under another Unicode form of a listed name lists the song once`() = runTest {
        // Escaped, so that no editor or formatter folds the two forms into one.
        val composed = "\u043c\u0456\u0439.cho"
        val decomposed = "\u043c\u0456\u0438\u0306.cho"
        val localSource = FakeSongLocalSource(mapOf(composed to "a")).apply { listedNameOf = { if (it == decomposed) composed else it } }
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()

        repository.refresh(setOf(decomposed))
        assertEquals(listOf(composed), repository.songs.first().data?.map { it.fileName })

        repository.refresh(setOf(composed, decomposed))
        assertEquals(listOf(composed), repository.songs.first().data?.map { it.fileName })
    }

    @Test
    fun `a refresh before the list was read reads the whole library`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        repository.refresh(setOf("a.cho"))

        assertEquals(listOf("a.cho", "b.cho"), repository.songs.first().data?.map { it.fileName }?.sorted())
    }

    @Test
    fun `songs adopted before the list was read read the whole library`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "imported.cho" to "imported"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        repository.adoptImported(listOf(localSource.song("imported.cho")))

        assertEquals(listOf("a.cho", "imported.cho"), repository.songs.first().data?.map { it.fileName }?.sorted())
    }

    @Test
    fun `an edit of several songs writes the files it changes and names the ones it could not read`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b", "c.cho" to "c"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)

        val result = repository.editSongs(listOf("a.cho", "b.cho", "gone.cho")) { text -> if (text == "b") text else "$text, tagged" }

        assertEquals(setOf("a.cho"), result.changedFileNames)
        assertEquals(listOf("gone.cho"), result.failedFileNames)
        assertEquals(mapOf("a.cho" to "a, tagged", "b.cho" to "b", "c.cho" to "c"), localSource.files.toMap())
    }

    @Test
    fun `an edit of several songs announces the library change once`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b"))
        val libraryChanges = LibraryChanges()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), libraryChanges, Logger.Standard)
        var announcements = 0
        backgroundScope.launch(Dispatchers.Unconfined) { libraryChanges.changes.collect { announcements++ } }

        repository.editSongs(listOf("a.cho", "b.cho")) { "$it, tagged" }

        assertEquals(1, announcements)
    }

    @Test
    fun `an edit that changes nothing announces nothing`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a"))
        val libraryChanges = LibraryChanges()
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), libraryChanges, Logger.Standard)
        var announcements = 0
        backgroundScope.launch(Dispatchers.Unconfined) { libraryChanges.changes.collect { announcements++ } }

        val result = repository.editSongs(listOf("a.cho")) { it }

        assertEquals(0, announcements)
        assertTrue(result.changedFileNames.isEmpty())
    }

    @Test
    fun `a deletion made while an edit of several songs runs is not undone by it`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b", "c.cho" to "c"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        val first = CompletableDeferred<Unit>().also { localSource.readGate = it }

        val edit = launch { repository.editSongs(listOf("a.cho", "b.cho", "c.cho")) { "$it, tagged" } }
        runCurrent()
        val second = CompletableDeferred<Unit>().also { localSource.readGate = it }
        first.complete(Unit)
        runCurrent()
        // a.cho is written and the edit holds the lock on b.cho's read, so the deletion waits for the lock and is next.
        val deletion = launch { repository.deleteSong("a.cho") {} }
        runCurrent()
        localSource.readGate = null
        second.complete(Unit)
        edit.join()
        deletion.join()

        assertEquals(listOf("b.cho", "c.cho"), repository.loadSongsIfNeeded()?.map { it.fileName }?.sorted())
    }

    @Test
    fun `a save made while an edit of several songs runs is not undone by it`() = runTest {
        val localSource = FakeSongLocalSource(mapOf("a.cho" to "a", "b.cho" to "b", "c.cho" to "c"))
        val repository = SongRepositoryImpl(localSource, SongContentRepositoryImpl(localSource, Logger.Standard), LibraryFileLock(), LibraryChanges(), Logger.Standard)
        repository.loadSongsIfNeeded()
        val first = CompletableDeferred<Unit>().also { localSource.readGate = it }

        val edit = launch { repository.editSongs(listOf("a.cho", "b.cho", "c.cho")) { "$it, tagged" } }
        runCurrent()
        val second = CompletableDeferred<Unit>().also { localSource.readGate = it }
        first.complete(Unit)
        runCurrent()
        val save = launch { repository.saveSong(SongContent("a.cho", "retitled"), expectedText = "a, tagged") }
        runCurrent()
        localSource.readGate = null
        second.complete(Unit)
        edit.join()
        save.join()

        assertEquals("retitled", repository.loadSongsIfNeeded()?.first { it.fileName == "a.cho" }?.title)
    }

    private companion object {
        const val FILE_NAME = "song.cho"
    }
}
