/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.catalogue.CatalogueSearchResults
import com.pandulapeter.campfire.data.model.catalogue.CoverArtQuery
import com.pandulapeter.campfire.data.model.catalogue.CoverArtResult
import com.pandulapeter.campfire.data.model.catalogue.CoverArtSearchResults
import com.pandulapeter.campfire.data.model.catalogue.SongCreditsState
import com.pandulapeter.campfire.data.model.catalogue.SongDetailsCandidate
import com.pandulapeter.campfire.data.model.catalogue.SongDetailsQuery
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.LoadedPage
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.CoverArtRepository
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.data.repository.api.PageRepository
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.repository.api.SongDetailsRepository
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module

/** What the UI tests start the app with on top of `Fakes.kt`'s, in place of what would reach outside. */
internal val testFakes = module {
    single<CoverArtRepository> { OfflineCoverArtRepository() }
}

/**
 * Sync as a device that never connected sees it, for the tests of what is offered before connecting, in place of
 * `Fakes.kt`'s connected account. Connecting opens no browser and connects nothing, so the invitation stays.
 */
internal val disconnectedSyncFakes = module {
    single<SyncRepository> { DisconnectedSyncRepository() }
}

/**
 * Everything else that would reach outside, for a test that may open any of it: the random walk. Not part of [testFakes],
 * since `runAppTest` lets a test open a song details lookup for real.
 */
internal val offlineFakes = module {
    single<SongDetailsRepository> { OfflineSongDetailsRepository() }
    single<ImportDownloadRepository> { OfflineImportDownloadRepository() }
    single<PageRepository> { OfflinePageRepository() }
    single<SharedLinksRepository> { OfflineSharedLinksRepository() }
}

/** The song details lookup as a device without a network sees it: every catalogue has answered with nothing. */
private class OfflineSongDetailsRepository : SongDetailsRepository {
    override fun searchSongDetails(query: SongDetailsQuery) = flowOf(
        CatalogueSearchResults<SongDetailsCandidate>(candidates = emptyList(), pending = emptySet(), busy = emptySet(), failed = emptySet()),
    )

    override fun loadSongCredits(candidate: SongDetailsCandidate) = flowOf<SongCreditsState>(SongCreditsState.Unavailable)
}

/** An import's and a picture's download, which never reaches its address. */
private class OfflineImportDownloadRepository : ImportDownloadRepository {
    override suspend fun download(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) = ImportDownload.Unreachable

    override suspend fun downloadPicture(url: String, maxSizeBytes: Long) = ImportDownload.Unreachable
}

/** Pages from links as a platform without a web view has them: none is ever read. */
private class OfflinePageRepository : PageRepository {
    override val canLoadPages = false

    override suspend fun load(address: String): LoadedPage = LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
}

/** Shared links with no Dropbox behind them: nothing is shared, and sharing is refused as not connected. */
private class OfflineSharedLinksRepository : SharedLinksRepository {
    override val shares = flowOf(emptyList<Share>())

    override val hasPendingStops = flowOf(false)

    override suspend fun refresh(): SharingFailure? = null

    override suspend fun share(kind: SharedLinkKind, fileName: String, title: String): CreateShareResult =
        CreateShareResult.Failed(SharingFailure.NOT_CONNECTED)

    override suspend fun stopSharing(shareId: String): SharingFailure? = null

    override suspend fun followRename(kind: SharedLinkKind, fileName: String, newFileName: String) = Unit

    override suspend fun stopSharingDeleted(kind: SharedLinkKind, fileName: String) = Unit

    override suspend fun stopSharingEverything() = Unit

    override suspend fun stopSharingEverythingNow(): SharingFailure? = null
}

/**
 * Covers as a device without a network sees them: no song's image can be had, and every catalogue a search asks has
 * already answered it with nothing, so the search's first frame is its last.
 */
private class OfflineCoverArtRepository : CoverArtRepository {
    override suspend fun getCoverArt(url: String): CoverArtResult = CoverArtResult.Missing

    override fun searchCoverArt(query: CoverArtQuery) = flowOf(
        CoverArtSearchResults(candidates = emptyList(), pending = emptySet(), busy = emptySet(), failed = emptySet()),
    )

    override val coverArtCacheSize = flowOf<Long?>(0L)

    override suspend fun clearCoverArtCache() = Unit
}

private class DisconnectedSyncRepository : SyncRepository {

    override val syncState = MutableStateFlow<SyncState>(SyncState.Disconnected)

    override val availableProviders = listOf(SyncProviderId.DROPBOX)

    override suspend fun restore(onReturnedFromAuthorization: () -> Unit) =
        SyncRepository.RestoreResult(isConnected = false, wasInterrupted = false)

    override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) = false

    override suspend fun cancelConnection() = Unit

    override suspend fun disconnect() = Unit

    override suspend fun forgetStoredConnection() = Unit

    override fun synchronize(deletionPolicy: SyncDeletionPolicy) = false

    override fun scheduleSynchronization() = Unit

    override fun synchronizeOnReturn() = Unit

    override suspend fun watchRemoteChanges() = Unit

    override fun startScheduledSynchronization(): SyncProgress? = null

    override fun cancelSynchronization() = Unit
}
