/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.song.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibrarySyncObserverTest {

    private val songRepository = RecordingSongRepository()
    private val setlistRepository = RecordingSetlistRepository()
    private val styleRepository = RecordingStyleRepository()
    private val songNotesRepository = RecordingSongNotesRepository()
    private val imageRepository = RecordingImageRepository()
    private val observer = LibrarySyncObserver(songRepository, setlistRepository, styleRepository, songNotesRepository, imageRepository)

    @Test
    fun `a refresh hands each repository the names of its own files`() = runTest {
        observer.refresh(
            setOf(
                SyncKey(kind = LibraryCollections.SONGS, name = "a.cho"),
                SyncKey(kind = LibraryCollections.SETLISTS, name = "b.setlist.json"),
                SyncKey(kind = LibraryCollections.STYLES, name = "c.style"),
                SyncKey(kind = LibraryCollections.NOTES, name = "d.notes.json"),
            ),
        )

        assertEquals(listOf("a.cho"), songRepository.refreshed)
        assertEquals(listOf("b.setlist.json"), setlistRepository.refreshed)
        assertEquals(listOf("c.style"), styleRepository.refreshed)
        assertEquals(listOf("d.notes.json"), songNotesRepository.refreshed)
        assertEquals(0, imageRepository.changeCount)
    }

    @Test
    fun `a refresh with a library file tells the pictures`() = runTest {
        observer.refresh(setOf(SyncKey(kind = LibraryCollections.FILES, name = "0123456789abcdef.png")))

        assertEquals(emptyList(), songRepository.refreshed)
        assertEquals(1, imageRepository.changeCount)
    }

    @Test
    fun `a refresh with a picture of the private notes tells the pictures`() = runTest {
        observer.refresh(setOf(SyncKey(kind = LibraryCollections.NOTE_PICTURES, name = "0123456789abcdef".repeat(4) + ".png")))

        assertEquals(1, imageRepository.changeCount)
    }

    @Test
    fun `a run holds back the pruning of both kinds of pictures and the folding of notes`() = runTest {
        val during = observer.duringRun { imageRepository.pruningHolds to songNotesRepository.upkeepHolds }

        assertEquals(1 to 1, during)
        assertEquals(0 to 0, imageRepository.pruningHolds to songNotesRepository.upkeepHolds)
    }

    @Test
    fun `a run stopped while the notes are read before it still begins and hears of it`() = runTest {
        val isRead = CompletableDeferred<Unit>()
        val stopped = LibrarySyncObserver(songRepository, setlistRepository, styleRepository, RecordingSongNotesRepository { isRead.await() }, imageRepository)
        var hasHeard = false
        val run = launch {
            stopped.duringRun {
                try {
                    awaitCancellation()
                } catch (exception: CancellationException) {
                    hasHeard = true
                    throw exception
                }
            }
        }
        runCurrent()
        run.cancel()
        isRead.complete(Unit)
        run.join()

        assertTrue(hasHeard)
    }

    @Test
    fun `a rescan reads every part of the library again`() = runTest {
        observer.rescan()

        assertEquals(1, songRepository.rescanCount)
        assertEquals(1, setlistRepository.rescanCount)
        assertEquals(1, styleRepository.rescanCount)
        assertEquals(1, songNotesRepository.rescanCount)
        assertEquals(1, imageRepository.changeCount)
    }

    @Test
    fun `the first read is waited for only while the songs are still loading`() = runTest {
        var loads = 0
        val loading = MutableStateFlow<DataState<List<Song>>>(DataState.Loading(emptyList()))
        LibrarySyncObserver(RecordingSongRepository(songs = loading, onLoadIfNeeded = { loads++ }), setlistRepository, styleRepository, songNotesRepository, imageRepository)
            .awaitFirstRead()
        observer.awaitFirstRead()

        assertEquals(1, loads)
    }
}
