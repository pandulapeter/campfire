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

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.catalogue.CoverArtQuery
import com.pandulapeter.campfire.data.model.catalogue.CoverArtResult
import com.pandulapeter.campfire.data.model.catalogue.CoverArtSearchResults
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.repository.api.CoverArtRepository
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.source.local.api.CoverArtLocalSource
import com.pandulapeter.campfire.data.source.remote.api.CoverArtRemoteSource
import com.pandulapeter.campfire.data.source.remote.api.catalogue.CoverArtSearchRemoteSources
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.source.remote.api.CoverArtDownload
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The copies are named after the SHA-256 of their address, which is a name every storage can hold whatever the
 * address looks like, and the same on every platform. An address that answered with no cover gets an empty copy, so it
 * is not asked again on the next launch either: only the prune of addresses no song names, or the cache being cleared,
 * gives it another chance.
 *
 * A download runs in the repository's own scope rather than in the caller's, so that the list scrolling a row out of
 * view — which cancels the request that row made — does not throw away a download another row, or the same row a
 * moment later, is waiting for.
 *
 * At most [MAX_CONCURRENT_DOWNLOADS] of them reach the network at a time, and one whose every asker has gone by the time
 * it gets its turn is not made at all. A list flung past a few hundred rows whose covers are not on the device yet would
 * otherwise queue a request for every one of them in the HTTP client, and the rows it stops on would wait behind all
 * of them — long enough for the client's timeout, which counts the time spent queued, to fail them and put their
 * addresses in the failure memory for a minute. One that has started is carried to its end whoever is still waiting.
 *
 * A search asks every source side by side, see [searchCatalogues].
 */
@Single
internal class CoverArtRepositoryImpl(
    private val coverArtLocalSource: CoverArtLocalSource,
    private val coverArtRemoteSource: CoverArtRemoteSource,
    private val coverArtSearchRemoteSources: CoverArtSearchRemoteSources,
    songRepository: SongRepository,
    followedRepository: FollowedRepository,
    private val environment: RepositoryEnvironment,
) : CoverArtRepository {

    /** Nothing launched here has anybody to throw to, see [RepositoryEnvironment.scopeFor]. */
    private val scope = environment.scopeFor("cover art")
    private val mutex = Mutex()
    private val downloads = mutableMapOf<String, Download>()
    private val downloadSlots = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    /** When each address that failed may be asked again, null for never in this session. */
    private val failures = mutableMapOf<String, ComparableTimeMark?>()

    /** The keys of the addresses the library and the followed links named at the last prune, null until the library has been read whole. */
    private var wantedKeys: Set<String>? = null

    /**
     * Whether a copy no song names was written since the last prune: a search thumbnail, or a download that was still
     * running when its song was deleted or given another cover. The next finished read prunes even if the library
     * names the same addresses, so that such a copy does not wait for the next launch.
     */
    private var hasStrays = false

    /** Counts the writes and prunes of the copies, which is what makes [coverArtCacheSize] list them again. */
    private val cacheChanges = MutableStateFlow(0L)

    // A StateFlow conflates what arrives while its collector is busy, which is what keeps this to one listing at a time,
    // and the pause to one a second while a list of covers downloads: a listing asks every file of the cache for its size.
    override val coverArtCacheSize = cacheChanges.transform {
        emit(coverArtLocalSource.getCoverArtCacheSize())
        delay(CACHE_SIZE_INTERVAL)
    }

    init {
        // Only a library that has been read to its end says which copies are wanted: the scan publishes its batches
        // as Loading, and a copy pruned on the strength of half a library would be downloaded again a moment later.
        scope.launch {
            combine(
                songRepository.songs.filterIsInstance<DataState.Idle<List<Song>>>(),
                followedRepository.followed.filterIsInstance<DataState.Idle<List<FollowedItem>>>(),
            ) { library, followed -> library.data + followed.data.flatMap { it.bundle?.songs.orEmpty() } }
                .map { songs -> songs.mapNotNullTo(mutableSetOf()) { song -> song.coverArtUrl?.let(::keyOf) } }
                .collect { keys ->
                    val shouldPrune = mutex.withLock {
                        (keys != wantedKeys || hasStrays).also {
                            wantedKeys = keys
                            hasStrays = false
                            // The memory of addresses that answered with no cover goes with their empty copies, or an
                            // address given back to a song would stay missing for the rest of the session.
                            failures.keys.removeAll { url -> keyOf(url) !in keys }
                        }
                    }
                    if (shouldPrune) {
                        coverArtLocalSource.keepOnlyCoverArt(keys)
                        cacheChanges.update { it + 1 }
                    }
                }
        }
    }

    override suspend fun getCoverArt(url: String): CoverArtResult {
        val download = mutex.withLock {
            if (failures.containsKey(url)) {
                val retryAt = failures[url] ?: return CoverArtResult.Missing
                if (retryAt.hasNotPassedNow()) return CoverArtResult.Unreachable
                failures.remove(url)
            }
            downloads.getOrPut(url) {
                Download().also { download -> download.deferred = scope.async { load(url, download) } }
            }.also { it.waiters++ }
        }
        return try {
            download.deferred.await()
        } finally {
            // The caller is usually being cancelled here, and a count left one too high would make the download of an
            // address nobody waits for any more look wanted.
            withContext(NonCancellable) { mutex.withLock { download.waiters-- } }
        }
    }

    override fun storedCoverArt(url: String): Flow<ByteArray?> = cacheChanges
        .map { coverArtLocalSource.loadCoverArt(keyOf(url))?.takeIf { it.isNotEmpty() } }
        .distinctUntilChanged()
        .transformWhile { copy ->
            emit(copy)
            copy == null
        }

    override fun searchCoverArt(query: CoverArtQuery): Flow<CoverArtSearchResults> = searchCatalogues(
        catalogues = coverArtSearchRemoteSources.all.map { it.catalogue },
        logger = environment.logger,
        what = "cover search",
    ) { catalogue, onBusy ->
        coverArtSearchRemoteSources.all.first { it.catalogue == catalogue }.searchCoverArt(query = query, onBusy = onBusy)
    }.onStart {
        // A search is always the user asking, so it is when an address that could not be reached gets another chance;
        // one that answered with no cover stays remembered, which is how a record without one drops out at once.
        mutex.withLock { failures.values.removeAll { it != null } }
    }

    override suspend fun clearCoverArtCache() {
        coverArtLocalSource.keepOnlyCoverArt(emptySet())
        mutex.withLock {
            failures.clear()
            hasStrays = false
        }
        cacheChanges.update { it + 1 }
    }

    private suspend fun load(url: String, download: Download): CoverArtResult = try {
        val key = keyOf(url)
        coverArtLocalSource.loadCoverArt(key)?.let { bytes -> if (bytes.isEmpty()) CoverArtResult.Missing else CoverArtResult.Image(bytes) }
            ?: downloadSlots.withPermit {
                // An abandoned download records no failure, so that the next asker starts afresh; it leaves the map at
                // once, under the same lock, so that nobody joins it in the moment before it answers.
                val isAbandoned = mutex.withLock {
                    (download.waiters == 0).also { isAbandoned -> if (isAbandoned) downloads.remove(url) }
                }
                if (isAbandoned) CoverArtResult.Unreachable else fetch(url, key)
            }
    } finally {
        mutex.withLock { if (downloads[url] === download) downloads.remove(url) }
    }

    private suspend fun fetch(url: String, key: String) = when (val download = coverArtRemoteSource.downloadCoverArt(url)) {
        is CoverArtDownload.Image -> CoverArtResult.Image(download.bytes).also {
            save(key, download.bytes)
            cacheChanges.update { changes -> changes + 1 }
        }
        CoverArtDownload.Missing -> CoverArtResult.Missing.also {
            mutex.withLock { failures[url] = null }
            // Kept across launches, so an address that never yields a cover is asked once, not on every start.
            save(key, ByteArray(0))
        }
        CoverArtDownload.Unreachable -> CoverArtResult.Unreachable.also {
            mutex.withLock { failures[url] = environment.timeSource.markNow() + UNREACHABLE_RETRY_DELAY }
        }
    }

    private suspend fun save(key: String, bytes: ByteArray) {
        coverArtLocalSource.saveCoverArt(key, bytes)
        mutex.withLock { if (wantedKeys?.contains(key) == false) hasStrays = true }
    }

    private fun keyOf(url: String) = Sha256.hashToHex(url.encodeToByteArray())

    /** One address's download and how many callers are waiting for it, both guarded by [mutex]. */
    private class Download {
        lateinit var deferred: Deferred<CoverArtResult>
        var waiters = 0
    }

    companion object {
        /** Low enough that the covers a list stops on are not kept waiting behind a queue of the ones it went past. */
        const val MAX_CONCURRENT_DOWNLOADS = 4
        private val UNREACHABLE_RETRY_DELAY = 1.minutes
        private val CACHE_SIZE_INTERVAL = 1.seconds
    }
}
