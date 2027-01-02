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
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksDocument
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksEntry
import com.pandulapeter.campfire.data.sync.implementation.shared.SharedLinksFormat
import kotlin.time.Duration

/**
 * One cloud account that the devices of [TwoDeviceSyncTest] and [SyncSimulation] sync with, whatever service it is:
 * each device connects with [connect] and gets providers of its own, and the tests read the folder through [view] and
 * change what the service does through the hooks, which run before the call they are named for, as the devices'
 * providers make it.
 */
internal interface TestCloud {

    val id: SyncProviderId

    /** Whether its providers answer `stillHolds` truthfully, as one whose listings may be wrong must. */
    val confirmsAbsences: Boolean

    /**
     * Whether the folder itself may hold one name more than once while devices write, which its providers' listings
     * resolve into unique names, as Google Drive's does. Settled, every cloud holds each name once.
     */
    val repeatsNames: Boolean

    /**
     * Whether a provider may be called again from inside one of its own requests, as a hook does when a user acts on the
     * device while its run waits for an answer. Google Drive's holds a lock across some of its requests (the batch of new
     * ids), which a call made there would wait for while the request waits for the call; the app's own actions never
     * hold up a run's request like that, so the simulation takes none that calls the provider there.
     */
    val isReentrant: Boolean

    /**
     * Whether any request may hold back every other call of its device's, as Dropbox's do once a rate limit has the provider
     * send one at a time. Then not even a stop may come from inside a request of the device's own run, as it may over
     * Google Drive's, whose locked requests a stop never meets.
     */
    val sendsOneAtATime: Boolean get() = false

    /**
     * Whether a new process of the app may list the folder older than what the device wrote before its last one ended,
     * as Google Drive's provider may, whose memory of its own writes ([TestCloud]'s listing faults aside) is the
     * process's. Otherwise a listing is never older than the device's last run, as `SyncFolder.list` promises.
     */
    val forgetsOwnWritesOnRestart: Boolean get() = false

    /**
     * Told of a song's or setlist's bytes a deletion took with it though they were newer than what it was to delete, where
     * the deleting device could not ask what it took, and so could not put it back: a run cut off there, or refused.
     */
    var onEditTaken: (ByteArray) -> Unit
        get() = {}
        set(_) = Unit

    /**
     * One device connecting: the stored connection, from which each call of the answer starts a process of the app, with
     * a provider of its own over the same credentials, which knows the [collections] of the version running then.
     * Connecting again is a disconnect and a new connection.
     */
    fun connect(collections: () -> SyncCollections = { LibraryCollections.all }): () -> SyncProvider

    /** The folder as it is now, whatever a listing would answer. */
    fun view(): CloudView

    /**
     * Before every request during which another device may act: a listing or a download, or, for a service reached
     * through HTTP requests, each of those.
     */
    var onRequest: suspend (CloudRequest) -> Unit

    var onDownload: suspend (SyncKey) -> Unit

    var onUpload: suspend (SyncKey) -> Unit

    var onDelete: suspend () -> Unit

    /** Told of every song, setlist, or file a device's deletion took out of the folder, once its request ended. */
    var onDeleted: (SyncKey) -> Unit

    var onUploadDocument: suspend (String) -> Unit

    var onUploadSharedFile: suspend (String) -> Unit

    /** Told of every shared copy an upload wrote. */
    var onSharedFileWritten: (String) -> Unit

    var onDeleteSharedFile: suspend (String) -> Unit

    /** What the next listing answers in place of the folder as it is (see [FakeSyncProvider.listingFault]). */
    var listingFault: FakeSyncProvider.ListingFault?

    /** Where the next batch deletion stops part way (see [FakeSyncProvider.deletionPause]). */
    var deletionPause: FakeSyncProvider.DeletionPause?

    /** Names whose deletion the service refuses. */
    var refusedDeletions: Set<String>

    /** How many folder documents the devices downloaded. */
    val documentDownloadCount: Int

    /** How many writes and deletions the folder has taken: what [FakeSyncProvider.ListingFault.Stale] counts in. */
    val writes: Int

    /** Something outside Campfire writing [bytes] over the file [key] in the folder. */
    fun writeElsewhere(key: SyncKey, bytes: ByteArray)

    /** Every device's network back, once a run that lost it has ended. */
    fun restoreNetwork() = Unit

    /**
     * What a settled folder breaks in the service's own terms, beyond what [view] shows: for a service whose names repeat,
     * a second live file where the provider resolves names into one, and what that hides.
     */
    fun settledProblems(): List<String> = emptyList()

    /** Whether the link of [entry], whose copy is in the folder, serves that copy, for a service that gives every new file another. */
    fun serves(entry: SharedLinksEntry) = true

    /**
     * The service deleting for good what its history of deleted files holds, as a trash's purge does: false for one whose
     * history is kept.
     */
    fun purgeTrash() = false

    /** The service's time and its providers' moving on by [duration], for a service whose providers keep time. */
    fun elapse(duration: Duration) = Unit
}

/**
 * A request of a device's provider that a hook of [TestCloud.onRequest] runs before, about the file [key] where it is
 * about one. Where the request is one of the service's own HTTP requests, which a failure thrown by the hook would only
 * have retried, [dropConnection] lets it land and loses its answer, the device offline from then until
 * [TestCloud.restoreNetwork], [loseAnswer] lets it land and loses its answer alone, so the provider sends it again,
 * and [refuse] answers it with the service's refusal; all are null elsewhere, as is [isWrite], whether it changes the
 * folder.
 */
internal class CloudRequest(
    val key: SyncKey?,
    val isWrite: Boolean? = null,
    val dropConnection: (() -> Unit)? = null,
    val loseAnswer: (() -> Unit)? = null,
    val refuse: (() -> Unit)? = null,
)

/**
 * The folder of a [TestCloud] as it is: [files] every song, setlist, and file it holds live, under the names it holds
 * them by (twice where the cloud [TestCloud.repeatsNames]), [deleted] what its history of deleted files can give back,
 * [documents] its folder documents, and [sharedFiles] the shared copies by share id.
 */
internal class CloudView(
    val files: List<Pair<SyncKey, StoredFile>>,
    val deleted: List<Pair<SyncKey, ByteArray>>,
    val documents: Map<String, StoredFile>,
    val sharedFiles: Map<String, StoredFile>,
) {

    /** The registry of shared links, or an empty one where there is none. */
    fun registry() = documents[SharedLinksFormat.NAME]
        ?.let { (SharedLinksFormat.decode(it.bytes.decodeToString()) as SharedLinksFormat.Decoded.Readable).document }
        ?: SharedLinksDocument()

    fun entryOf(shareId: String) = registry().links.single { it.shareId == shareId }

    /** The shared copy [shareId], as text. */
    fun copyOf(shareId: String) = sharedFiles.getValue(shareId).bytes.decodeToString()
}

/** A file's bytes as the folder holds them, and the revision a provider names them by. */
internal class StoredFile(val bytes: ByteArray, val revision: String)

/**
 * Puts [entries] in the registry and uploads a copy for each of them with [copy] bytes, as sharing them on another device
 * would, through a provider of its own.
 */
internal suspend fun TestCloud.share(vararg entries: SharedLinksEntry, copy: ByteArray = "copy".encodeToByteArray()) {
    val provider = connect()()
    val listing = provider.list()
    entries.forEach { entry ->
        provider.uploadSharedFile(entry.shareId, copy, listing.sharedFiles.firstOrNull { it.shareId == entry.shareId }?.revision)
    }
    val registry = view().registry().let { it.copy(links = it.links + entries) }
    provider.uploadDocument(SharedLinksFormat.NAME, SharedLinksFormat.encode(registry).encodeToByteArray(), listing.documentRevisions[SharedLinksFormat.NAME])
}
