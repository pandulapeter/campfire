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
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult

/** One device's process's Google Drive provider, [delegate], with [cloud]'s hooks run before its calls. */
internal class DriveDeviceProvider(
    private val cloud: DriveCloud,
    private val device: DriveCloud.DriveDevice,
    private val delegate: SyncProvider,
) : SyncProvider by delegate {

    override suspend fun list() = cloud.listing(device) { delegate.list() }

    override suspend fun download(kind: SyncCollection, name: String, maxSize: Long): RemoteDocument {
        cloud.onDownload(SyncKey(kind = kind, name = name))
        return delegate.download(kind, name, maxSize)
    }

    override suspend fun downloadDocument(name: String): RemoteDocument? {
        cloud.documentDownloadCount++
        return delegate.downloadDocument(name)
    }

    override suspend fun upload(kind: SyncCollection, name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        cloud.onUpload(SyncKey(kind = kind, name = name))
        return delegate.upload(kind, name, bytes, expectedRevision)
    }

    override suspend fun delete(deletions: List<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit) =
        cloud.deleting(device, deletions, onFinished) { delegate.delete(it, onFinished) }

    override suspend fun uploadDocument(name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        cloud.onUploadDocument(name)
        return delegate.uploadDocument(name, bytes, expectedRevision)
    }

    override suspend fun uploadSharedFile(shareId: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        cloud.onUploadSharedFile(shareId)
        return delegate.uploadSharedFile(shareId, bytes, expectedRevision).also { if (it is RemoteWriteResult.Written) cloud.onSharedFileWritten(shareId) }
    }

    override suspend fun deleteSharedFile(shareId: String, linkParts: List<String>) {
        cloud.onDeleteSharedFile(shareId)
        delegate.deleteSharedFile(shareId, linkParts)
    }
}
