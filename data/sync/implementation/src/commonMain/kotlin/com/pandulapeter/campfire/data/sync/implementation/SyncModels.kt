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
import com.pandulapeter.campfire.data.model.library.SyncCollections

/**
 * One file, on either side of the sync. Each collection is a folder of its own, so a name alone would not identify
 * anything.
 */
internal data class SyncKey(
    val kind: SyncCollection,
    val name: String,
) {

    /** How the key is written in `sync-index.json`, and the shape of a remote path: `songs/Artist - Title.cho`. */
    val path get() = "${kind.id}/$name"

    companion object {

        fun fromPath(path: String, collections: SyncCollections): SyncKey? {
            val kind = collections.byId(path.substringBefore('/')) ?: return null
            return path.substringAfter('/', "").takeIf { it.isNotEmpty() }?.let { SyncKey(kind = kind, name = it) }
        }
    }
}

/** A local file, identified by the hash of its content - never by its modification time, see `localContentHash`. */
internal data class LocalFileState(
    val key: SyncKey,
    val hash: String,
)

/** A remote file, identified by whatever the provider calls a revision. Opaque here: only ever compared for equality. */
internal data class RemoteFileState(
    val key: SyncKey,
    val revision: String,
    val contentHash: String?,
    /**
     * In bytes. Never part of any decision about what changed; only what keeps the engine from downloading a file over
     * its limit, and what moves a large one alone.
     */
    val size: Long = 0,
)

/**
 * What the last successful run left behind for one file: the pair that was in step at that moment. An empty [localHash] is no
 * file's: the folder's half still stands, but whatever is here now is not what the run saw.
 *
 * [sent] are the hashes the file had each time a run was about to send it since, with no answer recorded: the folder may hold
 * any of them. A file that differs from one of them was changed since it was sent, back to [localHash] where it holds that.
 */
internal data class SyncIndexEntry(
    val localHash: String,
    val remoteRevision: String,
    val sent: Set<String> = emptySet(),
) {

    /** Whether the user changed the file here, which holds [hash] now, since the run that left this. */
    fun isChangedBy(hash: String) = hash != localHash || sent.any { it != hash }
}

/**
 * One thing the sync run has to do. Deliberately data rather than behaviour: this is the part of sync that is worth
 * testing, and it is only testable while it stays a pure function of three lists.
 */
internal sealed interface SyncOperation {

    val key: SyncKey

    /** The remote version is newer and comes down under its own name. */
    data class Download(override val key: SyncKey, val revision: String) : SyncOperation

    /** The local version is newer and goes up. [expectedRevision] is null when the file is new to the remote. */
    data class Upload(override val key: SyncKey, val expectedRevision: String?) : SyncOperation

    /**
     * [plantedHash]: a file the app planted, never synced, that the folder does without (`withUntouchedPlantedFilesLeftBehind`),
     * deleted only while it still holds those bytes rather than the ones the index knows, and never counted by the
     * deletion guard.
     */
    data class DeleteLocal(override val key: SyncKey, val plantedHash: String? = null) : SyncOperation

    data class DeleteRemote(override val key: SyncKey, val revision: String) : SyncOperation

    /**
     * Changed on both sides. Nothing is merged and nothing is thrown away: the local version keeps the name, and the
     * remote one is written next to it under a free one, exactly as an import that collides would be - the other way
     * round for a file the index has never seen, and except a setlist whose versions differ only in the day each
     * device gave it, which takes the remote one (see `ConflictResolver`).
     *
     * [isTwinOfDeletion]: the index has never seen the file, and the same plan deletes the bytes it holds here from the
     * folder under another name. Found the same on both sides, it is a rename that a listing older than the folder may
     * show under both names, so it is asked of the folder (`SyncFolder.stillHolds`) before it is recorded in step.
     */
    data class Resolve(
        override val key: SyncKey,
        val revision: String,
        val isTwinOfDeletion: Boolean = false,
    ) : SyncOperation

    /** Gone from both sides, so the index entry goes too. */
    data class Forget(override val key: SyncKey) : SyncOperation
}
