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

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider

/**
 * [provider]'s folder as a [TestCloud]: every device gets the provider itself, which keeps no state of a process of its
 * own (but for a device that knows fewer collections, which lists theirs alone), and the hooks are its own, a listing and a download being where another device may act.
 */
internal class FakeCloud(val provider: FakeSyncProvider = FakeSyncProvider()) : TestCloud {

    override val id get() = provider.id

    override val confirmsAbsences get() = provider.confirmsAbsences

    override val repeatsNames = false

    override val isReentrant = true

    override var onRequest: suspend (CloudRequest) -> Unit = {}
        set(value) {
            field = value
            provider.onRequest = { key -> value(CloudRequest(key = key)) }
        }

    override var onDownload by provider::onDownload

    override var onUpload by provider::onUpload

    override var onDelete by provider::onDelete

    override var onDeleted by provider::onDeleted

    override var onUploadDocument by provider::onUploadDocument

    override var onUploadSharedFile by provider::onUploadSharedFile

    override var onSharedFileWritten by provider::onSharedFileWritten

    override var onDeleteSharedFile by provider::onDeleteSharedFile

    override var listingFault by provider::listingFault

    override var deletionPause by provider::deletionPause

    override var refusedDeletions by provider::refusedDeletions

    override val documentDownloadCount get() = provider.documentDownloadCount

    override val writes get() = provider.writes

    override fun connect(collections: () -> SyncCollections): () -> SyncProvider = {
        val known = collections()
        if (LibraryCollections.NOTES in known) provider else object : SyncProvider by provider {
            override suspend fun list() = provider.list().let { listing -> listing.copy(files = listing.files.filter { it.kind in known }) }
        }
    }

    override fun view() = CloudView(
        files = provider.files.map { (key, file) -> key to StoredFile(file.first, file.second) },
        deleted = provider.deletedFiles.toList(),
        documents = provider.documents.mapValues { (_, file) -> StoredFile(file.first, file.second) },
        sharedFiles = provider.sharedFiles.mapValues { (_, file) -> StoredFile(file.first, file.second) },
    )

    override fun writeElsewhere(key: SyncKey, bytes: ByteArray) = provider.writeElsewhere(key, bytes)
}
