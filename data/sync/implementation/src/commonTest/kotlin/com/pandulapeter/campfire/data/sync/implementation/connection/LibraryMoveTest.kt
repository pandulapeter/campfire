/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.connection

import com.pandulapeter.campfire.data.model.sync.LibraryMovedNotice
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncIndexLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.RecordingLogger
import com.pandulapeter.campfire.data.sync.implementation.SyncRepositoryImpl
import com.pandulapeter.campfire.data.sync.implementation.TEST_ACCOUNT
import com.pandulapeter.campfire.data.sync.implementation.awaitOutcome
import com.pandulapeter.campfire.data.sync.implementation.syncRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The note a device leaves in the folder as it disconnects to move the library to another service, and the notice the
 * devices still syncing with that folder show for it, driven through the repository over the same fakes a run uses.
 */
class LibraryMoveTest {

    @Test
    fun `a move leaves the note in the folder and still disconnects`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource(index = "{}")
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}

        assertTrue(repository.disconnect(isMoving = true))

        val note = assertNotNull(LibraryMovedNote.decode(assertNotNull(provider.documents[LibraryMovedNote.FILE_NAME]).first))
        assertTrue(note.id.isNotEmpty())
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertFalse(provider.connected)
        assertNull(stateLocalSource.index)
    }

    @Test
    fun `a move writes its note over one an earlier move left`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { documents[LibraryMovedNote.FILE_NAME] = note("earlier") to "r9" }
        val repository = syncRepository(provider = provider)
        repository.restore {}

        assertTrue(repository.disconnect(isMoving = true))

        assertTrue(LibraryMovedNote.decode(assertNotNull(provider.documents[LibraryMovedNote.FILE_NAME]).first)?.id != "earlier")
    }

    @Test
    fun `a plain disconnect leaves nothing in the folder`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}

        assertTrue(repository.disconnect())

        assertTrue(provider.documents.isEmpty())
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertFalse(stateLocalSource.isArrivingFromMove)
    }

    @Test
    fun `a move whose note cannot be written still disconnects and says so`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onUploadDocument = { throw SyncNetworkException("offline") } }
        val repository = syncRepository(provider = provider)
        repository.restore {}

        assertFalse(repository.disconnect(isMoving = true))

        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertFalse(provider.connected)
    }

    @Test
    fun `a move whose note never answers gives up on it and still disconnects`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { onUploadDocument = { awaitCancellation() } }
        val repository = syncRepository(provider = provider)
        repository.restore {}

        assertFalse(repository.disconnect(isMoving = true))

        assertEquals(SyncState.Disconnected, repository.syncState.value)
    }

    @Test
    fun `a run asked for while a move writes its note never reads it as another device’s`() = runTest {
        val noteWritten = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val logger = RecordingLogger()
        val repository = syncRepository(provider = provider, logger = logger)
        repository.restore {}
        repository.run()
        val listed = provider.listCount
        // Held after the write, before the upload answers: the note is in the folder while the move still waits for it.
        provider.onDocumentWritten = { name ->
            if (name == LibraryMovedNote.FILE_NAME) {
                noteWritten.complete(Unit)
                proceed.await()
            }
        }

        val disconnect = async { repository.disconnect(isMoving = true) }
        noteWritten.await()
        repository.synchronize(SyncDeletionPolicy.ASK)
        runCurrent()
        proceed.complete(Unit)

        assertTrue(disconnect.await())
        assertEquals(SyncState.Disconnected, repository.syncState.value)
        assertEquals(listed, provider.listCount)
        assertTrue(logger.lines.none { "another device moved this library" in it })
    }

    @Test
    fun `a move whose caller is cancelled while its note is being written still disconnects`() = runTest {
        val noteWritten = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}
        provider.onDocumentWritten = { name ->
            if (name == LibraryMovedNote.FILE_NAME) {
                noteWritten.complete(Unit)
                proceed.await()
            }
        }

        val disconnect = launch { repository.disconnect(isMoving = true) }
        noteWritten.await()
        disconnect.cancel()
        proceed.complete(Unit)
        repository.syncState.first { it == SyncState.Disconnected }

        assertFalse(provider.connected)
        assertTrue(stateLocalSource.isArrivingFromMove)
    }

    @Test
    fun `a device back in a folder it moved away from withdraws its own note so a device connecting there sees none`() = runTest {
        val left = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource()
        val moving = syncRepository(provider = left, stateLocalSource = stateLocalSource)
        moving.restore {}
        assertTrue(moving.disconnect(isMoving = true))
        val other = FakeSyncProvider(account = TEST_ACCOUNT)
        val away = syncRepository(provider = other, stateLocalSource = stateLocalSource)
        away.restore {}
        away.run()
        assertTrue(away.disconnect(isMoving = true))
        left.connected = true

        val back = syncRepository(provider = left, stateLocalSource = stateLocalSource)
        back.restore {}
        assertNull(back.run().libraryMovedNotice)
        val connecting = syncRepository(provider = left)
        connecting.restore {}

        assertNull(connecting.run().libraryMovedNotice)
        assertNotNull(LibraryMovedNote.decode(assertNotNull(other.documents[LibraryMovedNote.FILE_NAME]).first))
    }

    @Test
    fun `a device withdrawing its own note leaves a newer one another device wrote meanwhile`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource()
        val moving = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        moving.restore {}
        assertTrue(moving.disconnect(isMoving = true))
        provider.connected = true
        provider.onUploadDocument = { name ->
            if (name == LibraryMovedNote.FILE_NAME) provider.documents[LibraryMovedNote.FILE_NAME] = note("newer") to "r99"
        }

        val back = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        back.restore {}
        back.run()
        provider.onUploadDocument = {}
        val connecting = syncRepository(provider = provider)
        connecting.restore {}

        assertEquals("newer", connecting.run().libraryMovedNotice?.id)
    }

    @Test
    fun `a run shows the note another device left and none where there is none`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(provider = provider)
        repository.restore {}

        assertNull(repository.run().libraryMovedNotice)
        provider.documents[LibraryMovedNote.FILE_NAME] = note("moved", movedAt = 1_760_000_000_000) to "r9"
        assertEquals(LibraryMovedNotice(id = "moved", movedAt = 1_760_000_000_000), repository.run().libraryMovedNotice)
        provider.documents -= LibraryMovedNote.FILE_NAME
        assertNull(repository.run().libraryMovedNotice)
    }

    @Test
    fun `a note the folder still holds unchanged is not downloaded again`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { documents[LibraryMovedNote.FILE_NAME] = note("moved") to "r9" }
        val repository = syncRepository(provider = provider)
        repository.restore {}
        repository.run()
        // Other bytes under the same revision, which only a download would find.
        provider.documents[LibraryMovedNote.FILE_NAME] = note("other") to "r9"

        assertEquals("moved", repository.run().libraryMovedNotice?.id)
    }

    @Test
    fun `a note this version cannot read shows nothing`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(provider = provider)
        repository.restore {}

        listOf(
            "not json".encodeToByteArray(),
            """{"version":2,"id":"newer","movedAt":1}""".encodeToByteArray(),
            """{"version":1,"movedAt":1}""".encodeToByteArray(),
        ).forEachIndexed { index, bytes ->
            provider.documents[LibraryMovedNote.FILE_NAME] = bytes to "r${10 + index}"
            assertNull(repository.run().libraryMovedNotice)
        }
    }

    @Test
    fun `a dismissed note stays hidden across runs and starts while a later move shows again`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { documents[LibraryMovedNote.FILE_NAME] = note("first") to "r9" }
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}
        assertNotNull(repository.run().libraryMovedNotice)

        repository.dismissLibraryMovedNotice()

        assertNull(assertIs<SyncState.Connected>(repository.syncState.value).libraryMovedNotice)
        assertNull(repository.run().libraryMovedNotice)
        val restarted = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        restarted.restore {}
        assertNull(restarted.run().libraryMovedNotice)
        provider.documents[LibraryMovedNote.FILE_NAME] = note("second") to "r10"
        assertEquals("second", restarted.run().libraryMovedNotice?.id)
    }

    @Test
    fun `a dismissal is forgotten with the connection`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { documents[LibraryMovedNote.FILE_NAME] = note("moved") to "r9" }
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}
        repository.run()
        repository.dismissLibraryMovedNotice()

        repository.disconnect()
        provider.connected = true
        val restarted = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        restarted.restore {}

        assertEquals("moved", restarted.run().libraryMovedNotice?.id)
    }

    @Test
    fun `a device arriving from a move takes the note it finds as read across starts while a later move shows`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}
        assertTrue(repository.disconnect(isMoving = true))
        // The folder connected next holds the note of a move away from it long ago, by this device or another.
        provider.documents[LibraryMovedNote.FILE_NAME] = note("long ago") to "r9"
        provider.connected = true

        val arrived = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        arrived.restore {}
        assertNull(arrived.run().libraryMovedNotice)
        assertFalse(stateLocalSource.isArrivingFromMove)
        val restarted = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        restarted.restore {}
        assertNull(restarted.run().libraryMovedNotice)
        provider.documents[LibraryMovedNote.FILE_NAME] = note("later") to "r10"
        assertEquals("later", restarted.run().libraryMovedNotice?.id)
    }

    @Test
    fun `a device disconnected while showing the notice takes that note as read where it connects next`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { documents[LibraryMovedNote.FILE_NAME] = note("moved") to "r9" }
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}
        assertNotNull(repository.run().libraryMovedNotice)

        repository.disconnect()
        assertTrue(stateLocalSource.isArrivingFromMove)
        provider.connected = true
        val restarted = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        restarted.restore {}

        assertNull(restarted.run().libraryMovedNotice)
    }

    @Test
    fun `a device that moved and disconnects again before any run takes its own note as read where it returns`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT).apply { documents[LibraryMovedNote.FILE_NAME] = note("moved") to "r9" }
        val stateLocalSource = FakeSyncIndexLocalSource().apply { isArrivingFromMove = true }
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}

        repository.disconnect()
        assertTrue(stateLocalSource.isArrivingFromMove)
        provider.connected = true
        val restarted = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        restarted.restore {}

        assertNull(restarted.run().libraryMovedNotice)
    }

    @Test
    fun `the mark of a move is crossed off by the first completed run so a note written after it shows`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val stateLocalSource = FakeSyncIndexLocalSource().apply { isArrivingFromMove = true }
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource)
        repository.restore {}

        assertNull(repository.run().libraryMovedNotice)
        assertFalse(stateLocalSource.isArrivingFromMove)
        provider.documents[LibraryMovedNote.FILE_NAME] = note("moved") to "r9"
        assertEquals("moved", repository.run().libraryMovedNotice?.id)
    }

    private suspend fun SyncRepositoryImpl.run(): SyncState.Connected {
        synchronize(SyncDeletionPolicy.ASK)
        return awaitOutcome()
    }

    private fun note(id: String, movedAt: Long = 1) = LibraryMovedNote(version = LibraryMovedNote.VERSION, id = id, movedAt = movedAt).encode()
}
