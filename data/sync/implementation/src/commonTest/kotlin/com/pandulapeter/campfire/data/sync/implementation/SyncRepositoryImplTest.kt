/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.indexKey
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.havePreferencesFailed
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.sync.implementation.merge.FolderDocumentJson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The repository around the engine: what a run reports and what it leaves in the index when something other than the
 * files goes wrong, which the engine's own tests cannot show since the engine never writes the index itself.
 */
class SyncRepositoryImplTest {

    @Test
    fun `a run whose index cannot be written ends as a storage failure`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(onSaveIndex = { throw LibraryStorageException("Full") })
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), stateLocalSource = stateLocalSource)

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(SyncOutcome.Failure(SyncFailureReason.STORAGE), state.lastOutcome)
        assertNull(state.progress)
    }

    @Test
    fun `an automatic run starts straight away when the app leaves the front`() = runTest {
        val repository = syncRepository(provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT))

        repository.restore {}
        repository.scheduleSynchronization()
        repository.startScheduledSynchronization()
        val state = repository.awaitOutcome()

        assertEquals(1, assertIs<SyncOutcome.Success>(state.lastOutcome).summary.downloaded)
    }

    @Test
    fun `an automatic run started as the app leaves shows as going before the call returns`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { gate.await() },
                account = TEST_ACCOUNT,
            ),
        )

        repository.restore {}
        repository.scheduleSynchronization()
        val progress = repository.startScheduledSynchronization()

        assertNotNull(progress)
        assertNotNull((repository.syncState.value as SyncState.Connected).progress)
        gate.complete(Unit)
        assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
    }

    @Test
    fun `an automatic run asked for during a run follows it at once when the app leaves`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val automaticRunStarted = CompletableDeferred<Unit>()
        val stateLocalSource = FakeSyncIndexLocalSource(
            onSaveIndex = { if (it?.let(::decodeSyncIndex)?.isAutomaticRunInProgress == true) automaticRunStarted.complete(Unit) },
        )
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { gate.await() },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { (it as? SyncState.Connected)?.progress?.total == 1 }
        repository.scheduleSynchronization()
        val progress = repository.startScheduledSynchronization()
        gate.complete(Unit)

        assertEquals(1, progress?.total)
        automaticRunStarted.await()
        // Well inside the ten seconds an automatic run would otherwise wait for.
        assertTrue(testScheduler.currentTime < 10_000)
        assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
    }

    @Test
    fun `lastSyncedAt is the clock’s time`() = runTest {
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT))

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.Success>(state.lastOutcome)
        assertEquals(TEST_NOW.toEpochMilliseconds(), state.lastSyncedAt)
    }

    @Test
    fun `a run stopped before it got going shows no progress`() = runTest {
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT))

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.cancelSynchronization()
        val state = repository.syncState.first { (it as? SyncState.Connected)?.progress == null }

        assertNull((state as SyncState.Connected).progress)
    }

    @Test
    fun `a periodic index write that fails does not end the run`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(
            onSaveIndex = { text ->
                val document = text?.let(::decodeSyncIndex)
                if (document != null && document.isRunInProgress && song(1).path in document.entries) {
                    throw LibraryStorageException("Full")
                }
            },
        )
        val logger = RecordingLogger()
        val repository = syncRepository(
            provider = FakeSyncProvider(files = mapOf(song(1) to "Song".encodeToByteArray()), account = TEST_ACCOUNT),
            stateLocalSource = stateLocalSource,
            logger = logger,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        val outcome = assertIs<SyncOutcome.Success>(state.lastOutcome)
        assertEquals(1, outcome.summary.downloaded)
        assertTrue("Could not write the sync index: Full" in logger.lines)
        val index = assertNotNull(stateLocalSource.document)
        assertTrue(song(1).path in index.entries)
        assertFalse(index.isRunInProgress)
    }

    @Test
    fun `a run reads no file before the first read of the library is done`() = runTest {
        val reads = mutableListOf<SyncKey>()
        val local = FakeLibraryFileLocalSource(files = mapOf(song(1) to "One".encodeToByteArray()), onRead = { reads += it })
        val isWaiting = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Loading(null))
        val repository = syncRepository(
            provider = FakeSyncProvider(account = TEST_ACCOUNT),
            libraryFileLocalSource = local,
            songRepository = RecordingSongRepository(
                songs = songs,
                onLoadIfNeeded = {
                    isWaiting.complete(Unit)
                    release.await()
                    songs.value = DataState.Idle(emptyList())
                },
            ),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        isWaiting.await()
        assertTrue(reads.isEmpty())
        release.complete(Unit)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.Success>(state.lastOutcome)
        assertTrue(song(1) in reads)
    }

    @Test
    fun `a completed run reads again only the file it downloaded`() = runTest {
        val songRepository = RecordingSongRepository()
        val repository = syncRepository(
            provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT),
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(2) to "Two".encodeToByteArray())),
            songRepository = songRepository,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.Success>(state.lastOutcome)
        assertEquals(listOf(song(1).name), songRepository.refreshed)
        assertEquals(0, songRepository.rescanCount)
    }

    @Test
    fun `a run holds the pictures’ pruning until its last refresh has read the songs it brought in`() = runTest {
        val imageRepository = RecordingImageRepository()
        val heldAtRefresh = mutableListOf<Boolean>()
        val repository = syncRepository(
            provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT),
            songRepository = RecordingSongRepository(onRefresh = { heldAtRefresh += imageRepository.pruningHolds > 0 }),
            imageRepository = imageRepository,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.Success>(state.lastOutcome)
        assertEquals(listOf(true), heldAtRefresh)
        assertEquals(0, imageRepository.pruningHolds)
    }

    @Test
    fun `a run deletes no picture the recently deleted songs name`() = runTest {
        val bytes = "photo".encodeToByteArray()
        val picture = SyncKey(kind = LibraryCollections.FILES, name = localContentHash(bytes).take(16) + ".png")

        suspend fun isPictureLeft(recentlyDeletedNames: Set<String>?): Boolean {
            val library = FakeLibraryFileLocalSource(librarySongs(3) + (picture to bytes))
            val provider = FakeSyncProvider(account = TEST_ACCOUNT)
            val repository = syncRepository(
                provider = provider,
                libraryFileLocalSource = library,
                recentlyDeletedRepository = FakeRecentlyDeletedRepository(heldFileNames = recentlyDeletedNames),
            )
            repository.restore {}
            repository.synchronize(SyncDeletionPolicy.ASK)
            repository.awaitOutcome()
            assertTrue(picture in provider.files)

            provider.files -= picture
            repository.synchronize(SyncDeletionPolicy.ASK)
            assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
            return picture in library.files
        }

        assertTrue(isPictureLeft(recentlyDeletedNames = setOf(picture.name)))
        assertTrue(isPictureLeft(recentlyDeletedNames = null))
        assertFalse(isPictureLeft(recentlyDeletedNames = emptySet()))
    }

    @Test
    fun `a run that fails after moving files reads them again`() = runTest {
        val local = FakeLibraryFileLocalSource(files = mapOf(song(2) to "Two".encodeToByteArray()))
        val songRepository = RecordingSongRepository()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onUpload = { throw SyncNetworkException("Offline") },
                account = TEST_ACCOUNT,
            ),
            libraryFileLocalSource = local,
            songRepository = songRepository,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(SyncOutcome.Failure(SyncFailureReason.NETWORK), state.lastOutcome)
        assertTrue(song(1) in local.files)
        assertTrue(song(1).name in songRepository.refreshed)
        assertEquals(0, songRepository.rescanCount)
    }

    @Test
    fun `a run stopped by the question on its second pass reads again what it brought in`() = runTest {
        val local = FakeLibraryFileLocalSource(
            files = (1..10).associate { song(it) to "Song $it".encodeToByteArray() } + (song(11) to "New".encodeToByteArray()),
        )
        val stateLocalSource = FakeSyncIndexLocalSource(
            index = SyncIndexDocument.of(
                providerId = SyncProviderId.DROPBOX.id,
                accountId = TEST_ACCOUNT.indexKey(),
                lastSyncedAt = 1,
                syncedPreferences = null,
                syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                index = (1..10).associate {
                    song(it) to SyncIndexEntry(localHash = localContentHash("Song $it".encodeToByteArray()), remoteRevision = "r1")
                },
            ).encoded(),
        )
        val provider = FakeSyncProvider(
            files = (1..10).associate { song(it) to "Song $it".encodeToByteArray() } + (song(12) to "Incoming".encodeToByteArray()),
            account = TEST_ACCOUNT,
        )
        // The upload meets a file that appeared in the meantime, which makes the engine list again, and by then another
        // device has emptied most of the folder.
        provider.onUpload = { key ->
            if (key == song(11)) {
                (1..10).forEach { provider.files -= song(it) }
                provider.files[song(11)] = "Other".encodeToByteArray() to "r9"
            }
        }
        val songRepository = RecordingSongRepository()
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = local,
            songRepository = songRepository,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.DeletionsNeedConfirmation>(state.lastOutcome)
        assertTrue(song(12) in local.files)
        assertTrue(song(12).name in songRepository.refreshed)
    }

    @Test
    fun `a run that would empty the cloud folder says so in its outcome`() = runTest {
        val library = (1..10).associate { song(it) to "Song $it".encodeToByteArray() }
        val stateLocalSource = FakeSyncIndexLocalSource(
            index = SyncIndexDocument.of(
                providerId = SyncProviderId.DROPBOX.id,
                accountId = TEST_ACCOUNT.indexKey(),
                lastSyncedAt = 1,
                syncedPreferences = null,
                syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                index = library.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
            ).encoded(),
        )
        val provider = FakeSyncProvider(files = library, account = TEST_ACCOUNT)
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = emptyMap()),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(
            SyncOutcome.DeletionsNeedConfirmation(count = 10, total = 10, direction = SyncDeletionDirection.REMOTE),
            state.lastOutcome,
        )
        assertEquals(library.keys, provider.files.keys)
    }

    @Test
    fun `a setlist saved while a run asks about the missing setlists folder does not let the rest go`() = runTest {
        val songs = (1..20).associate { song(it) to "Song $it".encodeToByteArray() }
        val library = songs + (GIG to "{}".encodeToByteArray())
        val stateLocalSource = FakeSyncIndexLocalSource(
            index = SyncIndexDocument.of(
                providerId = SyncProviderId.DROPBOX.id,
                accountId = TEST_ACCOUNT.indexKey(),
                lastSyncedAt = 1,
                syncedPreferences = null,
                syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                index = library.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
            ).encoded(),
        )
        val provider = FakeSyncProvider(files = library, account = TEST_ACCOUNT)
        val local = FakeLibraryFileLocalSource(files = songs).apply { missingFolders = setOf(LibraryCollections.SETLISTS) }
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource, libraryFileLocalSource = local)
        val question = SyncOutcome.DeletionsNeedConfirmation(count = 1, total = 21, direction = SyncDeletionDirection.REMOTE)
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        assertEquals(question, repository.awaitOutcome().lastOutcome)

        local.missingFolders = emptySet()
        local.files[GIG_COPY] = "{ }".encodeToByteArray()
        repository.synchronize(SyncDeletionPolicy.ASK)
        advanceUntilIdle()
        assertEquals(question, repository.awaitOutcome().lastOutcome)
        assertEquals(library.keys, provider.files.keys)

        repository.synchronize(SyncDeletionPolicy.KEEP_AND_DOWNLOAD)
        advanceUntilIdle()
        assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
        assertEquals(library.keys + GIG_COPY, local.files.keys)
        assertEquals(library.keys + GIG_COPY, provider.files.keys)
        assertEquals(emptySet(), assertNotNull(stateLocalSource.document).missingFolders)
    }

    @Test
    fun `deleting the songs gone from the folder is carried out before the missing setlists folder is asked about`() = runTest {
        val world = SongsGoneAndSetlistsMissing(this)
        val remaining = (13..20).map(::song).toSet()
        world.repository.restore {}

        assertEquals(SyncDeletionDirection.LOCAL, assertIs<SyncOutcome.DeletionsNeedConfirmation>(world.outcomeOf(SyncDeletionPolicy.ASK)).direction)
        assertEquals((1..20).map(::song).toSet(), world.local.files.keys)
        assertEquals(remaining + GIG, world.provider.files.keys)

        val question = assertIs<SyncOutcome.DeletionsNeedConfirmation>(world.outcomeOf(SyncDeletionPolicy.DELETE_LOCALLY))
        assertEquals(SyncDeletionDirection.REMOTE, question.direction)
        assertEquals(remaining, world.local.files.keys)
        assertEquals(remaining + GIG, world.provider.files.keys)

        assertIs<SyncOutcome.Success>(world.outcomeOf(SyncDeletionPolicy.KEEP_AND_DOWNLOAD))
        assertEquals(remaining + GIG, world.local.files.keys)
        assertEquals(remaining + GIG, world.provider.files.keys)
    }

    @Test
    fun `an answer cut off by the network still leaves the missing setlists folder asked about`() = runTest {
        val world = SongsGoneAndSetlistsMissing(this)
        world.provider.onUpload = { if (it == song(12)) throw SyncNetworkException("Offline") }
        world.repository.restore {}
        assertEquals(SyncOutcome.Failure(SyncFailureReason.NETWORK), world.outcomeOf(SyncDeletionPolicy.KEEP_AND_UPLOAD))
        assertTrue(song(1) in world.provider.files)

        world.provider.onUpload = {}
        world.local.missingFolders = emptySet()
        world.local.files[GIG_COPY] = "{ }".encodeToByteArray()

        val question = assertIs<SyncOutcome.DeletionsNeedConfirmation>(world.outcomeOf(SyncDeletionPolicy.ASK))
        assertEquals(SyncDeletionDirection.REMOTE, question.direction)
        assertTrue(GIG in world.provider.files)
    }

    @Test
    fun `an answer to delete carries out the deletions its question showed`() = runTest {
        val world = SongsGoneFromTheFolder(this)
        world.repository.restore {}
        world.provider.files -= (1..25).map(::song).toSet()

        assertEquals(world.question(25), world.outcomeOf(SyncDeletionPolicy.ASK))
        assertIs<SyncOutcome.Success>(world.outcomeOf(SyncDeletionPolicy.DELETE_LOCALLY))
        assertEquals((26..40).map(::song).toSet(), world.local.files.keys)
    }

    @Test
    fun `an answer to delete asks again once more went from the folder while its question was open`() = runTest {
        val world = SongsGoneFromTheFolder(this)
        world.repository.restore {}
        world.provider.files -= (1..25).map(::song).toSet()
        assertEquals(world.question(25), world.outcomeOf(SyncDeletionPolicy.ASK))

        world.provider.files -= (26..40).map(::song).toSet()

        assertEquals(world.question(40), world.outcomeOf(SyncDeletionPolicy.DELETE_LOCALLY))
        assertEquals((1..40).map(::song).toSet(), world.local.files.keys)
        assertIs<SyncOutcome.Success>(world.outcomeOf(SyncDeletionPolicy.DELETE_LOCALLY))
        assertEquals(emptySet(), world.local.files.keys)
    }

    /** 40 songs in step, for the cloud folder to lose some of them. */
    private class SongsGoneFromTheFolder(private val scope: TestScope) {
        private val library = (1..40).associate { song(it) to "Song $it".encodeToByteArray() }
        val local = FakeLibraryFileLocalSource(files = library)
        val provider = FakeSyncProvider(files = library, account = TEST_ACCOUNT)
        val repository = scope.syncRepository(
            provider = provider,
            stateLocalSource = FakeSyncIndexLocalSource(
                index = SyncIndexDocument.of(
                    providerId = SyncProviderId.DROPBOX.id,
                    accountId = TEST_ACCOUNT.indexKey(),
                    lastSyncedAt = 1,
                    syncedPreferences = null,
                    syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                    index = library.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
                ).encoded(),
            ),
            libraryFileLocalSource = local,
        )

        fun question(count: Int) = SyncOutcome.DeletionsNeedConfirmation(count = count, total = library.size, direction = SyncDeletionDirection.LOCAL)

        suspend fun outcomeOf(policy: SyncDeletionPolicy): SyncOutcome? {
            repository.synchronize(policy)
            scope.advanceUntilIdle()
            return repository.awaitOutcome().lastOutcome
        }
    }

    /** 20 songs and a setlist in step, until songs 1 to 12 went from the cloud folder and the setlists folder from this device. */
    private class SongsGoneAndSetlistsMissing(private val scope: TestScope) {
        private val songs = (1..20).associate { song(it) to "Song $it".encodeToByteArray() }
        private val library = songs + (GIG to "{}".encodeToByteArray())
        val local = FakeLibraryFileLocalSource(files = songs).apply { missingFolders = setOf(LibraryCollections.SETLISTS) }
        val provider = FakeSyncProvider(files = library - (1..12).map(::song).toSet(), account = TEST_ACCOUNT)
        val repository = scope.syncRepository(
            provider = provider,
            stateLocalSource = FakeSyncIndexLocalSource(
                index = SyncIndexDocument.of(
                    providerId = SyncProviderId.DROPBOX.id,
                    accountId = TEST_ACCOUNT.indexKey(),
                    lastSyncedAt = 1,
                    syncedPreferences = null,
                    syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                    index = library.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
                ).encoded(),
            ),
            libraryFileLocalSource = local,
        )

        suspend fun outcomeOf(policy: SyncDeletionPolicy): SyncOutcome? {
            repository.synchronize(policy)
            scope.advanceUntilIdle()
            return repository.awaitOutcome().lastOutcome
        }
    }

    /** What the browser engine of the HTTP client throws for a request that failed, were it to get past the provider. */
    @Test
    fun `a run that ends in something other than an exception still reports and clears its marker`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = (1..3).associate { song(it) to "Song $it".encodeToByteArray() },
                // Keyed by the file rather than counted, since the engine runs several downloads at once.
                onDownload = { if (it == song(2)) throw Error("Fail to fetch") },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(SyncOutcome.Failure(SyncFailureReason.UNKNOWN), state.lastOutcome)
        assertNull(state.progress)
        assertFalse(assertNotNull(stateLocalSource.document).isRunInProgress)
    }

    @Test
    fun `a run in which a file failed still records when it ran`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = """{"lastSyncedAt":42}""")
        val repository = syncRepository(
            provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT),
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(onWrite = { throw LibraryStorageException("Full") }),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        val outcome = assertIs<SyncOutcome.Success>(state.lastOutcome)
        assertEquals(listOf(song(1).name), outcome.summary.failed)
        assertEquals(TEST_NOW.toEpochMilliseconds(), state.lastSyncedAt)
        assertEquals(TEST_NOW.toEpochMilliseconds(), assertNotNull(stateLocalSource.document).lastSyncedAt)
    }

    @Test
    fun `a stopped run keeps the time of the last run that got to the end`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource(index = """{"lastSyncedAt":42}""")
        val repository = syncRepository(provider = FakeSyncProvider(account = TEST_ACCOUNT), stateLocalSource = stateLocalSource)

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.cancelSynchronization()
        val state = repository.syncState.first { (it as? SyncState.Connected)?.progress == null }

        assertEquals(42, (state as SyncState.Connected).lastSyncedAt)
        assertEquals(42, assertNotNull(stateLocalSource.document).lastSyncedAt)
    }

    @Test
    fun `a full remote folder is reported as that`() = runTest {
        val repository = syncRepository(
            provider = FakeSyncProvider(onUpload = { throw SyncRemoteStorageFullException("Full") }, account = TEST_ACCOUNT),
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to "One".encodeToByteArray())),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(SyncOutcome.Failure(SyncFailureReason.REMOTE_STORAGE_FULL), state.lastOutcome)
    }

    /** A process that ends before the service answers leaves this index, by which a song put back is told from one deleted elsewhere. */
    @Test
    fun `a deletion is sent only once the index on disk says so`() = runTest {
        val library = (1..3).associate { song(it) to "Song $it".encodeToByteArray() }
        val stateLocalSource = FakeSyncIndexLocalSource(
            index = SyncIndexDocument.of(
                providerId = SyncProviderId.DROPBOX.id,
                accountId = TEST_ACCOUNT.indexKey(),
                lastSyncedAt = 1,
                syncedPreferences = null,
                syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                index = library.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
            ).encoded(),
        )
        val provider = FakeSyncProvider(files = library, account = TEST_ACCOUNT)
        var sentOnDisk: Set<String>? = null
        provider.onDelete = { sentOnDisk = stateLocalSource.document?.entries?.filterValues { it.isDeletionSent }?.keys }
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = library - song(1)),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.awaitOutcome()

        assertEquals(setOf(song(1).path), sentOnDisk)
        assertEquals(setOf(song(2).path, song(3).path), assertNotNull(stateLocalSource.document).entries.keys)
    }

    @Test
    fun `a deletion whose mark the storage refuses is not sent and ends the run as a storage failure`() = runTest {
        val library = (1..3).associate { song(it) to "Song $it".encodeToByteArray() }
        val stateLocalSource = FakeSyncIndexLocalSource(
            index = SyncIndexDocument.of(
                providerId = SyncProviderId.DROPBOX.id,
                accountId = TEST_ACCOUNT.indexKey(),
                lastSyncedAt = 1,
                syncedPreferences = null,
                syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
                index = library.mapValues { (_, bytes) -> SyncIndexEntry(localHash = localContentHash(bytes), remoteRevision = "r1") },
            ).encoded(),
            onSaveIndex = { text ->
                if (text != null && decodeSyncIndex(text).entries.values.any { it.isDeletionSent }) {
                    throw LibraryStorageException("Refused", OutOfSpaceException())
                }
            },
        )
        val provider = FakeSyncProvider(files = library, account = TEST_ACCOUNT)
        var sent = 0
        provider.onDelete = { sent++ }
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = library - song(1)),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(0, sent)
        assertEquals(SyncOutcome.Failure(SyncFailureReason.LOCAL_STORAGE_FULL), state.lastOutcome)
    }

    @Test
    fun `an automatic run marks itself as one in the index`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { gate.await() },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.scheduleSynchronization()
        repository.startScheduledSynchronization()
        repository.syncState.first { (it as? SyncState.Connected)?.progress?.total == 1 }

        assertTrue(assertNotNull(stateLocalSource.document).isAutomaticRunInProgress)
        gate.complete(Unit)
        repository.awaitOutcome()
        assertFalse(assertNotNull(stateLocalSource.document).isRunInProgress)
        assertFalse(assertNotNull(stateLocalSource.document).isAutomaticRunInProgress)
    }

    @Test
    fun `a run somebody asked for is not marked as automatic`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { gate.await() },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        repository.syncState.first { (it as? SyncState.Connected)?.progress?.total == 1 }

        assertTrue(assertNotNull(stateLocalSource.document).isRunInProgress)
        assertFalse(assertNotNull(stateLocalSource.document).isAutomaticRunInProgress)
        gate.complete(Unit)
        repository.awaitOutcome()
    }

    @Test
    fun `a run asked for after the credentials went reports the connection as failed`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(provider = provider)
        repository.restore {}

        provider.connected = false
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.syncState.first { it is SyncState.ConnectionFailed }

        assertEquals(SyncFailureReason.AUTHORIZATION, assertIs<SyncState.ConnectionFailed>(state).reason)
    }

    @Test
    fun `a restore whose credentials the service names no account for reports the connection as failed`() = runTest {
        val repository = syncRepository(provider = FakeSyncProvider(account = null))

        repository.restore {}

        assertEquals(SyncState.ConnectionFailed(SyncProviderId.DROPBOX, SyncFailureReason.AUTHORIZATION, isStored = true), repository.syncState.value)
    }

    @Test
    fun `a run whose credentials cannot be read ends as a storage failure`() = runTest {
        val provider = FakeSyncProvider(account = TEST_ACCOUNT)
        val repository = syncRepository(provider = provider)
        repository.restore {}

        provider.onIsConnected = { throw LibraryStorageException("Locked") }
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(SyncOutcome.Failure(SyncFailureReason.STORAGE), state.lastOutcome)
        assertNull(state.progress)
    }

    @Test
    fun `a run the service refuses reports the connection as failed and keeps the index`() = runTest {
        val stateLocalSource = FakeSyncIndexLocalSource()
        val repository = syncRepository(
            provider = FakeSyncProvider(
                files = mapOf(song(1) to "One".encodeToByteArray()),
                onDownload = { throw SyncAuthorizationException("Refused") },
                account = TEST_ACCOUNT,
            ),
            stateLocalSource = stateLocalSource,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.syncState.first { it is SyncState.ConnectionFailed }

        assertEquals(SyncFailureReason.AUTHORIZATION, assertIs<SyncState.ConnectionFailed>(state).reason)
        assertNotNull(stateLocalSource.index)
        assertFalse(assertNotNull(stateLocalSource.document).isRunInProgress)
    }

    @Test
    fun `a run whose index cannot be read stops before anything moves`() = runTest {
        // The library is empty and the index knows the song, so the index is what says it was deleted here.
        val index = SyncIndexDocument.of(
            providerId = SyncProviderId.DROPBOX.id,
            accountId = TEST_ACCOUNT.indexKey(),
            lastSyncedAt = 1,
            syncedPreferences = null,
            syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
            index = mapOf(
                song(1) to SyncIndexEntry(localHash = localContentHash("One".encodeToByteArray()), remoteRevision = "r1"),
            ),
        ).encoded()
        val stateLocalSource = FakeSyncIndexLocalSource(index = index)
        val local = FakeLibraryFileLocalSource()
        val provider = FakeSyncProvider(files = mapOf(song(1) to "One".encodeToByteArray()), account = TEST_ACCOUNT)
        val repository = syncRepository(provider = provider, stateLocalSource = stateLocalSource, libraryFileLocalSource = local)

        repository.restore {}
        stateLocalSource.onLoadIndex = { throw LibraryStorageException("Locked") }
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(SyncOutcome.Failure(SyncFailureReason.STORAGE), state.lastOutcome)
        assertEquals(index, stateLocalSource.index)
        assertTrue(local.files.isEmpty())
        assertTrue(song(1) in provider.files)
    }

    @Test
    fun `a run takes the folder’s version of a remembered demo song`() = runTest {
        val planted = "Demo, as this version plants it".encodeToByteArray()
        val there = "Demo, as an older version planted it".encodeToByteArray()
        val libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to planted))
        val userPreferencesRepository = FakeUserPreferencesRepository()
        val repository = syncRepository(
            provider = FakeSyncProvider(files = mapOf(song(1) to there), account = TEST_ACCOUNT),
            libraryFileLocalSource = libraryFileLocalSource,
            userPreferencesRepository = userPreferencesRepository,
        )

        DemoLibraryRepositoryImpl(
            libraryFileLocalSource = libraryFileLocalSource,
            libraryFileLock = LibraryFileLock(),
            userPreferencesRepository = userPreferencesRepository,
            logger = Logger.Standard,
        ).rememberDemoLibraryFiles(songFileNames = listOf(song(1).name), setlistFileNames = emptyList())
        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertEquals(emptyList(), assertIs<SyncOutcome.Success>(state.lastOutcome).summary.conflicts)
        assertEquals(setOf(song(1)), libraryFileLocalSource.files.keys)
        assertContentEquals(there, libraryFileLocalSource.files[song(1)])
    }

    /** As 4.7.0 left it: that version passed the tag colors and the accents through without owning them. */
    @Test
    fun `a base written by the version that passed the tag colors and the accents through does not read them as removed here`() = runTest {
        val (provider, stateLocalSource, preferences) = upgradedDevice(syncedPreferencesFields = null)
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to SONG_BYTES)),
            userPreferencesRepository = preferences,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.Success>(state.lastOutcome)
        val (bytes, revision) = provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME)
        assertEquals(Json.parseToJsonElement(UPGRADE_BASE), Json.parseToJsonElement(bytes.decodeToString()))
        assertEquals("d1", revision)
        assertEquals(mapOf("christmas" to "red"), preferences.current.tagColors)
        assertEquals(mapOf("song_1.cho" to mapOf("3/4" to listOf("accent", "normal", "muted"))), preferences.current.beatLevels)
        assertEquals(SyncedPreferencesDocument.OWNED_FIELDS, stateLocalSource.document?.syncedPreferencesFields)
    }

    @Test
    fun `a base written by a version that owned the tag colors and the accents still reads them as removed here`() = runTest {
        val (provider, stateLocalSource, preferences) = upgradedDevice(syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS)
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to SONG_BYTES)),
            userPreferencesRepository = preferences,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)
        val state = repository.awaitOutcome()

        assertIs<SyncOutcome.Success>(state.lastOutcome)
        val (bytes, _) = provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME)
        assertEquals(
            Json.parseToJsonElement("""{"version":1,"songs":{"song_1.cho":{"capo":2}},"tags":{}}"""),
            Json.parseToJsonElement(bytes.decodeToString()),
        )
        assertEquals(emptyMap(), preferences.current.tagColors)
    }

    /** A device whose last run settled [UPGRADE_BASE] and whose preferences hold only the capo of that base. */
    private fun upgradedDevice(syncedPreferencesFields: Set<String>?): Triple<FakeSyncProvider, FakeSyncIndexLocalSource, FakeUserPreferencesRepository> {
        val base = Json.parseToJsonElement(UPGRADE_BASE).jsonObject
        val index = SyncIndexDocument.of(
            providerId = SyncProviderId.DROPBOX.id,
            accountId = TEST_ACCOUNT.indexKey(),
            lastSyncedAt = 1,
            syncedPreferences = base,
            syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
            index = mapOf(song(1) to SyncIndexEntry(localHash = localContentHash(SONG_BYTES), remoteRevision = "r1")),
        ).copy(syncedPreferencesFields = syncedPreferencesFields)
        val provider = FakeSyncProvider(files = mapOf(song(1) to SONG_BYTES), account = TEST_ACCOUNT)
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = FolderDocumentJson.encode(base) to "d1"
        return Triple(
            provider,
            FakeSyncIndexLocalSource(index = index.encoded()),
            FakeUserPreferencesRepository(defaultUserPreferences(capos = mapOf("song_1.cho" to 2))),
        )
    }

    @Test
    fun `a shared value this version cannot read is remembered as not owned and one it can read later is followed`() = runTest {
        val provider = FakeSyncProvider(files = mapOf(song(1) to SONG_BYTES), account = TEST_ACCOUNT)
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = UNREADABLE_SETTING.encodeToByteArray() to "d1"
        val stateLocalSource = FakeSyncIndexLocalSource()
        val preferences = textSharingPreferences()
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to SONG_BYTES)),
            userPreferencesRepository = preferences,
        )

        repository.restore {}
        repeat(2) {
            repository.synchronize(SyncDeletionPolicy.ASK)
            advanceUntilIdle()
            assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)

            val saved = assertNotNull(stateLocalSource.document)
            assertEquals(Json.parseToJsonElement(UNREADABLE_SETTING).jsonObject, saved.syncedPreferences)
            assertEquals(SyncedPreferencesDocument.OWNED_FIELDS - LINE_SPACING_PATH, saved.syncedPreferencesFields)
            assertEquals("d1", provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second)
            assertEquals(emptySet(), preferences.current.preferenceSync.undecided)
        }

        provider.documents[SyncedPreferencesDocument.FILE_NAME] = READABLE_SETTING.encodeToByteArray() to "d2"
        repository.synchronize(SyncDeletionPolicy.ASK)
        advanceUntilIdle()

        assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
        assertEquals(2, preferences.current.lineSpacing)
        assertEquals(emptySet(), preferences.current.preferenceSync.undecided)
        assertEquals("d2", provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second)
        assertEquals(SyncedPreferencesDocument.OWNED_FIELDS, stateLocalSource.document?.syncedPreferencesFields)
    }

    @Test
    fun `a run cut short after the preferences are applied remembers a value it cannot read as not owned`() = runTest {
        val provider = FakeSyncProvider(files = mapOf(song(1) to SONG_BYTES), account = TEST_ACCOUNT)
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = UNREADABLE_SETTING.encodeToByteArray() to "d2"
        provider.onUploadDocument = { throw SyncNetworkException("Offline") }
        val stateLocalSource = FakeSyncIndexLocalSource(index = indexOver(READABLE_SETTING, SyncedPreferencesDocument.OWNED_FIELDS).encoded())
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to SONG_BYTES)),
            userPreferencesRepository = textSharingPreferences(lineSpacing = 2, transpositions = mapOf("song_1.cho" to 2)),
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)

        assertEquals(SyncOutcome.Failure(SyncFailureReason.NETWORK), repository.awaitOutcome().lastOutcome)
        val saved = assertNotNull(stateLocalSource.document)
        assertEquals(Json.parseToJsonElement(UNREADABLE_SETTING).jsonObject, saved.syncedPreferences)
        assertEquals(SyncedPreferencesDocument.OWNED_FIELDS - LINE_SPACING_PATH, saved.syncedPreferencesFields)
    }

    @Test
    fun `a shared value the last version could not read is asked about instead of being written over`() = runTest {
        val provider = FakeSyncProvider(files = mapOf(song(1) to SONG_BYTES), account = TEST_ACCOUNT)
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = READABLE_SETTING.encodeToByteArray() to "d1"
        val preferences = textSharingPreferences()
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = FakeSyncIndexLocalSource(
                index = indexOver(READABLE_SETTING, SyncedPreferencesDocument.OWNED_FIELDS - LINE_SPACING_PATH).encoded(),
            ),
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to SONG_BYTES)),
            userPreferencesRepository = preferences,
        )

        repository.restore {}
        repository.synchronize(SyncDeletionPolicy.ASK)

        assertIs<SyncOutcome.Success>(repository.awaitOutcome().lastOutcome)
        assertEquals(setOf(PreferenceCategory.TEXT), preferences.current.preferenceSync.undecided)
        assertEquals("d1", provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).second)
    }

    /** A device that has shared its text preferences since before the run. */
    private fun textSharingPreferences(lineSpacing: Int = 0, transpositions: Map<String, Int> = emptyMap()) = FakeUserPreferencesRepository(
        defaultUserPreferences(transpositions = transpositions).copy(
            lineSpacing = lineSpacing,
            preferenceSync = PreferenceSync(
                isEnabled = true,
                categories = setOf(PreferenceCategory.TEXT),
                joined = setOf(PreferenceCategory.TEXT),
            ),
        ),
    )

    /** The index of a run that left the one song in step and [document] as the base, its writer owning [fields]. */
    private fun indexOver(document: String, fields: Set<String>) = SyncIndexDocument.of(
        providerId = SyncProviderId.DROPBOX.id,
        accountId = TEST_ACCOUNT.indexKey(),
        lastSyncedAt = 1,
        syncedPreferences = Json.parseToJsonElement(document).jsonObject,
        syncedPreferencesFields = fields,
        index = mapOf(song(1) to SyncIndexEntry(localHash = localContentHash(SONG_BYTES), remoteRevision = "r1")),
    )

    @Test
    fun `preferences cut off by the network end the run as a network failure`() = runTest {
        val world = preferencesOnTheirWayUp(failure = SyncNetworkException("Offline"))

        world.repository.restore {}
        world.repository.synchronize(SyncDeletionPolicy.ASK)

        assertEquals(SyncOutcome.Failure(SyncFailureReason.NETWORK), world.repository.awaitOutcome().lastOutcome)
        val saved = assertNotNull(world.stateLocalSource.document)
        assertFalse(saved.isRunInProgress)
        assertEquals(world.index.entries, saved.entries)
        assertEquals(1, saved.lastSyncedAt)
        assertEquals(world.folderDocument, saved.syncedPreferences)

        world.provider.onUploadDocument = {}
        world.repository.synchronize(SyncDeletionPolicy.ASK)
        val outcome = world.repository.syncState.first { (it as? SyncState.Connected)?.lastOutcome is SyncOutcome.Success }
        assertFalse(assertIs<SyncOutcome.Success>((outcome as SyncState.Connected).lastOutcome).summary.havePreferencesFailed)
        val uploaded = SyncedPreferencesDocument.preferencesOf(
            assertNotNull(FolderDocumentJson.decode(world.provider.documents.getValue(SyncedPreferencesDocument.FILE_NAME).first)),
        )
        assertEquals(mapOf("song_1.cho" to 2), uploaded.transpositions)
    }

    @Test
    fun `a full folder on preferences ends the run as that`() = runTest {
        val world = preferencesOnTheirWayUp(failure = SyncRemoteStorageFullException("Full"))

        world.repository.restore {}
        world.repository.synchronize(SyncDeletionPolicy.ASK)

        assertEquals(SyncOutcome.Failure(SyncFailureReason.REMOTE_STORAGE_FULL), world.repository.awaitOutcome().lastOutcome)
    }

    @Test
    fun `preferences that fail for any other reason leave the run a success that says so`() = runTest {
        val world = preferencesOnTheirWayUp(failure = IllegalStateException("Broken"))

        world.repository.restore {}
        world.repository.synchronize(SyncDeletionPolicy.ASK)

        val outcome = assertIs<SyncOutcome.Success>(world.repository.awaitOutcome().lastOutcome)
        assertTrue(outcome.summary.havePreferencesFailed)
        // What this device already holds: against the older base, the next run would take it for a change made here.
        assertEquals(world.folderDocument, assertNotNull(world.stateLocalSource.document).syncedPreferences)
    }

    private class PreferencesWorld(
        val repository: SyncRepositoryImpl,
        val provider: FakeSyncProvider,
        val stateLocalSource: FakeSyncIndexLocalSource,
        val index: SyncIndexDocument,
        val folderDocument: JsonObject,
    )

    /**
     * A library in step with the folder, and a transposition set only here since the last run, so the run's last step
     * is uploading `preferences.json` - which throws [failure].
     */
    private fun TestScope.preferencesOnTheirWayUp(failure: Exception): PreferencesWorld {
        val folderDocument = Json.parseToJsonElement("""{"version":1,"songs":{"song_1.cho":{"capo":2}}}""").jsonObject
        val provider = FakeSyncProvider(files = mapOf(song(1) to SONG_BYTES), account = TEST_ACCOUNT)
        provider.documents[SyncedPreferencesDocument.FILE_NAME] = FolderDocumentJson.encode(folderDocument) to "r1"
        provider.onUploadDocument = { throw failure }
        val index = SyncIndexDocument.of(
            providerId = SyncProviderId.DROPBOX.id,
            accountId = TEST_ACCOUNT.indexKey(),
            lastSyncedAt = 1,
            syncedPreferences = Json.parseToJsonElement("""{"version":1,"songs":{"song_1.cho":{"capo":1}}}""").jsonObject,
            syncedPreferencesFields = SyncedPreferencesDocument.OWNED_FIELDS,
            index = mapOf(song(1) to SyncIndexEntry(localHash = localContentHash(SONG_BYTES), remoteRevision = "r1")),
        )
        val stateLocalSource = FakeSyncIndexLocalSource(index = index.encoded())
        val repository = syncRepository(
            provider = provider,
            stateLocalSource = stateLocalSource,
            libraryFileLocalSource = FakeLibraryFileLocalSource(files = mapOf(song(1) to SONG_BYTES)),
            userPreferencesRepository = FakeUserPreferencesRepository(
                defaultUserPreferences(capos = mapOf("song_1.cho" to 1), transpositions = mapOf("song_1.cho" to 2)),
            ),
        )
        return PreferencesWorld(
            repository = repository,
            provider = provider,
            stateLocalSource = stateLocalSource,
            index = index,
            folderDocument = folderDocument,
        )
    }

    private companion object {
        val SONG_BYTES = "Song 1".encodeToByteArray()
        const val LINE_SPACING_PATH = "settings.text.lineSpacing"
        const val UNREADABLE_SETTING = """{"version":1,"songs":{},"settings":{"text":{"lineSpacing":99,"chordDistance":0,"boldLyrics":false}}}"""
        const val READABLE_SETTING = """{"version":1,"songs":{},"settings":{"text":{"lineSpacing":2,"chordDistance":0,"boldLyrics":false}}}"""
        const val UPGRADE_BASE =
            """{"version":1,"songs":{"song_1.cho":{"capo":2,"beatLevels":{"3/4":["accent","normal","muted"]}}},"tags":{"christmas":"red"}}"""
    }
}
