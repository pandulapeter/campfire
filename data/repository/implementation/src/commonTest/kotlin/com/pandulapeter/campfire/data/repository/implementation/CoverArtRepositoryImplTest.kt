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
import com.pandulapeter.campfire.data.model.catalogue.CoverArtCandidate
import com.pandulapeter.campfire.data.model.catalogue.CoverArtQuery
import com.pandulapeter.campfire.data.model.catalogue.CoverArtResult
import com.pandulapeter.campfire.data.model.catalogue.CoverArtSearchResults
import com.pandulapeter.campfire.data.model.catalogue.Catalogue
import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.repository.implementation.base.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.CoverArtLocalSource
import com.pandulapeter.campfire.data.source.remote.api.CoverArtRemoteSource
import com.pandulapeter.campfire.data.source.remote.api.catalogue.CatalogueSearchException
import com.pandulapeter.campfire.data.source.remote.api.catalogue.CoverArtSearchRemoteSource
import com.pandulapeter.campfire.data.source.remote.api.catalogue.CoverArtSearchRemoteSources
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.source.remote.api.CoverArtDownload
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CoverArtRepositoryImplTest {

    @Test
    fun `a cover is downloaded once and read from the device’s copy after that`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Image(IMAGE) }
        val local = FakeCoverArtLocalSource()
        val repository = repository(local = local, remote = remote)

        assertContentEquals(IMAGE, assertIs<CoverArtResult.Image>(repository.getCoverArt(URL)).bytes)
        assertContentEquals(IMAGE, assertIs<CoverArtResult.Image>(repository.getCoverArt(URL)).bytes)

        assertEquals(1, remote.requestCount)
        assertEquals(setOf(keyOf(URL)), local.copies.keys)
    }

    @Test
    fun `callers asking at once share one download`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val remote = FakeCoverArtRemoteSource {
            gate.await()
            CoverArtDownload.Image(IMAGE)
        }
        val repository = repository(remote = remote)

        val callers = List(5) { async { repository.getCoverArt(URL) } }
        runCurrent()
        assertEquals(1, remote.requestCount)
        gate.complete(Unit)
        val results = callers.awaitAll()

        results.forEach { assertContentEquals(IMAGE, assertIs<CoverArtResult.Image>(it).bytes) }
        assertEquals(1, remote.requestCount)
    }

    @Test
    fun `only a few downloads reach the network at a time`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val remote = FakeCoverArtRemoteSource {
            gate.await()
            CoverArtDownload.Image(IMAGE)
        }
        val repository = repository(remote = remote)
        val urls = List(CoverArtRepositoryImpl.MAX_CONCURRENT_DOWNLOADS + 3) { "https://example.com/$it" }

        val callers = urls.map { url -> async { repository.getCoverArt(url) } }
        runCurrent()
        assertEquals(CoverArtRepositoryImpl.MAX_CONCURRENT_DOWNLOADS, remote.requestCount)
        gate.complete(Unit)
        val results = callers.awaitAll()

        results.forEach { assertContentEquals(IMAGE, assertIs<CoverArtResult.Image>(it).bytes) }
        assertEquals(urls.toSet(), remote.requestedUrls.toSet())
    }

    @Test
    fun `a download every caller has left before its turn is neither made nor remembered as failed`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val remote = FakeCoverArtRemoteSource {
            gate.await()
            CoverArtDownload.Image(IMAGE)
        }
        val local = FakeCoverArtLocalSource()
        val repository = repository(local = local, remote = remote)
        val inFlight = List(CoverArtRepositoryImpl.MAX_CONCURRENT_DOWNLOADS) { "https://example.com/$it" }
        val queued = List(3) { "https://example.com/queued/$it" }

        val inFlightCallers = inFlight.map { url -> async { repository.getCoverArt(url) } }
        runCurrent()
        assertEquals(inFlight.size, remote.requestCount)
        val queuedCallers = queued.map { url -> async { repository.getCoverArt(url) } }
        runCurrent()
        (inFlightCallers + queuedCallers).forEach { it.cancel() }
        (inFlightCallers + queuedCallers).joinAll()
        gate.complete(Unit)
        // The downloads that had started carry on without anybody waiting for them, and their copies are kept. Run with
        // runCurrent: the repository's scope is background work of the test, which advanceUntilIdle does not wait for.
        runCurrent()

        assertEquals(inFlight.toSet(), remote.requestedUrls.toSet())
        assertEquals(inFlight.map(::keyOf).toSet(), local.copies.keys)
        assertContentEquals(IMAGE, assertIs<CoverArtResult.Image>(repository.getCoverArt(queued.first())).bytes)
        assertTrue(queued.first() in remote.requestedUrls)
    }

    @Test
    fun `an address that is not a cover is not asked again`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Missing }
        val repository = repository(remote = remote)

        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))
        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))

        assertEquals(1, remote.requestCount)
    }

    @Test
    fun `an address that is not a cover is not asked again after a restart`() = runTest {
        val local = FakeCoverArtLocalSource()
        val firstRemote = FakeCoverArtRemoteSource { CoverArtDownload.Missing }
        val secondRemote = FakeCoverArtRemoteSource { CoverArtDownload.Missing }

        assertEquals(CoverArtResult.Missing, repository(local = local, remote = firstRemote).getCoverArt(URL))
        assertEquals(CoverArtResult.Missing, repository(local = local, remote = secondRemote).getCoverArt(URL))

        assertEquals(1, firstRemote.requestCount)
        assertEquals(0, secondRemote.requestCount)
    }

    @Test
    fun `clearing the cache asks a missing address again`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Missing }
        val repository = repository(remote = remote)

        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))
        repository.clearCoverArtCache()
        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))

        assertEquals(2, remote.requestCount)
    }

    @Test
    fun `an address that could not be reached is not asked again right away`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Unreachable }
        val repository = repository(remote = remote)

        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))
        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))

        assertEquals(1, remote.requestCount)
    }

    @Test
    fun `an unreachable address is asked again after a minute`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Unreachable }
        val repository = repository(remote = remote)

        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))
        advanceTimeBy(59_000)
        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))
        assertEquals(1, remote.requestCount)
        advanceTimeBy(2_000)
        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))

        assertEquals(2, remote.requestCount)
    }

    @Test
    fun `a cover search asks unreachable addresses again`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Unreachable }
        val repository = repository(remote = remote)

        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))
        repository.searchCoverArt(QUERY).toList()
        assertEquals(CoverArtResult.Unreachable, repository.getCoverArt(URL))

        assertEquals(2, remote.requestCount)
    }

    @Test
    fun `a cover search does not ask a missing address again`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Missing }
        val repository = repository(remote = remote)

        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))
        repository.searchCoverArt(QUERY).toList()
        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))

        assertEquals(1, remote.requestCount)
    }

    @Test
    fun `copies no song names are deleted once the library has been read whole`() = runTest {
        val local = FakeCoverArtLocalSource()
        local.copies[keyOf(URL)] = IMAGE
        local.copies[keyOf(OTHER_URL)] = IMAGE
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Loading(listOf(song(OTHER_URL))))
        repository(local = local, songs = songs)

        // Half a library is not a reason to delete anything.
        runCurrent()
        assertEquals(setOf(keyOf(URL), keyOf(OTHER_URL)), local.copies.keys)

        songs.value = DataState.Idle(listOf(song(URL), song(null)))
        runCurrent()
        assertEquals(setOf(keyOf(URL)), local.copies.keys)
    }

    @Test
    fun `a followed song keeps the copy of its cover until it goes`() = runTest {
        val local = FakeCoverArtLocalSource()
        local.copies[keyOf(URL)] = IMAGE
        val link = checkNotNull(ShareLinks.create(SyncProviderId.GOOGLE_DRIVE, SharedLinkKind.SONG, "k3jq7abcdz2m5x6y", listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"), "Song"))
        val item = FollowedItem(link = FollowedLink(link = link, updatedAtEpochMillis = 0), bundle = FollowedBundle(setlist = null, songs = listOf(song(URL))))
        val followed = MutableStateFlow<DataState<List<FollowedItem>>>(DataState.Loading(null))
        repository(local = local, songs = MutableStateFlow(DataState.Idle(emptyList())), followed = followed)

        runCurrent()
        assertEquals(setOf(keyOf(URL)), local.copies.keys, "Not known yet what is followed.")
        followed.value = DataState.Idle(listOf(item))
        runCurrent()
        assertEquals(setOf(keyOf(URL)), local.copies.keys)

        followed.value = DataState.Idle(emptyList())
        runCurrent()
        assertEquals(emptySet(), local.copies.keys)
    }

    @Test
    fun `the copy of a deleted song’s cover and of a replaced cover is deleted`() = runTest {
        val local = FakeCoverArtLocalSource()
        local.copies[keyOf(URL)] = IMAGE
        local.copies[keyOf(OTHER_URL)] = IMAGE
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Idle(listOf(song(URL), song(OTHER_URL))))
        repository(local = local, songs = songs)
        runCurrent()

        songs.value = DataState.Idle(listOf(song(URL)))
        runCurrent()
        assertEquals(setOf(keyOf(URL)), local.copies.keys)

        songs.value = DataState.Idle(listOf(song(OTHER_URL).copy(fileName = song(URL).fileName)))
        runCurrent()
        assertEquals(emptySet(), local.copies.keys)
    }

    @Test
    fun `a copy written for an address no song names is deleted on the next read of the library`() = runTest {
        val local = FakeCoverArtLocalSource()
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Idle(listOf(song(URL))))
        val repository = repository(local = local, remote = FakeCoverArtRemoteSource { CoverArtDownload.Image(IMAGE) }, songs = songs)
        runCurrent()

        // A search thumbnail, or a download still running when its song was deleted, lands after the prune.
        repository.getCoverArt(URL)
        repository.getCoverArt(OTHER_URL)
        assertEquals(setOf(keyOf(URL), keyOf(OTHER_URL)), local.copies.keys)

        // The library still names the same addresses, which alone would not be a reason to prune.
        songs.value = DataState.Idle(listOf(song(URL), song(null)))
        runCurrent()
        assertEquals(setOf(keyOf(URL)), local.copies.keys)
    }

    @Test
    fun `the stored copy of a cover is never downloaded for the asking and follows once something else downloads it`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Image(IMAGE) }
        val repository = repository(remote = remote)
        val copies = mutableListOf<ByteArray?>()
        val reading = backgroundScope.launch { repository.storedCoverArt(URL).collect { copies += it } }
        runCurrent()
        assertEquals(listOf<ByteArray?>(null), copies)
        assertEquals(0, remote.requestCount)

        repository.getCoverArt(OTHER_URL)
        repository.getCoverArt(URL)
        runCurrent()

        assertEquals(2, copies.size)
        assertContentEquals(IMAGE, copies.last())
        assertTrue(reading.isCompleted)
    }

    @Test
    fun `an address given back to a song after no song named it is asked again`() = runTest {
        val remote = FakeCoverArtRemoteSource { CoverArtDownload.Missing }
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Idle(listOf(song(URL))))
        val repository = repository(remote = remote, songs = songs)
        runCurrent()

        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))
        songs.value = DataState.Idle(emptyList())
        runCurrent()
        songs.value = DataState.Idle(listOf(song(URL)))
        runCurrent()
        assertEquals(CoverArtResult.Missing, repository.getCoverArt(URL))

        assertEquals(2, remote.requestCount)
    }

    @Test
    fun `the cache size follows the copies being written and pruned`() = runTest {
        val local = FakeCoverArtLocalSource()
        local.copies[keyOf(OTHER_URL)] = byteArrayOf(1, 2, 3, 4, 5)
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Loading(null))
        val repository = repository(local = local, remote = FakeCoverArtRemoteSource { CoverArtDownload.Image(IMAGE) }, songs = songs)
        val sizes = MutableStateFlow<Long?>(null)
        backgroundScope.launch { repository.coverArtCacheSize.collect { sizes.value = it } }
        runCurrent()
        assertEquals(5, sizes.value)
        repository.getCoverArt(URL)
        advanceTimeBy(1.seconds)
        runCurrent()
        assertEquals(8, sizes.value)
        songs.value = DataState.Idle(listOf(song(URL)))
        advanceTimeBy(1.seconds)
        runCurrent()
        assertEquals(3, sizes.value)
    }

    @Test
    fun `a search reports every catalogue as it answers in the order they answer`() = runTest {
        val musicBrainz = FakeCoverArtSearchRemoteSource(Catalogue.MUSIC_BRAINZ) { onBusy ->
            onBusy()
            delay(2_000)
            listOf(candidate(Catalogue.MUSIC_BRAINZ, "a"))
        }
        val iTunes = FakeCoverArtSearchRemoteSource(Catalogue.ITUNES) {
            delay(100)
            listOf(candidate(Catalogue.ITUNES, "b"))
        }
        val repository = repository(searchSources = listOf(musicBrainz, iTunes))

        val emissions = repository.searchCoverArt(QUERY).toList()

        assertEquals(
            listOf(
                results(pending = setOf(Catalogue.MUSIC_BRAINZ, Catalogue.ITUNES)),
                results(pending = setOf(Catalogue.MUSIC_BRAINZ, Catalogue.ITUNES), busy = setOf(Catalogue.MUSIC_BRAINZ)),
                results(
                    candidates = listOf(candidate(Catalogue.ITUNES, "b")),
                    pending = setOf(Catalogue.MUSIC_BRAINZ),
                    busy = setOf(Catalogue.MUSIC_BRAINZ),
                ),
                results(candidates = listOf(candidate(Catalogue.ITUNES, "b"), candidate(Catalogue.MUSIC_BRAINZ, "a"))),
            ),
            emissions,
        )
    }

    @Test
    fun `a catalogue that fails is recorded as failed and does not end the others`() = runTest {
        val failing = FakeCoverArtSearchRemoteSource(Catalogue.MUSIC_BRAINZ) { throw CatalogueSearchException("No network.") }
        val answering = FakeCoverArtSearchRemoteSource(Catalogue.ITUNES) {
            delay(100)
            listOf(candidate(Catalogue.ITUNES, "b"))
        }

        val last = repository(searchSources = listOf(failing, answering)).searchCoverArt(QUERY).toList().last()

        assertTrue(last.isComplete)
        assertEquals(setOf(Catalogue.MUSIC_BRAINZ), last.failed)
        assertEquals(listOf(candidate(Catalogue.ITUNES, "b")), last.candidates)
    }

    private fun TestScope.repository(
        local: FakeCoverArtLocalSource = FakeCoverArtLocalSource(),
        remote: FakeCoverArtRemoteSource = FakeCoverArtRemoteSource { CoverArtDownload.Missing },
        songs: MutableStateFlow<DataState<List<Song>>> = MutableStateFlow(DataState.Loading(null)),
        searchSources: List<CoverArtSearchRemoteSource> = emptyList(),
        followed: MutableStateFlow<DataState<List<FollowedItem>>> = MutableStateFlow(DataState.Idle(emptyList())),
    ) = CoverArtRepositoryImpl(
        coverArtLocalSource = local,
        coverArtRemoteSource = remote,
        coverArtSearchRemoteSources = CoverArtSearchRemoteSources(all = searchSources),
        songRepository = RecordingSongRepository(songs = songs),
        followedRepository = FollowedRepositoryStub(followed),
        environment = testEnvironment(),
    )

    private class FakeCoverArtSearchRemoteSource(
        override val catalogue: Catalogue,
        private val answer: suspend (onBusy: () -> Unit) -> List<CoverArtCandidate>,
    ) : CoverArtSearchRemoteSource {
        override suspend fun searchCoverArt(query: CoverArtQuery, onBusy: () -> Unit) = answer(onBusy)
    }

    private class FakeCoverArtLocalSource : CoverArtLocalSource {
        val copies = mutableMapOf<String, ByteArray>()

        override suspend fun loadCoverArt(key: String) = copies[key]

        private val mutex = Mutex()

        override suspend fun saveCoverArt(key: String, bytes: ByteArray) {
            mutex.withLock { copies[key] = bytes }
        }

        override suspend fun keepOnlyCoverArt(keys: Set<String>) {
            copies.keys.retainAll(keys)
        }

        override suspend fun getCoverArtCacheSize() = mutex.withLock { copies.values.sumOf { it.size.toLong() } }
    }

    private class FakeCoverArtRemoteSource(private val answer: suspend () -> CoverArtDownload) : CoverArtRemoteSource {
        val requestedUrls = mutableListOf<String>()
        val requestCount get() = requestedUrls.size

        private val mutex = Mutex()

        override suspend fun downloadCoverArt(url: String): CoverArtDownload {
            mutex.withLock { requestedUrls += url }
            return answer()
        }
    }

    private companion object {
        const val URL = "https://coverartarchive.org/release-group/a/front-250"
        const val OTHER_URL = "https://coverartarchive.org/release-group/b/front-250"
        val IMAGE = byteArrayOf(1, 2, 3)

        val QUERY = CoverArtQuery(artist = "Green Day", album = "Nimrod", title = "")

        fun keyOf(url: String) = Sha256.hashToHex(url.encodeToByteArray())

        fun candidate(catalogue: Catalogue, id: String) = CoverArtCandidate(
            catalogue = catalogue,
            id = id,
            title = "",
            artist = "",
            year = null,
            type = null,
            coverArtUrl = "https://example.com/$id",
        )

        fun results(
            candidates: List<CoverArtCandidate> = emptyList(),
            pending: Set<Catalogue> = emptySet(),
            busy: Set<Catalogue> = emptySet(),
        ) = CoverArtSearchResults(candidates = candidates, pending = pending, busy = busy, failed = emptySet())

        fun song(coverArtUrl: String?) = Song(
            fileName = "${coverArtUrl.hashCode()}.cho",
            title = "",
            artist = "",
            key = null,
            transpose = 0,
            tags = emptyList(),
            languages = emptyList(),
            coverArtUrl = coverArtUrl,
            hasChords = false,
            canUpdateFileName = false,
            lastModified = 0L,
            size = 0L,
        )
    }
}
