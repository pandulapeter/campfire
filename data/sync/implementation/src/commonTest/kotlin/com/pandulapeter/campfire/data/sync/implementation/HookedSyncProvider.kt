/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDocument
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteListing
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.coroutines.ContinuationInterceptor

/**
 * One device's process's real provider, [delegate], with [cloud]'s hooks run before its calls. [listing] and [deleting] are
 * what the cloud does around a listing and a deletion, and [onDownloadDocument] counts the folder documents.
 *
 * Every call a device's sharing action makes runs on [dispatcher], the test's: those actions run unconfined, where a wait
 * of the provider's before it sends a request again would be waited in real time.
 */
internal class HookedSyncProvider(
    private val cloud: TestCloud,
    private val delegate: SyncProvider,
    private val dispatcher: CoroutineDispatcher,
    private val onDownloadDocument: () -> Unit,
    private val listing: suspend (list: suspend () -> RemoteListing) -> RemoteListing = { it() },
    private val deleting: suspend (
        deletions: List<RemoteDeletion>,
        onFinished: suspend (count: Int) -> Unit,
        delete: suspend (List<RemoteDeletion>) -> Map<RemoteDeletion, String>,
    ) -> Map<RemoteDeletion, String>,
) : SyncProvider by delegate {

    override suspend fun list() = onTestTime { listing { delegate.list() } }

    override suspend fun download(kind: SyncCollection, name: String, maxSize: Long): RemoteDocument {
        cloud.onDownload(SyncKey(kind = kind, name = name))
        return delegate.download(kind, name, maxSize)
    }

    override suspend fun downloadDocument(name: String): RemoteDocument? = onTestTime {
        onDownloadDocument()
        delegate.downloadDocument(name)
    }

    override suspend fun upload(kind: SyncCollection, name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        cloud.onUpload(SyncKey(kind = kind, name = name))
        return delegate.upload(kind, name, bytes, expectedRevision)
    }

    override suspend fun delete(deletions: List<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit) =
        deleting(deletions, onFinished) { delegate.delete(it, onFinished) }

    override suspend fun uploadDocument(name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult = onTestTime {
        cloud.onUploadDocument(name)
        delegate.uploadDocument(name, bytes, expectedRevision)
    }

    override suspend fun uploadSharedFile(shareId: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult = onTestTime {
        cloud.onUploadSharedFile(shareId)
        delegate.uploadSharedFile(shareId, bytes, expectedRevision).also { if (it is RemoteWriteResult.Written) cloud.onSharedFileWritten(shareId) }
    }

    override suspend fun deleteSharedFile(shareId: String, linkParts: List<String>) = onTestTime {
        cloud.onDeleteSharedFile(shareId)
        delegate.deleteSharedFile(shareId, linkParts)
    }

    override suspend fun createSharedLink(shareId: String) = onTestTime { delegate.createSharedLink(shareId) }

    override suspend fun hasSharedFile(shareId: String, linkParts: List<String>) = onTestTime { delegate.hasSharedFile(shareId, linkParts) }

    private suspend fun <T> onTestTime(call: suspend () -> T) =
        if (currentCoroutineContext()[ContinuationInterceptor] === Dispatchers.Unconfined) withContext(dispatcher) { call() } else call()
}
