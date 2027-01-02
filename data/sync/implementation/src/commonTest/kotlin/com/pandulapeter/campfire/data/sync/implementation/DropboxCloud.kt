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
import com.pandulapeter.campfire.data.source.remote.implementation.dropbox.DropboxConfiguration
import com.pandulapeter.campfire.data.source.remote.implementation.dropbox.dropboxSyncProvider
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropbox
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropboxCredentials
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropboxEntry
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropboxError
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropboxRequest
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.httpClient
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.random.Random

/**
 * One Dropbox account in memory ([dropbox]), synced through the real provider, built by its public factory: every device
 * that connects stores credentials of its own, and every process of it gets a provider and an HTTP client of its own, on
 * [dispatcher], the test's, so that no request runs ahead of its virtual time.
 *
 * As in [DriveCloud], [onRequest] runs before every HTTP request, and what happens to one device's network happens to its
 * requests alone. A batch deletion pauses between two looks at its job, and goes on to its end whatever becomes of the
 * device that asked for it. [listingFault] does nothing: Dropbox's listings were always current and whole when measured.
 * Given [faults], Dropbox also does on its own what a busy one was measured doing, answering one write in eight with a
 * rate limit, listing in pages of a few entries now and then, taking an edit with a deletion that names the revision before
 * it, and expiring the access tokens, good for four hours, once.
 */
internal class DropboxCloud(
    private val dispatcher: CoroutineDispatcher,
    private val logger: Logger = Logger.Standard,
    private val faults: Random? = null,
) : TestCloud {

    val dropbox = FakeDropbox()

    override val id = SyncProviderId.DROPBOX

    override val confirmsAbsences = false

    override val repeatsNames = false

    override val isReentrant = false

    override val sendsOneAtATime = true

    override var onEditTaken: (ByteArray) -> Unit = {}

    override var onRequest: suspend (CloudRequest) -> Unit = {}

    override var onDownload: suspend (SyncKey) -> Unit = {}

    override var onUpload: suspend (SyncKey) -> Unit = {}

    override var onDelete: suspend () -> Unit = {}

    override var onDeleted: (SyncKey) -> Unit = {}

    override var onUploadDocument: suspend (String) -> Unit = {}

    override var onUploadSharedFile: suspend (String) -> Unit = {}

    override var onSharedFileWritten: (String) -> Unit = {}

    override var onDeleteSharedFile: suspend (String) -> Unit = {}

    override var listingFault: FakeSyncProvider.ListingFault?
        get() = null
        set(_) = Unit

    override var deletionPause: FakeSyncProvider.DeletionPause? = null

    override var refusedDeletions = emptySet<String>()

    override var documentDownloadCount = 0

    override val writes get() = dropbox.changeCount

    private val devices = mutableMapOf<String, DropboxDevice>()

    /** The view of the folder as of a number of writes, which a simulation asks for several times a step. */
    private var viewAt: Pair<Int, CloudView>? = null

    /** Requests whose answer is lost once they land, and those refused instead, by identity. */
    private val lostAnswers = mutableListOf<FakeDropboxRequest>()
    private val refusedRequests = mutableListOf<FakeDropboxRequest>()

    private var requestsUntilExpiry = faults?.nextInt(EXPIRES_WITHIN_REQUESTS) ?: 0

    init {
        dropbox.beforeRequest = ::beforeRequest
        dropbox.landsThenTimesOut = { request -> lostAnswers.removeAll { it === request }.also { if (it) deviceOf(request)?.deletion?.isDisturbed = true } }
        dropbox.answerInstead = { request ->
            when {
                refusedRequests.removeAll { it === request } -> {
                    deviceOf(request)?.deletion?.isDisturbed = true
                    FakeDropboxError(status = 409, summary = "other")
                }
                request.isWrite && faults?.nextInt(8) == 0 -> FakeDropboxError.rateLimit()
                else -> null
            }
        }
        dropbox.refusedDeletions = { path -> path.substringAfterLast('/') in refusedDeletions }
        dropbox.overlooksWrite = { faults?.nextBoolean() == true }
        dropbox.onBatchDeleted = { request, file -> file.key?.let { deviceOf(request)?.deletion?.onDeleted(it, file) } }
    }

    override fun connect(collections: () -> SyncCollections): () -> SyncProvider {
        val device = DropboxDevice(tag = "device${devices.size}").also { devices[it.tag] = it }
        val credentials = FakeDropboxCredentials()
        return {
            HookedSyncProvider(
                cloud = this,
                delegate = dropboxSyncProvider(
                    configuration = CONFIGURATION.copy(collections = collections()),
                    credentials = credentials,
                    logger = logger,
                    dispatcher = dispatcher,
                    createHttpClient = { dropbox.httpClient(dispatcher).taggedAs(device.tag) },
                ),
                dispatcher = dispatcher,
                onDownloadDocument = { documentDownloadCount++ },
                deleting = { deletions, _, delete -> deleting(device, deletions, delete) },
            )
        }
    }

    override fun view() = viewAt?.takeIf { it.first == writes }?.second ?: CloudView(
        files = dropbox.files().mapNotNull { file -> file.key?.let { it to file.stored() } },
        deleted = dropbox.deletedFiles().mapNotNull { file -> file.key?.let { it to file.bytes!! } },
        documents = dropbox.files().filter { it.path.count { character -> character == '/' } == 1 }.associate { it.name to it.stored() },
        sharedFiles = sharedCopies(),
    ).also { viewAt = writes to it }

    private fun sharedCopies() = dropbox.files().filter { it.lowerPath.startsWith(SHARED_FOLDER) }
        .associate { it.name.removeSuffix(SHARED_EXTENSION) to it.stored() }

    override fun writeElsewhere(key: SyncKey, bytes: ByteArray) {
        dropbox.write("/" + key.path, bytes)
    }

    /** A copy deleted and uploaded again is another file, which the link of the first never serves. */
    override fun serves(entry: SharedLinksEntry) = entry.providerId == id &&
        dropbox.linkOf(SHARED_FOLDER + entry.shareId + SHARED_EXTENSION)?.let { listOf(it.fileId, it.key) } == entry.linkParts

    override fun purgeTrash(): Boolean {
        dropbox.forgetDeletedFiles()
        devices.values.forEach { it.deletion?.isDisturbed = true }
        viewAt = null
        return true
    }

    override fun restoreNetwork() {
        devices.values.forEach { it.isOffline = false }
        lostAnswers.clear()
        refusedRequests.clear()
    }

    private fun deviceOf(request: FakeDropboxRequest) = request.parameters[DEVICE_PARAMETER]?.let(devices::get)

    private suspend fun beforeRequest(request: FakeDropboxRequest) {
        val device = deviceOf(request)
        if (device?.isOffline == true) throw SyncNetworkException("Offline")
        if (faults != null) {
            if (requestsUntilExpiry-- == 0) dropbox.expireTokens()
            dropbox.pageSize = if (faults.nextInt(4) == 0) 1 + faults.nextInt(5) else Int.MAX_VALUE
        }
        onRequest(
            CloudRequest(
                key = request.path?.removePrefix("/")?.let { SyncKey.fromPath(it, COLLECTIONS_WITH_NOTES) },
                isWrite = request.isWrite,
                dropConnection = {
                    lostAnswers += request
                    device?.isOffline = true
                },
                loseAnswer = { lostAnswers += request },
                refuse = { refusedRequests += request },
            ),
        )
        // Nothing runs between this and the request landing, so another device's look at its own job meets its own pace.
        val pace = if (request.call == "files/delete_batch/check") device?.deletion?.beforeCheck() else null
        dropbox.filesPerCheck = pace ?: FILES_PER_CHECK
    }

    /**
     * [delete] of [deletions], paused as [deletionPause] asks, which it takes, and every song, setlist, or file it removed
     * told to [onDeleted], also where the device never heard how it ended, whose [onEditTaken] is told what it can no longer ask.
     */
    private suspend fun deleting(
        device: DropboxDevice,
        deletions: List<RemoteDeletion>,
        delete: suspend (List<RemoteDeletion>) -> Map<RemoteDeletion, String>,
    ): Map<RemoteDeletion, String> {
        onDelete()
        val batch = DeletionBatch(pause = deletionPause.also { deletionPause = null }?.takeIf { deletions.size > 1 }, deletions = deletions)
        device.deletion = batch
        return try {
            delete(deletions).also { batch.isAnswered = true }
        } finally {
            dropbox.finishDeletions()
            device.deletion = null
            batch.deleted.forEach(onDeleted)
            if (!batch.isAnswered || batch.isDisturbed) batch.takenEdits.forEach(onEditTaken)
        }
    }

    private val FakeDropboxEntry.key get() = SyncKey.fromPath(path.removePrefix("/"), COLLECTIONS_WITH_NOTES)

    private fun FakeDropboxEntry.stored() = StoredFile(bytes = bytes!!, revision = revision!!)

    /** What one device's process holds of its network: a batch deletion under way, and whether it is offline. */
    private class DropboxDevice(val tag: String) {
        var isOffline = false
        var deletion: DeletionBatch? = null
    }

    /** The batch deletion of [deletions], stopped as [pause] asks between its first look at the job and its second. */
    private class DeletionBatch(private var pause: FakeSyncProvider.DeletionPause?, private val deletions: List<RemoteDeletion>) {

        val deleted = mutableListOf<SyncKey>()

        /** The files it deleted in a newer version than the one named. */
        val takenEdits = mutableListOf<ByteArray>()
        var isAnswered = false

        /** Whether an answer of it was lost or refused, or the history it asks for emptied. */
        var isDisturbed = false
        private var checks = 0

        fun onDeleted(key: SyncKey, file: FakeDropboxEntry) {
            deleted += key
            val named = deletions.firstOrNull { it.kind == key.kind && LibraryFiles.isSameLibraryName(it.name, key.name) }?.expectedRevision
            if (key.kind.isDocument && named != null && file.revision != named) takenEdits += file.bytes!!
        }

        /** How many files the look about to land lets the job delete, null for its usual pace. */
        suspend fun beforeCheck(): Int? {
            if (checks++ == 0) return pause?.after?.invoke(deletions.size)
            pause.also { pause = null }?.during?.invoke()
            return null
        }
    }

    private companion object {
        const val FILES_PER_CHECK = 7

        /** About as many requests as a simulation makes, so that most see their tokens expire at some point. */
        const val EXPIRES_WITHIN_REQUESTS = 150

        const val SHARED_FOLDER = "/shared/"
        const val SHARED_EXTENSION = ".zip"

        val CONFIGURATION = DropboxConfiguration(
            appKey = "test-key",
            redirect = OAuthRedirectConfiguration(scheme = "campfire", host = "oauth", desktopPort = 53682),
            collections = LibraryCollections.all,
            maxDocumentSize = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE,
        )
    }
}
