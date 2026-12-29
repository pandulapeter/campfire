/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.sync.implementation.scheduling

import com.pandulapeter.campfire.data.model.isOutOfSpace
import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexStore
import com.pandulapeter.campfire.data.sync.implementation.SyncStateHolder
import com.pandulapeter.campfire.data.sync.implementation.merge.MergedFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.index.indexKey
import com.pandulapeter.campfire.data.sync.implementation.run.SyncEngine
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProviders
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRunEndingException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import org.koin.core.annotation.Single
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.TimeMark

/**
 * Carries out one run at a time: the engine over the connected provider's folder, then the app's [folderDocument] and
 * [steps], with the index written before anything moves, close behind the run and at its end, and the state told how it
 * went.
 */
@Single
internal class SyncRunner(
    private val syncProviders: SyncProviders,
    private val engine: SyncEngine,
    private val folderDocument: MergedFolderDocument<*>,
    private val steps: SyncRunSteps,
    private val indexStore: SyncIndexStore,
    private val libraryRefresher: SyncLibraryRefresher,
    private val stateHolder: SyncStateHolder,
    private val environment: SyncEnvironment,
) {

    /** Nothing launched here may close the app, see [SyncEnvironment.scopeFor]. */
    private val scope = environment.scopeFor("sync")

    /** One run at a time: two of them over the same files would each undo half of what the other did. */
    private val mutex = Mutex()

    /** The periodic index write and when it was last made: of the runner rather than of a run, as they always were. */
    private var indexWriteJob: Job? = null
    private var lastIndexWrite: TimeMark? = null

    /**
     * The question the last run ended with, which the next run's answer answers: the state's copy is cleared as a run is
     * started, before this one takes it. Taken by every run, so an answer never reaches past the run that follows its
     * question; in memory only, since the question is not shown again after the process ends.
     */
    private var openQuestion: SyncEngine.Result.DeletionsNeedConfirmation? = null

    private val _watchPoint = MutableStateFlow<SyncWatchPoint?>(null)

    /**
     * Where [SyncRemoteWatcher] watches the folder from: set by a run that completed, and cleared as soon as one starts,
     * since its own writes would read as another device's, and by a disconnect. Any other ending leaves it cleared, which
     * keeps a run the user stopped, or one waiting for an answer about deletions, from being started again by the feed.
     */
    val watchPoint = _watchPoint.asStateFlow()

    fun forgetWatchPoint() {
        _watchPoint.value = null
    }

    /** Runs [block] under the run lock, so that no run is halfway through anything while it goes. */
    suspend fun <T> withRunLock(block: suspend () -> T): T = mutex.withLock { block() }

    /**
     * The whole of a run, including the index read and write before anything moves: everything from the moment the progress is
     * put on screen has to be inside the try, because the only way off any other path is with the progress still
     * showing and no way left to stop or restart it. Stopping a run during an opening write did exactly that.
     *
     * Answers whether the run completed asking for one more ([SyncEngine.Result.Completed.asksForFollowUp]).
     */
    suspend fun run(deletionPolicy: SyncDeletionPolicy, isAutomatic: Boolean): Boolean {
        var asksForFollowUp = false
        // No check for the lock being taken: a run asked for while the previous one is still clearing up waits for
        // it rather than being dropped, which is what "stop, then start again" looks like from the settings screen.
        // Two runs at once are prevented by syncJob in startRun().
        mutex.withLock {
            val provider = try {
                syncProviders.connected()
            } catch (exception: LibraryStorageException) {
                // Outside the run's own try below, so a failure here would reach the scope's handler with nothing on
                // screen. A successful read is cached, but a failed credentials write clears it for the next one.
                environment.logger.log("Could not read the stored sync credentials: ${exception.message}")
                stateHolder.updateConnected { it.copy(progress = null, lastOutcome = SyncOutcome.Failure(SyncFailureReason.STORAGE)) }
                return@withLock
            } ?: run {
                // The credentials are gone while the screen still shows the account - a disconnect that did not get to
                // the end, a storage that lost them. Saying so is the only way the user gets a button that works.
                stateHolder.updateConnected { SyncState.ConnectionFailed(it.account.providerId, SyncFailureReason.AUTHORIZATION, isStored = false) }
                return@withLock
            }
            // Changed in place rather than rebuilt from a copy read before, which would write over what the account refresh
            // or the moved library note put there meanwhile, and read again after: a state no longer connected runs nothing.
            stateHolder.updateConnected { it.copy(progress = SyncProgress(), lastOutcome = null) }
            val connected = stateHolder.value as? SyncState.Connected ?: return@withLock
            environment.logger.log("Sync: run started (${if (isAutomatic) "automatic" else "asked for"}, $deletionPolicy)")
            val answeredQuestion = openQuestion.also { openQuestion = null }
            _watchPoint.value = null
            // What the engine has reported so far, which is what an interrupted run writes on its way out: the files
            // it did transfer stay known, and only the rest look unsynced next time.
            var latestIndex: (() -> SyncIndexDocument)? = null
            var hasFinishedOperations = false
            // Whether a run cut short here leaves something no index knows of: what it was moving, or what one before it was.
            var isCutOff = false
            var wasCutOff = false
            // Held up to the last refresh, which reads the songs naming the pictures the run brought in before them.
            libraryRefresher.duringRun {
                try {
                    libraryRefresher.awaitFirstRead()
                    // Taken over before the marker is written, so that an index filed under the key an earlier version used
                    // is under the current one from the first write of this run, however the run ends.
                    val document = indexStore.load().adoptedBy(connected.account)
                    latestIndex = { document }
                    wasCutOff = document.isRunInProgress
                    isCutOff = wasCutOff
                    val result = engine.synchronize(
                        provider = provider,
                        document = document,
                        accountId = connected.account.indexKey(),
                        onProgress = { progress ->
                            stateHolder.updateConnected { it.copy(progress = progress) }
                            libraryRefresher.scheduleLiveRefresh()
                        },
                        onIndexChanged = { snapshot ->
                            val marked = { document.keptIn(snapshot()).markedAsRunning(isAutomatic) }
                            latestIndex = marked
                            hasFinishedOperations = true
                            scheduleIndexWrite(marked)
                        },
                        onLocalFileChanged = libraryRefresher::onFileChanged,
                        // Written before anything moves, so that a run the app never comes back from is still recognisable
                        // as interrupted next time - iOS suspending the app mid sync looks exactly like being killed - and
                        // not before the listing, which moves nothing.
                        onTransfersStarting = { snapshot ->
                            val marked = { document.keptIn(snapshot()).markedAsRunning(isAutomatic) }
                            latestIndex = marked
                            indexWriteJob?.join()
                            indexStore.save(marked())
                            isCutOff = true
                        },
                        deletionPolicy = deletionPolicy,
                        answeredQuestion = answeredQuestion,
                    )
                    indexWriteJob?.join()
                    when (result) {
                        is SyncEngine.Result.DeletionsNeedConfirmation -> {
                            openQuestion = result
                            val deletes = deletionPolicy == SyncDeletionPolicy.DELETE_LOCALLY || deletionPolicy == SyncDeletionPolicy.DELETE_REMOTELY
                            if (deletes && answeredQuestion != null && result.direction == answeredQuestion.direction) {
                                environment.logger.log("Sync: the answer was to ${answeredQuestion.count} deletions, the run would make ${result.count}, asked again")
                            }
                            // Asked before the deletions moved, but not necessarily before anything did: a second pass
                            // can find the folder emptied after the first one had already brought files in, and those
                            // are on disk whether the question is answered. Nothing was on its way as it was asked.
                            indexStore.saveQuietly(checkNotNull(latestIndex)().markedAsEnded(wasCutOff).copy(missingFolders = result.missingFolders.mapTo(mutableSetOf()) { it.id }))
                            libraryRefresher.refreshAfterRun()
                            stateHolder.updateConnected {
                                it.copy(
                                    progress = null,
                                    lastOutcome = SyncOutcome.DeletionsNeedConfirmation(
                                        count = result.count,
                                        total = result.total,
                                        direction = result.direction,
                                    ),
                                )
                            }
                        }

                        is SyncEngine.Result.Completed -> {
                            // The engine's index knows the files only; a dismissal made since waits for the run lock.
                            val engineIndex = document.keptIn(result.index)
                            // From here on a Stop must never write an index older than the one the engine returned, nor,
                            // once the folder document's values are written here, one whose base predates them.
                            latestIndex = { engineIndex }
                            isCutOff = false
                            // The index loaded at the start, not the engine's: only it pairs the base with the revision
                            // the folder had for it, which the engine's rebuilt index leaves null.
                            val unchanged = folderDocument.unchangedIn(document, connected.account.indexKey(), result.documentRevisions)
                            // Kept for a document that could not be settled after all: the values stored here hold it already.
                            var storedBase = result.index.syncedPreferences
                            // The engine's own reading of the index it started from: one of another account's knows no file.
                            val heldFiles = document.takeIf { it.accountId == connected.account.indexKey() }
                                ?.toIndex(engine.collections)
                                .orEmpty()
                                .keys
                            val settled = synchronizeFolderDocument(provider, result, unchanged, heldFiles) { base ->
                                storedBase = base
                                latestIndex = { folderDocument.withBase(engineIndex, base) }
                            }
                            // Before the index is saved and the watch point set, so that a run a step ends hands the feed no point.
                            val failedSteps = runSteps(provider, result)
                            val summary = result.summary.copy(
                                failedSteps = setOfNotNull(folderDocument.id.takeIf { settled == null }) + failedSteps,
                            )
                            // Any run that got to the end, whatever files it could not move: those are listed beside the time,
                            // and one damaged file in the folder would otherwise leave a device with no time to show, ever.
                            val syncedAt = environment.clock.now().toEpochMilliseconds()
                            val completed = steps.all.fold(
                                folderDocument.withBase(engineIndex, base = settled?.document ?: storedBase).copy(
                                    lastSyncedAt = syncedAt,
                                    plantedFilesGoUp = false,
                                    syncedPreferencesRevision = settled?.revision,
                                ),
                            ) { document, step -> step.addTo(document) }
                            latestIndex = { completed }
                            indexStore.save(completed)
                            _watchPoint.value = result.cursor?.let { cursor ->
                                SyncWatchPoint(
                                    folder = provider,
                                    cursor = cursor,
                                    index = completed.toIndex(engine.collections),
                                    syncedPreferences = completed.syncedPreferences,
                                )
                            }
                            // Reads only what the run changed, which for most runs is nothing.
                            libraryRefresher.refreshAfterRun()
                            stateHolder.updateConnected {
                                it.copy(
                                    progress = null,
                                    lastSyncedAt = syncedAt.takeIf { at -> at > 0 },
                                    lastOutcome = SyncOutcome.Success(summary),
                                )
                            }
                            asksForFollowUp = result.asksForFollowUp
                        }
                    }
                } catch (exception: CancellationException) {
                    // Stopped rather than broken: nothing is wrong and nothing needs fixing, so this is its own outcome -
                    // unless the system stopped it, which leaves the run to be taken up again on the app's return.
                    withContext(NonCancellable) { finishRunCutShort(latestIndex, isCutOff) }
                    val outcome = SyncOutcome.Interrupted.takeUnless { exception is StoppedBySystemException }
                    stateHolder.updateConnected { it.copy(progress = null, lastOutcome = outcome) }
                    throw exception
                } catch (exception: Exception) {
                    environment.logger.log("The sync run failed: ${exception.message}")
                    // A refusal is an answer: nothing moved that the index does not know.
                    if (exception is SyncRunEndingException && exception !is SyncNetworkException) isCutOff = wasCutOff
                    withContext(NonCancellable) { finishRunCutShort(latestIndex, isCutOff) }
                    stateHolder.updateConnected {
                        if (exception is SyncAuthorizationException) {
                            // Refused after a renewal was tried, so only a new authorization can answer it, and that
                            // is what ConnectionFailed offers. Kept Connected, the one way on would be Disconnect, which
                            // deletes the index and brings back everything deleted since the last run once the same
                            // account is connected again. Connecting keeps it (completePendingAuthorization).
                            SyncState.ConnectionFailed(it.account.providerId, SyncFailureReason.AUTHORIZATION, isStored = true)
                        } else {
                            it.copy(progress = null, lastOutcome = SyncOutcome.Failure(exception.toFailureReason()))
                        }
                    }
                } catch (throwable: Throwable) {
                    // Not an Exception: what a synchronous js(...) call throws on the web (a JsException), or a real Error.
                    // The run still owes everything a failed one owes, or the marker stays on disk and the lists keep the
                    // old library. Not thrown on, since the scope's handler would only log it again.
                    environment.logger.log("The sync run failed: $throwable")
                    withContext(NonCancellable) {
                        finishRunCutShort(latestIndex, isCutOff)
                        // Thrown from anywhere, a write included, so what the engine reported is not necessarily all it
                        // changed: the whole library is read again.
                        if (hasFinishedOperations) libraryRefresher.rescanLibrary()
                    }
                    stateHolder.updateConnected { it.copy(progress = null, lastOutcome = SyncOutcome.Failure(SyncFailureReason.UNKNOWN)) }
                } finally {
                    // The one thing that has to be true on every way out, including any added later: no progress means
                    // the settings screen offers to start a run again instead of offering to stop one that is over.
                    stateHolder.updateConnected { if (it.progress == null) it else it.copy(progress = null) }
                    environment.logger.log("Sync: run ended (${describe((stateHolder.value as? SyncState.Connected)?.lastOutcome)})")
                }
            }
        }
        return asksForFollowUp
    }

    /**
     * Settles the app's folder document once the library files have been, and answers the document to remember with the folder's
     * revision of it, or null where it could not be settled; [unchanged] stands in for the first download and [heldFiles] are the
     * files this device held, see [MergedFolderDocument.synchronize]. A failure that ends a run (refused, the network, a full folder) ends this one with its
     * reason: anything else is the one document's problem, reported in [com.pandulapeter.campfire.data.model.sync.SyncSummary.failedSteps], and the
     * next run tries again.
     */
    private suspend fun synchronizeFolderDocument(
        provider: SyncProvider,
        result: SyncEngine.Result.Completed,
        unchanged: RemoteDocument?,
        heldFiles: Collection<SyncKey>,
        onLocalSettled: (JsonObject?) -> Unit,
    ) = try {
        folderDocument.synchronize(
            provider = provider,
            base = result.index.syncedPreferences,
            unchanged = unchanged,
            keptFileNames = result.summary.failed,
            heldFiles = heldFiles,
            onLocalSettled = onLocalSettled,
        )
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: SyncRunEndingException) {
        throw exception
    } catch (exception: Exception) {
        environment.logger.log("Could not sync ${folderDocument.fileName}: ${exception.message}")
        null
    }

    /**
     * Runs every one of [steps] in order and answers the ids of those that failed. A failure that ends a run ends this one
     * with its reason, so that one cut short by the network is retried like any other; anything else is that step's
     * problem alone, and the steps after it still run.
     */
    private suspend fun runSteps(provider: SyncProvider, result: SyncEngine.Result.Completed): Set<String> {
        val index = result.index.toIndex(engine.collections)
        return steps.all.filterNot { step ->
            try {
                step.run(
                    folder = provider,
                    index = index,
                    documentRevisions = result.documentRevisions,
                    sharedFiles = result.sharedFiles,
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: SyncRunEndingException) {
                throw exception
            } catch (exception: Exception) {
                environment.logger.log("Could not complete the ${step.id} sync step: ${exception::class.simpleName}")
                false
            }
        }.mapTo(mutableSetOf()) { it.id }
    }

    /**
     * Keeps `sync-index.json` close behind the run, so that an app that is killed rather than stopped - which gets no
     * chance to write anything on its way out - still loses no more than the last couple of seconds of transfers.
     * Throttled the same way as [SyncLibraryRefresher.scheduleLiveRefresh], since the index is rewritten whole and a run finishes a file
     * several times a second. Whatever this skips, the write at the end of the run covers.
     */
    private fun scheduleIndexWrite(snapshot: () -> SyncIndexDocument) {
        if (indexWriteJob?.isActive == true) return
        if (lastIndexWrite?.let { it.elapsedNow() < INDEX_WRITE_INTERVAL } == true) return
        lastIndexWrite = environment.timeSource.markNow()
        // Taken here and not in the job: the engine's lock is what makes reading its map safe, and it is only held
        // for as long as this call runs.
        val document = snapshot()
        indexWriteJob = scope.launch { indexStore.saveQuietly(document) }
    }

    /**
     * What a run that did not reach its end still owes: the periodic writer waited for, so that it cannot land after
     * the final write - waited for rather than cancelled, because on the web a cancelled write carries on in the
     * browser - the index as far as the run got, whose marker says from here on whether the run [isCutOff], and - where
     * files may have moved - the lists told about them. Without that last step the repositories keep the library from before the
     * run in their caches, and the next change made to a cached document writes the old version back over
     * the one the run brought in.
     *
     * Always called inside [NonCancellable]: a stopped run is cancelled by definition, and a failed one may be - a
     * provider's exception can win over the cancellation that caused it - and in a cancelled coroutine the first
     * suspending call here would throw and skip the rest.
     */
    private suspend fun finishRunCutShort(latestIndex: (() -> SyncIndexDocument)?, isCutOff: Boolean) {
        indexWriteJob?.join()
        latestIndex?.let { indexStore.saveQuietly(it().markedAsEnded(isCutOff)) }
        libraryRefresher.refreshAfterRun()
    }

    private companion object {
        /** How much of a run a killed app can lose at most, traded against rewriting the whole index per file. */
        val INDEX_WRITE_INTERVAL = 2.seconds
    }
}

/** A run's ending in a few words for the process log: counts and reasons, never the names of the files involved. */
private fun describe(outcome: SyncOutcome?) = when (outcome) {
    null -> "no outcome"
    is SyncOutcome.Success -> with(outcome.summary) {
        "completed: $downloaded downloaded, $uploaded uploaded, ${deletedLocally + deletedRemotely} deleted, ${conflicts.size} conflicts, " +
            "${failed.size} failed${failedSteps.sorted().joinToString(separator = "") { ", $it failed" }}${if (isLocalStorageFull) ", this device is full" else ""}"
    }
    is SyncOutcome.DeletionsNeedConfirmation -> "asks about ${outcome.count} deletions"
    SyncOutcome.Interrupted -> "stopped"
    is SyncOutcome.Failure -> "failed, ${outcome.reason}"
}

internal fun Throwable.toFailureReason() = when {
    this is SyncRunEndingException -> reason
    isOutOfSpace() -> SyncFailureReason.LOCAL_STORAGE_FULL
    this is LibraryStorageException -> SyncFailureReason.STORAGE
    else -> SyncFailureReason.UNKNOWN
}
