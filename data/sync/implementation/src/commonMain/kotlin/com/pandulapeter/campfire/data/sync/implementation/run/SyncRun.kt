/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.sync.implementation.RemoteFileState
import com.pandulapeter.campfire.data.sync.implementation.index.SyncIndexDocument
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.api.hashing.localContentHash
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject

/** What stays the same for the whole of one [SyncEngine.synchronize] call, handed to everything a run does. */
internal class SyncRun(
    val provider: SyncFolder,
    val accountId: String,
    val lastSyncedAt: Long,
    /** Whether the run takes up one that was cut off, whose last transfers the index may not know (`SyncIndexDocument.isRunInProgress`). */
    val isAfterCutOff: Boolean,
    private val createdFiles: CreatedFiles,
    val onProgress: (SyncProgress) -> Unit,
    val onIndexChanged: suspend (snapshot: () -> SyncIndexDocument) -> Unit,
    val onLocalFileChanged: suspend (SyncKey) -> Unit,
) {

    /**
     * The marks of [CreatedFiles] the run has settled so far, handed out with every index that says so
     * (`SyncIndexDocument.settledMarks`), whose saving is what removes them. Read and written where the pass's results are,
     * under their lock.
     */
    val settledMarks = mutableMapOf<SyncKey, Long>()

    /** [settledMarks] as the last pass left them: the next one no longer minds those, whether removed by then or not. */
    private var settledByEarlierPasses = emptyMap<SyncKey, Long>()

    fun onPassEnded() {
        settledByEarlierPasses = settledMarks.toMap()
    }

    /** The marks still to be settled, see [CreatedFiles.marks]. */
    suspend fun marks() = createdFiles.marks().filterNot { (key, generation) -> settledByEarlierPasses[key] == generation }

    /** The mark on [key] still to be settled, see [CreatedFiles.markOf]. */
    suspend fun markOf(key: SyncKey) = createdFiles.markOf(key)?.takeUnless { settledByEarlierPasses[key.folded()] == it }

    /**
     * Sync is about to write [key], which this device holds no file under: a mark on the name is an import's that has not
     * written the file yet, and would make this one the user's. Called under the library's file lock.
     */
    suspend fun onCreating(key: SyncKey) {
        createdFiles.markOf(key)?.let { createdFiles.forget(mapOf(key.folded() to it)) }
    }

    /**
     * The first refusal of a full account, which ends the run once the requests under way have their answers: an upload cut
     * off beside it would stay in [SyncIndexEntry.sent] though refused too, and an edit taken back would go up for ever.
     */
    val accountFull = MutableStateFlow<SyncRemoteStorageFullException?>(null)

    /**
     * The smallest file this device refused for space during the run, which only falls: nothing as large is fetched again
     * until the next run, which starts knowing nothing and so finds the space freed meanwhile.
     */
    private val smallestRefusedSize = MutableStateFlow(Long.MAX_VALUE)

    fun onRefusedForSpace(size: Long) = smallestRefusedSize.update { minOf(it, size) }

    fun wasRefusedForSpace(size: Long) = size >= smallestRefusedSize.value
}

/**
 * What stays the same for one pass of a run: the [index] the pass was planned from, the cloud folder's files as it
 * listed them, and what [preparePass] worked out. [largeFiles] are the ones large on either side (over `SyncEngine`'s
 * `largeFileThreshold`), and [imageReferences] what the referencing documents here named when the pass listed them
 * (`LocalListing.imageReferences`).
 * [missingFolders] are those of the question this pass is carried out ahead of, and empty in any other: every index the
 * pass reports names them, so that a run cut short still leaves them asked about.
 * [plantedFilesGoUp] is in every one of them too, see `SyncIndexDocument.plantedFilesGoUp`.
 */
internal class SyncPass(
    val run: SyncRun,
    val index: Map<SyncKey, SyncIndexEntry>,
    val remoteFiles: Map<SyncKey, RemoteFileState>,
    val caseCollisions: Set<SyncKey>,
    val syncedPreferences: JsonObject?,
    val largeFiles: Set<SyncKey>,
    val imageReferences: Map<SyncKey, Set<String>>?,
    val missingFolders: Set<SyncCollection>,
    val plantedFilesGoUp: Boolean,
) {

    /**
     * Every file the folder listed or the index knows, [folded]: the names a conflict copy may not take, and those that
     * make a numbered file more than a copy left here, worked out once for the pass rather than once per conflict.
     */
    val foldedKnownKeys: Set<SyncKey> by lazy { (remoteFiles.keys + index.keys).mapTo(hashSetOf()) { it.folded() } }

    /** Whether the file [key], which both sides held as the pass was planned, is one this device meets there for the first time. */
    fun isFirstMeeting(key: SyncKey) = index[key]?.localHash.isNullOrEmpty()

    /** The hashes of the documents that went out and were not refused, whether or not an answer came. */
    private val gone = MutableStateFlow(emptyMap<SyncKey, String>())

    /**
     * An upload of a document, noted in [gone] unless the service refuses it. A conflict is no refusal: a write that landed
     * unanswered, was written over by another device, and was sent again answers one too.
     */
    suspend fun send(key: SyncKey, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        gone.update { it + (key to localContentHash(bytes)) }
        return try {
            run.provider.upload(key.kind, key.name, bytes, expectedRevision)
        } catch (exception: Exception) {
            if (exception !is CancellationException && exception !is SyncNetworkException) gone.update { it - key }
            throw exception
        }
    }

    /** [entry] of the [index], naming in [SyncIndexEntry.sent] what went out for [key] in this pass alone. */
    fun withGone(key: SyncKey, entry: SyncIndexEntry) = gone.value[key]?.let { entry.copy(sent = entry.sent + it) } ?: entry

    /** The index a run cut short during this pass leaves, knowing [entries]; [ownedFieldsIn] is the folder document's. */
    fun unfinishedIndex(entries: Map<SyncKey, SyncIndexEntry>, ownedFieldsIn: (base: JsonObject?) -> Set<String>) = SyncIndexDocument.of(
        providerId = run.provider.id.id,
        accountId = run.accountId,
        lastSyncedAt = run.lastSyncedAt,
        index = entries,
        syncedPreferences = syncedPreferences,
        syncedPreferencesFields = ownedFieldsIn(syncedPreferences),
    ).copy(
        isRunInProgress = true,
        missingFolders = missingFolders.mapTo(mutableSetOf()) { it.id },
        plantedFilesGoUp = plantedFilesGoUp,
        settledMarks = run.settledMarks.toMap(),
    )
}
