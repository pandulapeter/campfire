/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.scheduling

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.sync.implementation.DataSyncModule
import com.pandulapeter.campfire.data.sync.implementation.FakeConnectivityMonitor
import com.pandulapeter.campfire.data.sync.implementation.FakeLibraryFileLocalSource
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncIndexLocalSource
import com.pandulapeter.campfire.data.sync.implementation.LibrarySyncObserver
import com.pandulapeter.campfire.data.sync.implementation.preferencesDocument
import com.pandulapeter.campfire.data.sync.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.data.sync.implementation.FakeSyncProvider
import com.pandulapeter.campfire.data.sync.implementation.FakeUserPreferencesRepository
import com.pandulapeter.campfire.data.sync.implementation.NoSetlistComparison
import com.pandulapeter.campfire.data.sync.implementation.RecordingStyleRepository
import com.pandulapeter.campfire.data.sync.implementation.RecordingImageRepository
import com.pandulapeter.campfire.data.sync.implementation.RecordingSetlistRepository
import com.pandulapeter.campfire.data.sync.implementation.RecordingSongNotesRepository
import com.pandulapeter.campfire.data.sync.implementation.RecordingSongRepository
import com.pandulapeter.campfire.data.sync.implementation.RunCounter
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import com.pandulapeter.campfire.data.sync.implementation.TEST_ACCOUNT
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.merge.FolderDocumentJson
import com.pandulapeter.campfire.data.sync.implementation.preferences.SyncedPreferencesDocument
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRemoteWatcher.Companion.BURST_WINDOW
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRemoteWatcher.Companion.SETTLE_CAP
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRemoteWatcher.Companion.SETTLE_TIME
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunScheduler.Companion.AUTOMATIC_RUN_DELAY
import com.pandulapeter.campfire.data.sync.implementation.shared.FakeSharedLinksLocalSource
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksDocument
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksFormat
import com.pandulapeter.campfire.data.sync.implementation.shared.mirrorOf
import com.pandulapeter.campfire.data.sync.implementation.shared.registry
import com.pandulapeter.campfire.data.sync.implementation.shared.share
import com.pandulapeter.campfire.data.sync.implementation.shared.sharedCopySteps
import com.pandulapeter.campfire.data.sync.implementation.shared.sharedEntry
import com.pandulapeter.campfire.data.sync.implementation.song
import com.pandulapeter.campfire.data.sync.implementation.testEnvironment
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * What watching the folder brings: a run for another device's change, none for this device's own, against a real
 * [SyncRunner] and [SyncRunScheduler] on the in-memory fakes and virtual time.
 */
class SyncRemoteWatcherTest {

    @Test
    fun `another device’s new song is brought over`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    @Test
    fun `another device’s change starts a run without waiting for the library to settle`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(AUTOMATIC_RUN_DELAY / 2)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    @Test
    fun `another device’s deletion is brought over`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        world.synchronizeAndWatch()

        world.provider.deleteElsewhere(song(2))
        advanceTimeBy(SETTLE_TIME + MARGIN * 2)

        assertEquals(2, world.runs.count)
        assertEquals(setOf(song(1)), world.local.files.keys)
    }

    @Test
    fun `another device’s deletion waits for the feed to be quiet`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        world.synchronizeAndWatch()

        world.provider.deleteElsewhere(song(2))
        advanceTimeBy(SETTLE_TIME - MARGIN)

        assertEquals(1, world.runs.count)
        assertEquals(setOf(song(1), song(2)), world.local.files.keys)
    }

    @Test
    fun `a deletion going on for minutes reaches one run that asks about all of it`() = runTest {
        val world = world(localFiles = (1..20).associate { song(it) to ONE })
        world.synchronizeAndWatch()
        val listings = world.provider.listCount

        (1..19).forEach { number ->
            world.provider.deleteElsewhere(song(number))
            advanceTimeBy(5.seconds)
        }
        assertEquals(listings, world.provider.listCount)
        // The feed is read every SETTLE_TIME, so the first read finding nothing comes within twice that of the last change.
        advanceTimeBy(SETTLE_TIME * 2 + MARGIN * 2)

        assertEquals(20, world.local.files.size)
        val outcome = (world.stateHolder.value as SyncState.Connected).lastOutcome
        assertEquals(19, assertIs<SyncOutcome.DeletionsNeedConfirmation>(outcome).count)
        val listingsOfTheRun = world.provider.listCount
        advanceTimeBy(1.hours)
        assertEquals(listingsOfTheRun, world.provider.listCount)
    }

    @Test
    fun `an upload going on elsewhere for minutes is followed in a few runs`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()
        backgroundScope.launch {
            (2..401).forEach { number ->
                world.provider.writeElsewhere(song(number), TWO)
                delay(0.5.seconds)
            }
        }

        advanceTimeBy(200.seconds + SETTLE_TIME * 2 + MARGIN * 2)

        assertTrue(world.runs.count <= 4, "${world.runs.count} runs")
        assertEquals(401, world.local.files.size)
    }

    @Test
    fun `songs edited elsewhere a while apart each arrive at once`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(BURST_WINDOW + MARGIN)
        world.provider.writeElsewhere(song(3), TWO)
        advanceTimeBy(AUTOMATIC_RUN_DELAY / 2)

        assertEquals(3, world.runs.count)
        assertEquals(setOf(song(1), song(2), song(3)), world.local.files.keys)
    }

    @Test
    fun `a deletion that never stops is carried by a run once the wait reaches its cap`() = runTest {
        val world = world(localFiles = (1..200).associate { song(it) to ONE })
        world.synchronizeAndWatch()
        backgroundScope.launch {
            (1..150).forEach { number ->
                world.provider.deleteElsewhere(song(number))
                delay(10.seconds)
            }
        }

        advanceTimeBy(SETTLE_CAP - MARGIN)
        assertEquals(1, world.runs.count)
        advanceTimeBy(MARGIN * 3)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `a run asked for during the wait carries the deletion and no other follows`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        world.synchronizeAndWatch()
        world.provider.deleteElsewhere(song(2))
        advanceTimeBy(SETTLE_TIME / 2)

        world.scheduler.synchronize(SyncDeletionPolicy.ASK)
        advanceTimeBy(1.hours)

        assertEquals(2, world.runs.count)
        assertEquals(setOf(song(1)), world.local.files.keys)
    }

    @Test
    fun `leaving the front during the wait starts no run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        val watching = world.synchronizeAndWatch()
        world.provider.deleteElsewhere(song(2))
        advanceTimeBy(SETTLE_TIME / 2)

        watching.cancel()
        advanceTimeBy(1.hours)

        assertEquals(1, world.runs.count)
    }

    @Test
    fun `a disconnect during the wait starts no run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        world.synchronizeAndWatch()
        world.provider.deleteElsewhere(song(2))
        advanceTimeBy(SETTLE_TIME / 2)

        world.scheduler.stopForConnectionChange()
        advanceTimeBy(1.hours)

        assertEquals(1, world.runs.count)
    }

    @Test
    fun `a feed that cannot be read during the wait is not taken for a quiet one`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        world.synchronizeAndWatch()
        world.provider.deleteElsewhere(song(2))
        runCurrent()
        world.provider.onChangesSince = { throw SyncNetworkException("Offline") }

        advanceTimeBy(SETTLE_CAP - MARGIN)
        assertEquals(1, world.runs.count)
        world.provider.onChangesSince = {}
        advanceTimeBy(MARGIN * 3)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `this device’s own upload under another spelling brings no run`() = runTest {
        val world = world(localFiles = mapOf(song("Song") to ONE), remoteFiles = mapOf(song("song") to ONE), ignoresCase = true)
        world.synchronizeAndWatch()

        world.local.files[song("Song")] = TWO
        world.scheduler.synchronize(SyncDeletionPolicy.ASK)
        advanceTimeBy(1.hours)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `another device’s deletion under another spelling is brought over`() = runTest {
        val world = world(
            localFiles = mapOf(song(1) to ONE, song("Song") to TWO),
            remoteFiles = mapOf(song(1) to ONE, song("song") to TWO),
            ignoresCase = true,
        )
        world.synchronizeAndWatch()

        world.provider.deleteElsewhere(song("song"))
        advanceTimeBy(SETTLE_TIME + MARGIN * 2)

        assertEquals(2, world.runs.count)
        assertEquals(setOf(song(1)), world.local.files.keys)
    }

    @Test
    fun `another device’s preferences bring a run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()

        world.provider.writeDocumentElsewhere(
            name = SyncedPreferencesDocument.FILE_NAME,
            bytes = FolderDocumentJson.encode(JsonObject(mapOf("tagColors" to JsonObject(mapOf("Rock" to JsonPrimitive(3)))))),
        )
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `another device’s preferences are not lost to a failed download`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()
        world.provider.onDownloadDocument = {
            world.provider.onDownloadDocument = {}
            throw SyncNetworkException("Offline")
        }

        world.provider.writeDocumentElsewhere(
            name = SyncedPreferencesDocument.FILE_NAME,
            bytes = FolderDocumentJson.encode(JsonObject(mapOf("tagColors" to JsonObject(mapOf("Rock" to JsonPrimitive(3)))))),
        )
        advanceTimeBy(1.minutes)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `a feed change to an oversized preferences document schedules a run and keeps watching`() = runTest {
        val lines = mutableListOf<String>()
        val world = world(localFiles = mapOf(song(1) to ONE), logger = { lines += it })
        world.synchronizeAndWatch()

        world.provider.writeDocumentElsewhere(name = SyncedPreferencesDocument.FILE_NAME, bytes = "not read".encodeToByteArray())
        world.provider.oversizedDocuments += SyncedPreferencesDocument.FILE_NAME
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
        assertTrue(lines.none { it.startsWith("Stopped watching") }, lines.toString())
    }

    @Test
    fun `a preferences download that keeps failing is tried again less and less often`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()
        var downloads = 0
        world.provider.onDownloadDocument = {
            downloads++
            throw SyncNetworkException("Offline")
        }

        world.provider.writeDocumentElsewhere(
            name = SyncedPreferencesDocument.FILE_NAME,
            bytes = FolderDocumentJson.encode(JsonObject(mapOf("tagColors" to JsonObject(mapOf("Rock" to JsonPrimitive(3)))))),
        )
        advanceTimeBy(30.minutes)

        // Tried at once, then after 2 s, 30 s, 1, 2, and every 5 minutes: ten times in half an hour, not sixty.
        assertEquals(10, downloads)
    }

    @Test
    fun `the shared links’ registry - written by the run’s own step or a share elsewhere - brings no run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        // A copy the run's step builds again and records after its listing, which the feed then reports.
        world.provider.share(sharedEntry(shareId = "songshare0000001", kind = SharedLinkKind.SONG, fileName = song(1).name))
        world.synchronizeAndWatch()
        assertNotNull(world.provider.registry().links.single().built)
        advanceTimeBy(1.hours)
        assertEquals(1, world.runs.count)

        world.provider.share(sharedEntry(shareId = "songshare0000002", kind = SharedLinkKind.SONG, fileName = song(1).name))
        advanceTimeBy(1.hours)

        assertEquals(1, world.runs.count)
    }

    @Test
    fun `a share stopped elsewhere leaves the shared links’ list without a run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.provider.share(sharedEntry(shareId = "songshare0000001", kind = SharedLinkKind.SONG, fileName = song(1).name))
        world.synchronizeAndWatch()
        assertEquals(listOf("songshare0000001"), mirrorOf(world.sharedLinks).links.map { it.shareId })

        world.provider.writeDocumentElsewhere(SharedLinksFormat.NAME, SharedLinksFormat.encode(SharedLinksDocument()).encodeToByteArray())
        advanceTimeBy(1.hours)

        assertEquals(emptyList(), mirrorOf(world.sharedLinks).links)
        assertEquals(1, world.runs.count)
    }

    @Test
    fun `this device’s own uploads bring no run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE, song(2) to TWO))
        world.synchronizeAndWatch()

        advanceTimeBy(1.hours)

        assertEquals(1, world.runs.count)
    }

    @Test
    fun `a change while the run is going is brought over by the run after it`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.provider.onUpload = { world.provider.writeElsewhere(song(2), TWO) }
        world.synchronizeAndWatch()
        world.provider.onUpload = {}

        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    @Test
    fun `an unreachable feed is asked again later`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()
        world.provider.onChangesSince = {
            world.provider.onChangesSince = {}
            throw SyncNetworkException("Offline")
        }

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(1.minutes)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    @Test
    fun `a wait that reached the service starts the retries over`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        val offline: suspend () -> Boolean = { throw SyncNetworkException("Offline") }
        world.provider.awaitAnswers.addAll(listOf(offline, offline, { false }, offline))
        world.synchronizeAndWatch()
        world.provider.writeElsewhere(song(2), TWO)

        // Two failures wait 2 and 30 seconds; after the quiet answer, the next one waits 2 seconds again, not a minute.
        advanceTimeBy(40.seconds)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `a poll the service held and then lost is asked again at once`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.provider.awaitAnswers.add {
            delay(5.minutes)
            throw SyncNetworkException("The server closed the connection.")
        }
        world.synchronizeAndWatch()
        advanceTimeBy(1.minutes)

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(4.minutes + AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    /** Safari drops a silent request at about a minute: such a poll was held, and the link carried it. */
    @Test
    fun `a poll lost after most of a minute is asked again at once`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.provider.awaitAnswers.add {
            delay(50.seconds)
            throw SyncNetworkException("The browser gave up on the request.")
        }
        world.synchronizeAndWatch()
        advanceTimeBy(30.seconds)

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(20.seconds + AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `a poll lost soon after it was sent is asked again after a moment and less often while it keeps failing`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        val refused: suspend () -> Boolean = {
            delay(10.seconds)
            throw SyncNetworkException("Connection refused.")
        }
        world.provider.awaitAnswers.addAll(listOf(refused, refused))
        world.synchronizeAndWatch()

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(11.seconds)

        assertEquals(1, world.runs.count)
        assertEquals(1, world.provider.awaitCount)

        advanceTimeBy(2.seconds)

        assertEquals(2, world.provider.awaitCount)

        advanceTimeBy(10.seconds + 29.seconds)

        assertEquals(1, world.runs.count)

        advanceTimeBy(2.seconds)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `a feed listing that keeps failing after a held poll still waits longer and longer`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.provider.awaitAnswers.add {
            delay(5.minutes)
            throw SyncNetworkException("The server closed the connection.")
        }
        world.synchronizeAndWatch()
        world.provider.writeElsewhere(song(2), TWO)
        var listings = 0
        world.provider.onChangesSince = {
            listings++
            throw SyncNetworkException("Offline")
        }

        advanceTimeBy(30.minutes)

        // After the held poll at 301 s, then after 2 s, 30 s, 1, 2, and every 5 minutes: nine in half an hour.
        assertEquals(9, listings)
    }

    @Test
    fun `the feed is asked again as soon as the device is back online`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.provider.awaitAnswers.add { throw SyncNetworkException("Offline") }
        world.synchronizeAndWatch()
        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(5.seconds)

        world.connectivity.reconnect()
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    @Test
    fun `a cursor the service no longer takes brings a run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()
        world.provider.onChangesSince = { throw IllegalStateException("reset") }

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(AUTOMATIC_RUN_DELAY + MARGIN)

        assertEquals(2, world.runs.count)
    }

    @Test
    fun `nothing is watched after a stopped run`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch()
        world.provider.onList = { world.scheduler.cancel() }
        world.scheduler.synchronize(SyncDeletionPolicy.ASK)
        runCurrent()
        world.provider.onList = {}
        val awaits = world.provider.awaitCount

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(1.hours)

        assertEquals(2, world.runs.count)
        assertEquals(awaits, world.provider.awaitCount)
    }

    @Test
    fun `a change made while the app was away is carried by the run of its return alone`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch().cancel()
        world.provider.writeElsewhere(song(2), TWO)
        // The run is held before it takes its lock, as a run on another thread can be, while the watcher goes ahead.
        val gate = CompletableDeferred<Unit>()
        world.provider.onIsConnected = { gate.await() }

        world.scheduler.synchronizeOnReturn()
        world.scope.backgroundScope.launch { world.watcher.watch() }
        runCurrent()
        world.provider.onIsConnected = {}
        gate.complete(Unit)
        advanceTimeBy(1.hours)

        assertEquals(2, world.runs.count)
        assertContentEquals(TWO, world.local.files[song(2)])
    }

    @Test
    fun `nothing is watched once the watching is cancelled`() = runTest {
        val world = world(localFiles = mapOf(song(1) to ONE))
        world.synchronizeAndWatch().cancel()

        world.provider.writeElsewhere(song(2), TWO)
        advanceTimeBy(1.hours)

        assertEquals(1, world.runs.count)
    }

    private class World(
        val scope: TestScope,
        val scheduler: SyncRunScheduler,
        val watcher: SyncRemoteWatcher,
        val runs: RunCounter,
        val provider: FakeSyncProvider,
        val local: FakeLibraryFileLocalSource,
        val connectivity: FakeConnectivityMonitor,
        val sharedLinks: FakeSharedLinksLocalSource,
        val stateHolder: SyncStateHolder,
    ) {

        /** A first run, then the watching the app does while in front, for as long as the test lasts. */
        fun synchronizeAndWatch(): Job {
            scheduler.synchronize(SyncDeletionPolicy.ASK)
            scope.advanceTimeBy(MARGIN)
            return scope.backgroundScope.launch { watcher.watch() }.also { scope.runCurrent() }
        }
    }

    private fun TestScope.world(
        localFiles: Map<SyncKey, ByteArray>,
        remoteFiles: Map<SyncKey, ByteArray> = emptyMap(),
        ignoresCase: Boolean = false,
        logger: Logger = Logger.Standard,
    ): World {
        val environment = testEnvironment(logger = logger)
        val connectivityMonitor = FakeConnectivityMonitor()
        val runs = RunCounter()
        val provider = FakeSyncProvider(files = remoteFiles, account = TEST_ACCOUNT, ignoresCase = ignoresCase)
        val syncProviders = SyncProviders(listOf(provider)) { provider.id }
        val sharedLinks = FakeSharedLinksLocalSource()
        val stateHolder = SyncStateHolder(Logger.Standard).apply {
            update { SyncState.Connected(account = TEST_ACCOUNT, progress = null, lastSyncedAt = null, lastOutcome = null) }
        }
        val userPreferencesRepository = FakeUserPreferencesRepository()
        val libraryFileLocalSource = FakeLibraryFileLocalSource(files = localFiles)
        val folderDocument = preferencesDocument(libraryFileLocalSource, userPreferencesRepository)
        val steps = sharedCopySteps(library = libraryFileLocalSource, environment = environment, localSource = sharedLinks)
        val runner = SyncRunner(
            syncProviders = syncProviders,
            engine = DataSyncModule.syncEngine(
                libraryFileLocalSource = libraryFileLocalSource,
                libraryFileLock = LibraryFileLock(),
                createdFiles = libraryFileLocalSource.createdFiles,
                setlistComparison = NoSetlistComparison,
                userPreferencesRepository = userPreferencesRepository,
                imageRepository = RecordingImageRepository(),
                recentlyDeletedRepository = FakeRecentlyDeletedRepository(),
                folderDocument = folderDocument,
                logger = Logger.Standard,
            ),
            folderDocument = folderDocument,
            steps = steps,
            indexStore = SyncIndexStore(FakeSyncIndexLocalSource(onLoadIndex = runs::onLoadIndex), libraryFileLocalSource.createdFiles, environment),
            libraryRefresher = SyncLibraryRefresher(LibrarySyncObserver(RecordingSongRepository(), RecordingSetlistRepository(), RecordingStyleRepository(), RecordingSongNotesRepository(), RecordingImageRepository()), environment),
            stateHolder = stateHolder,
            environment = environment,
        )
        val scheduler = SyncRunScheduler(
            runner = runner,
            stateHolder = stateHolder,
            libraryChanges = LibraryChanges(),
            folderDocument = folderDocument,
            steps = steps,
            connectivityMonitor = connectivityMonitor,
            environment = environment,
        )
        runCurrent()
        return World(
            scope = this,
            scheduler = scheduler,
            watcher = SyncRemoteWatcher(
                runner = runner,
                scheduler = scheduler,
                connectivityMonitor = connectivityMonitor,
                folderDocument = folderDocument,
                steps = steps,
                environment = environment,
            ),
            runs = runs,
            provider = provider,
            local = libraryFileLocalSource,
            connectivity = connectivityMonitor,
            sharedLinks = sharedLinks,
            stateHolder = stateHolder,
        )
    }

    private companion object {
        val ONE = "One".encodeToByteArray()
        val TWO = "Two".encodeToByteArray()

        /** Room for a run's own steps, well inside the shortest delay. */
        val MARGIN = 1.seconds
    }
}
