/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.model.OAuthRedirectConfiguration
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteListing
import com.pandulapeter.campfire.data.source.remote.implementation.googleDrive.GoogleDriveConfiguration
import com.pandulapeter.campfire.data.source.remote.implementation.googleDrive.googleDriveSyncProvider
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDrive
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveCredentials
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveError
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.FakeDriveRequest
import com.pandulapeter.campfire.data.source.remote.testing.googleDrive.httpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.TestTimeSource

/**
 * One Google Drive account in memory ([drive]), synced through the real provider, built by its public factory: every
 * device that connects stores credentials of its own, and every process of it gets a provider and an HTTP client of its
 * own, on [dispatcher], the test's, so that no request runs ahead of its virtual time.
 *
 * Each client tags its requests with its device, so that what happens to one device's network (a listing's faults, an
 * answer lost, the device offline) happens to its requests alone. [onRequest] runs before every HTTP request, between
 * any two of one call, which is where another device acts on Drive; the other hooks run before the provider's calls, as
 * [FakeSyncProvider]'s do. A listing fault is laid on the next listing's requests ([FakeDrive.listingLag] for a stale
 * one, [FakeDrive.hiddenFromListings] for a partial one), and a batch deletion pauses before one of its trash requests,
 * Drive's deletions being one request a file. Given [faults], Drive also does on its own what it was measured doing
 * ([DriveMeasuredFaults]), to every device's requests.
 */
internal class DriveCloud(
    private val dispatcher: CoroutineDispatcher,
    private val logger: Logger = Logger.Standard,
    faults: Random? = null,
) : TestCloud {

    val drive = FakeDrive()

    /** What every provider's overlay is timed by, which [elapse] moves on with Drive's own clock. */
    private val time = TestTimeSource()

    override val id = SyncProviderId.GOOGLE_DRIVE

    override val confirmsAbsences = true

    override val repeatsNames = true

    override val isReentrant = false

    override val forgetsOwnWritesOnRestart = true

    override var onRequest: suspend (CloudRequest) -> Unit = {}

    override var onDownload: suspend (SyncKey) -> Unit = {}

    override var onUpload: suspend (SyncKey) -> Unit = {}

    override var onDelete: suspend () -> Unit = {}

    override var onDeleted: (SyncKey) -> Unit = {}

    override var onUploadDocument: suspend (String) -> Unit = {}

    override var onUploadSharedFile: suspend (String) -> Unit = {}

    override var onSharedFileWritten: (String) -> Unit = {}

    override var onDeleteSharedFile: suspend (String) -> Unit = {}

    override var listingFault: FakeSyncProvider.ListingFault? = null

    override var deletionPause: FakeSyncProvider.DeletionPause? = null

    override var refusedDeletions = emptySet<String>()

    override var documentDownloadCount = 0

    override val writes get() = drive.startPageToken

    private val devices = mutableMapOf<String, DriveDevice>()

    /** The files a device's deletion trashed, and those the trash's purge deleted for good, by id. */
    private val trashedByDeletions = mutableSetOf<String>()
    private val purged = mutableSetOf<String>()
    private val measured = faults?.let { DriveMeasuredFaults(drive, it) }

    /**
     * The layout and the view of the Drive as of a number of writes: every request asks which file it is about, and
     * every step of a simulation reads the folder several times, while the Drive changes only with a write.
     */
    private var layoutAt = -1 to DriveLayout(drive)
    private var viewAt: Pair<Int, CloudView>? = null

    /** Requests whose answer is lost once they land, and those refused instead, by identity. */
    private val lostAnswers = mutableListOf<FakeDriveRequest>()
    private val refusedRequests = mutableListOf<FakeDriveRequest>()

    init {
        drive.beforeRequest = ::beforeRequest
        drive.landsThenTimesOut = { request -> lostAnswers.removeAll { it === request } }
        drive.answerInstead = { request -> if (refusedRequests.removeAll { it === request }) FakeDriveError(status = 403, reason = "insufficientFilePermissions") else null }
    }

    override fun connect(collections: () -> SyncCollections): () -> SyncProvider {
        val device = DriveDevice(tag = "device${devices.size}").also { devices[it.tag] = it }
        val credentials = FakeDriveCredentials()
        return {
            HookedSyncProvider(
                cloud = this,
                delegate = googleDriveSyncProvider(
                    configuration = CONFIGURATION.copy(collections = collections()),
                    credentials = credentials,
                    logger = logger,
                    dispatcher = dispatcher,
                    timeSource = time,
                    createHttpClient = { drive.httpClient(dispatcher).taggedAs(device.tag) },
                ),
                dispatcher = dispatcher,
                onDownloadDocument = { documentDownloadCount++ },
                listing = { list -> listing(device, list) },
                deleting = { deletions, onFinished, delete -> deleting(device, deletions, onFinished, delete) },
            )
        }
    }

    override fun view() = viewAt?.takeIf { it.first == writes }?.second ?: layout().view().also { viewAt = writes to it }

    private fun layout() = layoutAt.takeIf { it.first == writes }?.second ?: DriveLayout(drive).also { layoutAt = writes to it }

    override fun writeElsewhere(key: SyncKey, bytes: ByteArray) {
        val file = layout().liveFiles(key.kind).first { it.name == key.name }
        drive.update(file.id, bytes = bytes)
    }

    override fun settledProblems() = layout().settledProblems(deleted = trashedByDeletions, purged = purged)

    override fun purgeTrash(): Boolean {
        purged += drive.allFiles().filter { it.trashed }.map { it.id }
        drive.emptyTrash()
        return true
    }

    override fun elapse(duration: Duration) {
        time += duration
        drive.elapsed += duration
        measured?.onElapsed()
    }

    override fun restoreNetwork() {
        devices.values.forEach { it.isOffline = false }
        lostAnswers.clear()
        refusedRequests.clear()
    }

    private suspend fun beforeRequest(request: FakeDriveRequest) {
        val device = request.parameters[DEVICE_PARAMETER]?.let(devices::get)
        if (device?.isOffline == true) throw SyncNetworkException("Offline")
        onRequest(
            CloudRequest(
                key = layout().keyOf(request.fileId),
                isWrite = request.method != "GET",
                dropConnection = {
                    lostAnswers += request
                    device?.isOffline = true
                },
                loseAnswer = { lostAnswers += request },
                refuse = { refusedRequests += request },
            ),
        )
        device?.deletion?.before(request)
        // A listing's faults are its device's alone; nothing runs between this and the request landing.
        drive.listingLag = device?.listingFault?.lag ?: 0
        drive.hiddenFromListings.clear()
        device?.listingFault?.hidden?.let(drive.hiddenFromListings::addAll)
        measured?.before(request)
    }

    /** [list], faulted as [listingFault] asks, which it takes. */
    private suspend fun listing(device: DriveDevice, list: suspend () -> RemoteListing): RemoteListing {
        device.listingFault = when (val fault = listingFault.also { listingFault = null }) {
            is FakeSyncProvider.ListingFault.Partial -> FaultedListing(lag = 0, hidden = layout().idsWhere(fault.isLeftOut))
            is FakeSyncProvider.ListingFault.Stale -> FaultedListing(
                lag = minOf(fault.writesAgo, writes - fault.notBefore).coerceIn(0, FakeDrive.MAXIMUM_LAG),
                hidden = emptySet(),
            )
            null -> null
        }
        return try {
            list()
        } finally {
            device.listingFault = null
        }
    }

    /**
     * [delete] of [deletions] with the names in [refusedDeletions] refused, paused as [deletionPause] asks, which it
     * takes, and every song, setlist, or file it trashed told to [onDeleted]: one live when its trash was asked and
     * trashed as a deletion now, not as an edit's old version, nor taken back out as one changed meanwhile. The refused
     * ones are told to [onFinished] here, the rest by the provider [delete] calls.
     */
    private suspend fun deleting(
        device: DriveDevice,
        deletions: List<RemoteDeletion>,
        onFinished: suspend (count: Int) -> Unit,
        delete: suspend (List<RemoteDeletion>) -> Map<RemoteDeletion, String>,
    ): Map<RemoteDeletion, String> {
        onDelete()
        val (refused, rest) = deletions.partition { it.name in refusedDeletions }
        if (refused.isNotEmpty()) onFinished(refused.size)
        val layout = layout()
        val targets = rest.flatMap { deletion ->
            val key = SyncKey(kind = deletion.kind, name = deletion.name)
            deletion.expectedRevision?.let { listOf(it.substringBefore(':') to key) }
                ?: layout.liveFiles(deletion.kind).filter { LibraryFiles.isSameLibraryName(it.name, deletion.name) }.map { it.id to key }
        }.toMap()
        val pause = deletionPause.also { deletionPause = null }?.takeIf { rest.size > 1 }
        val batch = DeletionBatch(targets = targets, pausesAfter = pause?.after?.invoke(rest.size), during = pause?.during)
        device.deletion = batch
        val failures = try {
            delete(rest)
        } finally {
            device.deletion = null
        }
        val trashed = batch.trashed()
        trashedByDeletions += trashed.keys
        trashed.values.forEach(onDeleted)
        return failures + refused.associateWith { "refused" }
    }

    /** What one device's process holds of its network: a listing's faults, a batch deletion under way, and whether it is offline. */
    private class DriveDevice(val tag: String) {
        var isOffline = false
        var listingFault: FaultedListing? = null
        var deletion: DeletionBatch? = null
    }

    private class FaultedListing(val lag: Int, val hidden: Set<String>)

    /** A batch deletion of the files [targets] names by id, paused before its trash request number [pausesAfter]. */
    private inner class DeletionBatch(
        private val targets: Map<String, SyncKey>,
        private var pausesAfter: Int?,
        private val during: (suspend () -> Unit)?,
    ) {

        private var asked = 0
        private val liveWhenAsked = mutableMapOf<String, Boolean>()

        suspend fun before(request: FakeDriveRequest) {
            val id = request.fileId?.takeIf { request.method == "PATCH" && it in targets && it !in liveWhenAsked } ?: return
            if (asked++ == pausesAfter) {
                pausesAfter = null
                during?.invoke()
            }
            liveWhenAsked[id] = drive.file(id)?.trashed == false
        }

        fun trashed() = targets.filter { (id, _) ->
            liveWhenAsked[id] == true && drive.file(id).let { it == null || it.trashed && DriveLayout.SUPERSEDED_BY !in it.appProperties }
        }
    }

    private companion object {
        val CONFIGURATION = GoogleDriveConfiguration(
            clientId = "test-client",
            clientSecret = null,
            apiKey = "test-key",
            redirect = OAuthRedirectConfiguration(scheme = "campfire", host = "oauth", desktopPort = 53682),
            collections = LibraryCollections.all,
            maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
            documentMerges = DataSyncModule.folderDocumentMerges(),
        )
    }
}
