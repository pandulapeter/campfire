/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.scheduling

import com.pandulapeter.campfire.data.sync.implementation.SyncEnvironment
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark

/**
 * Sync writes library files behind the app's back, so it is the one thing that has to tell the app ([observer]) to read
 * them again. It used to be the use case's job, back when a run finished before the caller did; now that a run outlives
 * whoever started it, this is the only place that reliably still exists when it ends.
 *
 * Its throttle is not per run: the pause a live refresh earned carries over into the next run, as it always has.
 */
@Single
internal class SyncLibraryRefresher(
    private val observer: SyncLibraryObserver,
    private val environment: SyncEnvironment,
) {

    /** Nothing launched here may close the app, see [SyncEnvironment.scopeFor]. */
    private val scope = environment.scopeFor("sync")

    private var liveRefreshJob: Job? = null

    /** The library files the running run has changed and the repositories have not read again yet. */
    private val changedFiles = mutableSetOf<SyncKey>()
    private val changedFilesMutex = Mutex()

    /** When the last live refresh ended and how long the next one has to wait for, see [scheduleLiveRefresh]. */
    @Volatile
    private var lastLiveRescanEnd: TimeMark? = null

    @Volatile
    private var liveRescanPause = LIVE_RESCAN_INTERVAL

    /** A launch starts a run beside the first scan of the library, and both read every file, so the screen's read goes first. */
    suspend fun awaitFirstRead() = observer.awaitFirstRead()

    /** Notes a library file the running run has changed, for the next refresh to read. */
    suspend fun onFileChanged(key: SyncKey) {
        changedFilesMutex.withLock { changedFiles += key }
    }

    /**
     * Keeps the library counts moving while a run is going.
     *
     * Sync writes files behind the app's back, so nothing reads them again until something says to: this
     * hands it the files the run has changed so far, which it reads again one by one. Throttled by what the last one
     * cost, see [liveRescanPauseAfter], since a first sync changes files several times a second and every refresh
     * rebuilds the lists downstream. A refresh asked for inside the pause waits for its end rather than being dropped: a
     * run that downloads one file, the change another device made to the document open on screen, would otherwise show it
     * only once its last steps are over. One that found nothing to read starts no pause, since the run reports progress
     * before it has changed anything.
     */
    fun scheduleLiveRefresh() {
        if (liveRefreshJob?.isActive == true) return
        val pauseLeft = lastLiveRescanEnd?.let { liveRescanPause - it.elapsedNow() } ?: Duration.ZERO
        liveRefreshJob = scope.launch {
            if (pauseLeft.isPositive()) delay(pauseLeft)
            val start = environment.timeSource.markNow()
            if (refreshChangedFiles()) {
                liveRescanPause = liveRescanPauseAfter(start.elapsedNow())
                lastLiveRescanEnd = environment.timeSource.markNow()
            }
        }
    }

    suspend fun rescanLibrary() = observer.rescan()

    /** See [SyncLibraryObserver.duringRun]. */
    suspend fun <T> duringRun(block: suspend () -> T): T = observer.duringRun(block)

    /**
     * Hands the files changed since the last refresh to the [observer]. They are taken out of [changedFiles]
     * before they are read, so a file the run changes again meanwhile waits for the next refresh, and put back when
     * this one is stopped before it got to them. Answers whether there was anything to read.
     */
    private suspend fun refreshChangedFiles(): Boolean {
        val keys = changedFilesMutex.withLock { changedFiles.toSet().also { changedFiles.clear() } }
        if (keys.isEmpty()) return false
        try {
            observer.refresh(keys)
        } catch (exception: CancellationException) {
            withContext(NonCancellable) { changedFilesMutex.withLock { changedFiles += keys } }
            throw exception
        }
        return true
    }

    /**
     * The refresh a run ends with. A live one still reading is stopped first, which puts back what it had not got to,
     * and everything still waiting is read here.
     */
    suspend fun refreshAfterRun() {
        liveRefreshJob?.cancelAndJoin()
        refreshChangedFiles()
    }
}

/**
 * How long the counters wait after a live refresh that took [duration]. A refresh reads every file changed since the
 * last one, which on a first sync of a large library is a lot of them, and each one rebuilds the lists downstream:
 * waiting a multiple of what it cost caps the share of a run that goes into re-reading what it has already written,
 * while a small run keeps the interval that makes the numbers visibly move.
 */
internal fun liveRescanPauseAfter(duration: Duration) = maxOf(LIVE_RESCAN_INTERVAL, duration * LIVE_RESCAN_PAUSE_FACTOR)

/** Often enough that the counters visibly move, where the reading costs next to nothing. */
internal val LIVE_RESCAN_INTERVAL = 1.seconds

/** One part reading to five parts not: a live refresh never takes more than about a sixth of a run. */
private const val LIVE_RESCAN_PAUSE_FACTOR = 5
