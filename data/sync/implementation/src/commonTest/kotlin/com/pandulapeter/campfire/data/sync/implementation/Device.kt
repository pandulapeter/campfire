/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.sync.implementation.run.folded
import com.pandulapeter.campfire.data.sync.implementation.shared.FakeSharedCopyContents
import com.pandulapeter.campfire.data.sync.implementation.shared.FakeSharedLinksLocalSource
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksFormat
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopyBuilder
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedCopySync
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksJournal
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksJournalApplier
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksMirror
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksRegistry
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksRepositoryImpl
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRunEndingException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.random.Random
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.TimeSource

/**
 * One device connected to a cloud folder that other devices share: its library, the index its runs keep, and, where a
 * test gives it [preferences], the synced part of those settled after every completed run the way `SyncRunner` does it.
 * Its shared links' mirror and journal are [sharedLinks], and every completed run brings the shared copies up to date
 * after the preferences, as [buildNumber] builds them, as `SyncRunner` does; [sharing] is what the app's sharing actions
 * and its notes of renames and deletions go through, over the same mirror and journal. Its file system compares names by
 * [naming], and [clock] is its own time, which it dates shares and the files it writes by. What sync logs goes to [logger].
 * Its version of the app syncs [collections]: with the private notes among them it has a [DeviceNotes] per process, which
 * every run goes through as the app's do, and without them it is an older version, until [update].
 */
internal class Device(
    files: Map<SyncKey, ByteArray> = emptyMap(),
    val preferences: FakeUserPreferencesRepository? = null,
    naming: FileSystemNaming = FileSystemNaming.EXACT,
    clock: Clock = Clock.System,
    private val logger: Logger = Logger.Standard,
    collections: SyncCollections = LibraryCollections.all,
) {

    var collections = collections
        private set

    val hasNotes get() = LibraryCollections.NOTES in collections

    val library = FakeLibraryFileLocalSource(files, naming = naming, clock = clock)
    private val lock = LibraryFileLock()

    /** This process's private notes, read again by the next one. */
    var notes = newNotes()
        private set

    private fun newNotes() = DeviceNotes(library, lock, logger)
    private val preferencesSync = preferences?.let { preferencesDocument(library, it) }
    private val createdFiles = library.createdFiles.apply { isRecording = false }

    /** What the last run left, whose [SyncIndexDocument.settledMarks] are forgotten as the next one starts: until then a test may kill the process that wrote it. */
    private var index = SyncIndexDocument()

    val sharedLinks = FakeSharedLinksLocalSource()
    val sharedContents = FakeSharedCopyContents()
    var buildNumber = 1

    /**
     * What the open editor's unsaved text names, which sync keeps as it keeps what the songs name, read when a run's
     * deletions look, as `ImageRepository.withImagesKept` hands it over, so a change during a run counts.
     */
    var heldPictures = emptySet<String>()

    /** What the songs deleted here that can still be restored name, null where that is unknown; read as [heldPictures] is. */
    var restorablePictures: Set<String>? = emptySet()

    /** Whether a run's shared-copy step is under way, which holds the journal's lock that every stop takes too. */
    var isSettlingSharedCopies = false
        private set

    /** Whether the last run's shared-copy step settled every copy. */
    var areSharedCopiesSettled = true
        private set

    /** The parent of what a sharing action starts without waiting for it, which [awaitBackground] waits for. */
    private val background = SupervisorJob()

    /**
     * What the mirror, the journal, and the sharing actions use. Unconfined, so that what a sharing action applies
     * without waiting (`SharedLinksJournalApplier.applySoon`) runs in the caller's turn, as a test can replay it, up to
     * its first request that suspends (any of Google Drive's), after which [awaitBackground] lets it finish.
     */
    private val environment = SyncEnvironment(
        context = Dispatchers.Unconfined + background,
        timeSource = TimeSource.Monotonic,
        clock = clock,
        computation = Dispatchers.Unconfined,
        logger = logger,
    )

    private val mirror = SharedLinksMirror(sharedLinks, environment)
    private val registry = SharedLinksRegistry(mirror, environment)
    private val sharedLinksJournal = SharedLinksJournal(sharedLinks, environment)
    private var sharingRepository: SharedLinksRepositoryImpl? = null
    private var sharingProvider: SyncProvider? = null

    /** Each cloud's stored connection, and the provider of the process running now over it. */
    private val connections = mutableMapOf<TestCloud, () -> SyncProvider>()
    private val providers = mutableMapOf<TestCloud, SyncProvider>()

    /** The clouds of the in-memory folders the tests hand over as they are, by folder. */
    private val fakeClouds = mutableMapOf<FakeSyncProvider, FakeCloud>()

    private fun cloudOf(provider: FakeSyncProvider) = fakeClouds.getOrPut(provider) { FakeCloud(provider) }

    /** This process's provider for [cloud], connecting first where the device never has. */
    private fun providerFor(cloud: TestCloud) = providers.getOrPut(cloud) { connections.getOrPut(cloud) { cloud.connect { collections } }() }

    /** The hashes sent of a document since the index had it as [over], whatever came of them but a refusal. */
    private class Sent(val over: Pair<String, String>, val hashes: MutableSet<String> = mutableSetOf())

    /** By folded key, noted by this device itself, so that a run that fails to does not go unseen. */
    private val sent = mutableMapOf<SyncKey, Sent>()

    private val SyncIndexEntry.pair get() = localHash to remoteRevision

    private fun notingSent(provider: SyncProvider): SyncFolder {
        val before = index.toIndex(collections).entries.associate { (key, entry) -> key.folded() to entry.pair }
        return object : SyncFolder by provider {
            override suspend fun upload(kind: SyncCollection, name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
                val key = SyncKey(kind, name).folded()
                val noted = before[key]?.let { pair -> sent[key]?.takeIf { it.over == pair } ?: Sent(pair).also { sent[key] = it } }
                val isNew = noted?.hashes?.add(localContentHash(bytes)) == true
                return try {
                    provider.upload(kind, name, bytes, expectedRevision)
                } catch (exception: Exception) {
                    if (isNew && exception !is CancellationException && exception !is SyncNetworkException) noted.hashes.remove(localContentHash(bytes))
                    throw exception
                }
            }
        }
    }

    /**
     * The sharing actions against [cloud], connected; one repository per device's process, as the app has one, built
     * again over a new process's provider.
     */
    fun sharing(cloud: TestCloud) = providerFor(cloud).let { provider ->
        sharingRepository?.takeIf { sharingProvider === provider } ?: newSharing(provider).also {
            sharingRepository = it
            sharingProvider = provider
        }
    }

    private fun newSharing(provider: SyncProvider) = SharedLinksRepositoryImpl(
        syncProviders = SyncProviders(listOf(provider)) { provider.id },
        stateHolder = SyncStateHolder(logger).apply {
            update { SyncState.Connected(account = TEST_ACCOUNT.copy(providerId = provider.id), progress = null, lastSyncedAt = null, lastOutcome = null) }
        },
        mirror = mirror,
        registry = registry,
        journal = sharedLinksJournal,
        journalApplier = SharedLinksJournalApplier(sharedLinksJournal, registry, environment),
        environment = environment,
        builder = SharedCopyBuilder(library, sharedContents),
        contents = sharedContents,
        libraryFileLocalSource = library,
    )

    /** Waits for what the sharing actions started without waiting, so that nothing of this device's runs on unseen. */
    suspend fun awaitBackground() {
        while (true) {
            // The repositories' own scopes are the children, and what they launch theirs.
            val running = background.children.flatMap { it.children }.toList()
            if (running.isEmpty()) return
            running.forEach { it.join() }
        }
    }

    /**
     * Whether [bytes] under [key] is no change of the user's: what the last run left there, or that setlist given a day,
     * over an index that knows everything it moved.
     */
    fun isAsLastRunLeft(key: SyncKey, bytes: ByteArray) = !index.isRunInProgress && isAsIndexed(key, bytes)

    /** Whether [bytes] under [key] are what the index has, with nothing else [sent] from here since. */
    fun isAsIndexed(key: SyncKey, bytes: ByteArray): Boolean {
        val hashes = listOf(bytes, DayBlindSetlistComparison.withoutDate(bytes)).map(::localContentHash)
        return index.toIndex(collections).any { (other, entry) -> other.folded() == key.folded() && entry.localHash in hashes && sent[key.folded()]?.takeIf { it.over == entry.pair }?.hashes.orEmpty().all { it == hashes.first() } }
    }

    /** The files marked as its user's that the last run did not settle. */
    suspend fun marksLeft() = createdFiles.marks().filter { (key, generation) -> index.settledMarks[key] != generation }.keys

    /** The library by file name, as text. */
    val contents get() = library.files.entries.associate { (key, bytes) -> key.name to bytes.decodeToString() }

    /** A run that must complete, after which the index is kept and the synced preferences and shared copies settled. */
    suspend fun sync(cloud: TestCloud, deletionPolicy: SyncDeletionPolicy = SyncDeletionPolicy.ASK) {
        assertIs<SyncEngine.Result.Completed>(attempt(cloud, deletionPolicy))
    }

    suspend fun sync(cloud: FakeSyncProvider, deletionPolicy: SyncDeletionPolicy = SyncDeletionPolicy.ASK) = sync(cloudOf(cloud), deletionPolicy)

    suspend fun attempt(cloud: FakeSyncProvider, deletionPolicy: SyncDeletionPolicy) = attempt(cloudOf(cloud), deletionPolicy)

    /**
     * A run however it ends, keeping the index the way `SyncRunner` does: a completed run's, with the synced preferences
     * and the shared copies settled after it, and otherwise the last one the engine reported, so that a run that stops,
     * fails or asks first keeps the files it did move. Every index the run reported is kept in [writtenIndexes] as well.
     * [survivesEnd] is asked at the end of a completed run whether the process gets to what the app does after it.
     */
    suspend fun attempt(
        cloud: TestCloud,
        deletionPolicy: SyncDeletionPolicy,
        survivesEnd: () -> Boolean = { true },
    ): SyncEngine.Result {
        suspend fun run() = run(cloud, deletionPolicy).also { if (it is SyncEngine.Result.Completed && !survivesEnd()) notes.die() }
        return if (hasNotes) notes.duringRun { run() } else run()
    }

    private suspend fun run(cloud: TestCloud, deletionPolicy: SyncDeletionPolicy): SyncEngine.Result {
        var reported: () -> SyncIndexDocument = index.let { stored -> { stored } }
        val wasCutOff = index.isRunInProgress
        var isCutOff = wasCutOff
        writtenIndexes.clear()
        createdFiles.isRecording = true
        createdFiles.forget(index.settledMarks)
        writtenIndexes += index
        reportedIndexes.clear()
        reportedIndexes += index
        val result = try {
            synchronize(
                local = library,
                provider = notingSent(providerFor(cloud)),
                document = index,
                setlistComparison = DayBlindSetlistComparison,
                lock = lock,
                heldPictures = { heldPictures },
                restorablePictures = { restorablePictures },
                onLocalFileChanged = { notes.onFileChanged(it) },
                collections = collections,
                onIndexChanged = { snapshot ->
                    reported = snapshot
                    writtenIndexes += snapshot()
                    reportedIndexes += snapshot()
                },
                onTransfersStarting = { snapshot ->
                    reported = snapshot
                    // Saved before anything moves, whatever else is.
                    writtenIndexes.clear()
                    writtenIndexes += snapshot().markedAsRunning(isAutomatic = true)
                    isCutOff = true
                },
                deletionPolicy = deletionPolicy,
                accountId = accountIdOf(cloud),
                logger = logger,
            )
        } catch (throwable: Throwable) {
            val isRefused = throwable is SyncRunEndingException && throwable !is SyncNetworkException
            index = reported().markedAsEnded(if (isRefused) wasCutOff else isCutOff)
            throw throwable
        }
        when (result) {
            is SyncEngine.Result.DeletionsNeedConfirmation -> index = reported().markedAsEnded(wasCutOff)
            is SyncEngine.Result.Completed -> settle(cloud, result)
        }
        return result
    }

    /**
     * The indexes the last [attempt] could have left on disk: the one it started from, as marked once anything was to move,
     * and every one it reported since, any of which `SyncRunner`'s throttled writer may have been the last to save.
     */
    private val writtenIndexes = mutableListOf<SyncIndexDocument>()

    /** The index the last [attempt] started from and every one it reported, whether or not one written since replaced it. */
    private val reportedIndexes = mutableListOf<SyncIndexDocument>()

    /**
     * The app killed during or right after the last [attempt], before it wrote the index it ended with: what the next
     * launch finds is one of the [writtenIndexes], picked by [random], its run marked as still going once anything was to
     * move, in a process of its own over the stored connections. [isKilledBeforeForgetting] is a process that ended between that write and the
     * removal of the marks it had settled.
     */
    fun killed(random: Random, isKilledBeforeForgetting: Boolean = false) {
        index = writtenIndexes.random(random)
        if (isKilledBeforeForgetting) index = index.copy(settledMarks = emptyMap())
        restarted()
    }

    /** The app closed and opened again between two runs: a process of its own over the stored connections. */
    fun restarted() {
        providers.clear()
        reopenNotes()
    }

    /** What the next process reads of the private notes, and tidies, without the rest of one. */
    fun reopenNotes() {
        notes.die()
        notes = newNotes()
    }

    /** The app is updated to a version with the private notes, by a process of its own. */
    fun update() {
        collections = COLLECTIONS_WITH_NOTES
        restarted()
    }

    /**
     * The preferences and the shared copies after a completed run, failing as `SyncRunner`'s steps fail: what ends a run
     * ends it with the engine's index kept, and anything else is that step's problem alone.
     */
    private suspend fun settle(cloud: TestCloud, completed: SyncEngine.Result.Completed) {
        val unchanged = preferencesSync?.unchangedIn(index, accountIdOf(cloud), completed.documentRevisions)
        val heldFiles = index.takeIf { it.accountId == accountIdOf(cloud) }?.toIndex(collections).orEmpty().keys
        // Whatever went out before, a completed run left the two sides in step.
        completed.index.toIndex(collections).forEach { (key, entry) ->
            if (key.name !in completed.summary.failed && library.files[key]?.let(::localContentHash) == entry.localHash) sent -= key.folded()
        }
        index = completed.index
        val settled = afterRun {
            preferencesSync?.synchronize(
                provider = providerFor(cloud),
                base = completed.index.syncedPreferences,
                unchanged = unchanged,
                keptFileNames = completed.summary.failed,
                heldFiles = heldFiles,
                onLocalSettled = {},
            )
        }
        isSettlingSharedCopies = true
        areSharedCopiesSettled = try {
            afterRun {
                SharedCopySync(
                libraryFileLocalSource = library,
                contents = sharedContents,
                builder = SharedCopyBuilder(library, sharedContents),
                registry = registry,
                mirror = mirror,
                journal = sharedLinksJournal,
                logger = logger,
                buildNumber = buildNumber,
            ).synchronize(
                folder = providerFor(cloud),
                index = completed.index.toIndex(collections),
                sharedFiles = completed.sharedFiles,
                registryRevision = completed.documentRevisions[SharedLinksFormat.NAME],
            )
            } ?: false
        } finally {
            isSettlingSharedCopies = false
        }
        val withBase = settled?.let { preferencesSync?.withBase(completed.index, it.document) } ?: completed.index
        index = withBase.copy(syncedPreferencesRevision = settled?.revision, lastSyncedAt = 1)
    }

    /** What a step after a completed run answers, or null where it failed short of ending the run. */
    private suspend fun <T> afterRun(step: suspend () -> T): T? = try {
        step()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: SyncRunEndingException) {
        throw exception
    } catch (exception: Exception) {
        crashOf(exception)?.let { throw it }
        null
    }

    /** Disconnecting and connecting the same account again, which forgets the index, the mirror, and the journal. */
    suspend fun reconnect() {
        index = SyncIndexDocument()
        createdFiles.isRecording = false
        createdFiles.clear()
        connections.clear()
        providers.clear()
        mirror.clear()
        sharedLinksJournal.clear()
    }

    /** What the index says the last run saw, by path: what a round of runs changed besides the files. */
    val indexState get() = index.toIndex(collections).entries.associate { (key, entry) -> key.path to entry.toString() }

    /**
     * The songs, setlists, and other documents the index knew at any point of the last [attempt]: when it started, and in every index it
     * reported since. What the deletion guard measures a run's deletions against.
     */
    val documentIndexKeysOfLastAttempt get() = reportedIndexes.flatMapTo(mutableSetOf()) { written -> written.toIndex(collections).keys.filter { it.kind.isDocument } }

    /** What the app's rename and deletion of a shared item leave for the next run. */
    suspend fun journal(entry: SharedLinksJournal.Entry) = sharedLinksJournal.append(listOf(entry))

    /** A run whatever it comes to; only [sync] keeps what a completed one leaves. */
    suspend fun syncResult(cloud: TestCloud, deletionPolicy: SyncDeletionPolicy) = synchronize(
        local = library,
        provider = providerFor(cloud),
        document = index,
        setlistComparison = DayBlindSetlistComparison,
        lock = lock,
        deletionPolicy = deletionPolicy,
        accountId = accountIdOf(cloud),
        collections = collections,
    )

    /** The same person's account on whichever service [cloud] is, filed as [ACCOUNT_ID] is on Dropbox. */
    private fun accountIdOf(cloud: TestCloud) = "${cloud.id.id}:${ACCOUNT_ID.substringAfter(':')}"
}
