/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.di

import com.pandulapeter.campfire.data.model.catalogue.CatalogueSearchResults
import com.pandulapeter.campfire.data.model.catalogue.CoverArtQuery
import com.pandulapeter.campfire.data.model.catalogue.CoverArtResult
import com.pandulapeter.campfire.data.model.catalogue.CoverArtSearchResults
import com.pandulapeter.campfire.data.model.catalogue.SongCreditsState
import com.pandulapeter.campfire.data.model.catalogue.SongDetailsCandidate
import com.pandulapeter.campfire.data.model.catalogue.SongDetailsQuery
import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.LoadedPage
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.repository.api.CoverArtRepository
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.data.repository.api.PageRepository
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.repository.api.SongDetailsRepository
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.repository.api.UpdateCheckRepository
import com.pandulapeter.campfire.midi.api.MidiPorts
import com.pandulapeter.campfire.midi.api.model.MidiFailure
import com.pandulapeter.campfire.midi.api.model.MidiListing
import com.pandulapeter.campfire.midi.api.model.MidiOpening
import com.pandulapeter.campfire.midi.api.model.MidiOutput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/** Covers as a device without a network has them: no image can be had and no search finds one. */
val offlineCoverArtDefinitions = module {
    single<CoverArtRepository> { OfflineCoverArtRepository() }
}

/** Sync as a device that never connected sees it: connecting connects nothing, and nothing ever runs. */
val disconnectedSyncDefinitions = disconnectedSyncDefinitionsOffering(listOf(SyncProviderId.DROPBOX))

/** [disconnectedSyncDefinitions] in a build offering [providers], for what a build with both services offers. */
fun disconnectedSyncDefinitionsOffering(providers: List<SyncProviderId>) = module {
    single<SyncRepository> { DisconnectedSyncRepository(providers) }
}

/**
 * The rest of what reaches outside, as a device without a network has it: the song details lookup, downloads, pages
 * from links, shared links, and the update check, which the website would otherwise count as a device. No MIDI output
 * either, or a tour would change the sound of whatever is connected.
 */
val offlineDefinitions = module {
    single<SongDetailsRepository> { OfflineSongDetailsRepository() }
    single<ImportDownloadRepository> { OfflineImportDownloadRepository() }
    single<PageRepository> { OfflinePageRepository() }
    single<SharedLinksRepository> { OfflineSharedLinksRepository() }
    single<UpdateCheckRepository> { OfflineUpdateCheckRepository() }
    single<MidiPorts> { NoMidiPorts }
}

/**
 * Replaces everything that reaches outside the device with [offlineCoverArtDefinitions], [disconnectedSyncDefinitions],
 * and [offlineDefinitions]: the screen tour's start, which the root `CLAUDE.md`'s list of what reaches the network does
 * not name. Called after [startCampfireDependencyGraph] and before the view model is first asked for.
 *
 * The library read [startCampfireDependencyGraph] starts may have built its repositories by then, and those keep the real
 * definitions: the followed links' downloads, which a tour never asks for, since it follows no link. A start that has
 * something to download passes its replacements in as that function's `configuration` instead.
 */
fun loadOfflineDefinitions() = KoinPlatform.getKoin().loadModules(
    listOf(offlineCoverArtDefinitions, disconnectedSyncDefinitions, offlineDefinitions),
    allowOverride = true,
)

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

    override suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck = SharedCopyCheck.Unreachable

    override suspend fun downloadSharedLink(link: SharedLink.Readable, maxSizeBytes: Long, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) = ImportDownload.Unreachable

    override suspend fun downloadPicture(url: String, maxSizeBytes: Long) = ImportDownload.Unreachable
}

/** Pages from links as a platform without a web view has them: none is ever read. */
private class OfflinePageRepository : PageRepository {
    override val canLoadPages = false

    override suspend fun load(address: String): LoadedPage = LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
}

/** A system that cannot send MIDI. */
private object NoMidiPorts : MidiPorts {
    override val isSupported = false

    override suspend fun outputs(): MidiListing = MidiListing.Found(emptyList())

    override suspend fun open(output: MidiOutput): MidiOpening = MidiOpening.Failed(MidiFailure.Missing)
}

/** The update check's request, which never reaches the website. */
private class OfflineUpdateCheckRepository : UpdateCheckRepository {
    override suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String) = LatestVersionAnswer.Unreachable
}

/** Shared links with no Dropbox behind them: nothing is shared, and sharing is refused as not connected. */
private class OfflineSharedLinksRepository : SharedLinksRepository {
    override val shares = flowOf(emptyList<Share>())

    override val hasPendingStops = flowOf(false)

    override suspend fun refresh(): SharingFailure? = null

    override suspend fun share(kind: SharedLinkKind, fileName: String, title: String, includesDrawings: Boolean): CreateShareResult =
        CreateShareResult.Failed(SharingFailure.NOT_CONNECTED)

    override suspend fun setDrawingsIncluded(shareId: String, isIncluded: Boolean) = SharingFailure.NOT_CONNECTED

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

    override fun storedCoverArt(url: String) = flowOf<ByteArray?>(null)

    override fun searchCoverArt(query: CoverArtQuery) = flowOf(
        CoverArtSearchResults(candidates = emptyList(), pending = emptySet(), busy = emptySet(), failed = emptySet()),
    )

    override val coverArtCacheSize = flowOf<Long?>(0L)

    override suspend fun clearCoverArtCache() = Unit
}

private class DisconnectedSyncRepository(
    override val availableProviders: List<SyncProviderId>,
) : SyncRepository {

    override val syncState = MutableStateFlow<SyncState>(SyncState.Disconnected)

    override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit) =
        SyncRepository.RestoreResult(isConnected = false, wasInterrupted = false)

    override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) = false

    override suspend fun cancelConnection() = Unit

    override suspend fun disconnect(isMoving: Boolean) = true

    override suspend fun dismissLibraryMovedNotice() = Unit

    override suspend fun forgetStoredConnection() = Unit

    override fun synchronize(deletionPolicy: SyncDeletionPolicy) = false

    override fun scheduleSynchronization() = Unit

    override fun synchronizeOnReturn() = Unit

    override suspend fun watchRemoteChanges() = Unit

    override fun startScheduledSynchronization(): SyncProgress? = null

    override fun cancelSynchronization() = Unit

    override fun cancelSynchronizationBySystem() = Unit
}
