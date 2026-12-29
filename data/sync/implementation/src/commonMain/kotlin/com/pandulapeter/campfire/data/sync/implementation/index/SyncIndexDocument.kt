/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.index

import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonObject

/**
 * The on-disk shape of `sync-index.json`: what the last successful run saw, which is the only reason the next one
 * can tell a file that was deleted from one that has not arrived yet.
 *
 * [accountId] is part of it because an index describes one remote folder. Connecting a different account leaves it
 * meaningless, and acting on it would read that account's absent files as deletions of this one's files.
 *
 * An index filed under the key an earlier version used is taken over rather than ignored, see [adoptedBy].
 */
@Serializable
internal data class SyncIndexDocument(
    val providerId: String = "",
    val accountId: String = "",
    /** Milliseconds since the epoch, 0 when no run has finished yet. */
    val lastSyncedAt: Long = 0,
    /**
     * Written true before a run moves anything and false by one that got to its end: true, the index may not know the last
     * things sent and brought down, whether the app was killed, the network dropped before an answer, or the user stopped
     * the run. The next run takes that into account wherever it would tell an edit from a version sync moved
     * (`SyncRun.isAfterCutOff`), and one ending before it moves anything, or refused, leaves it as it found it.
     */
    val isRunInProgress: Boolean = false,
    /**
     * Whether the run [isRunInProgress] marks is one nobody asked for - the one a change to the library schedules.
     * Written and cleared together with [isRunInProgress], and read only by earlier versions, which took up only such
     * a run at launch and reported the others as interrupted: an index written now still tells them which it was after
     * a downgrade (see `data/CLAUDE.md`'s Stored formats).
     */
    val isAutomaticRunInProgress: Boolean = false,
    /** Keyed by `<collection id>/<name>` (Campfire's `songs/Artist - Title.cho`), see [SyncKey.path]. */
    val entries: Map<String, Entry> = emptyMap(),
    /**
     * The app's folder document (Campfire's `preferences.json`) as the last run that settled it left it on both sides,
     * the base its next three-way merge tells a change from a removal by (see `MergedFolderDocument`), or null where no
     * run has settled it yet. The name is Campfire's, kept since it is the stored key.
     */
    val syncedPreferences: JsonObject? = null,
    /**
     * The fields the version that wrote [syncedPreferences] owned, or null for an index written by Campfire 4.7.0, which
     * did not write it. See `MergedFolderDocument.baseIn`.
     */
    val syncedPreferencesFields: Set<String>? = null,
    /**
     * The folder's revision of the folder document whose content is exactly [syncedPreferences], or null where that is not
     * known. Written only by a run whose settle left that document in the folder (see `SyncRunner`); [of], which every
     * other write of a run starts from, leaves it null, so a run that ends any other way downloads the document next time.
     */
    val syncedPreferencesRevision: String? = null,
    /**
     * The ids of the collections whose folder was missing on this device when a run stopped to ask about deletions. Kept
     * while the question is open, since a file saved meanwhile makes the folder again and the files it held would then read
     * as deleted one by one. [of] leaves it out, so a run that completes clears it.
     */
    val missingFolders: Set<String> = emptySet(),
    /**
     * The id of the folder's moved note (`connection/LibraryMovedNotes`) the user chose to keep syncing despite, so that
     * it stops showing until another move writes a new one. Here, so that it goes with the connection. Not the engine's:
     * [of] leaves it out, and `SyncRunner` carries it over every write of a run from the index the run started from.
     */
    val dismissedLibraryMovedNote: String? = null,
    /**
     * True once a run of a device still joining this folder (no run completed, see `run/PlantedFiles.kt`) decided that the
     * files the app planted go up: the folder held no document then, or one of them was edited here. Kept by every write of
     * that run and of the runs taking it up, so that a run cut short after its first uploads does not read the folder
     * those uploads made as one in use. Read only while [lastSyncedAt] is 0; [of] leaves it out, and `SyncRunner`'s
     * final write of a completed run clears it.
     */
    val plantedFilesGoUp: Boolean = false,
    /** The marks of `run/CreatedFiles` this index has made needless, forgotten once it is stored (`SyncIndexStore`). Never written. */
    @Transient val settledMarks: Map<SyncKey, Long> = emptyMap(),
) {

    @Serializable
    data class Entry(
        val localHash: String = "",
        val remoteRevision: String = "",
        val sent: Set<String> = emptySet(),
    )

    fun toIndex(collections: SyncCollections): Map<SyncKey, SyncIndexEntry> = entries.mapNotNull { (path, entry) ->
        SyncKey.fromPath(path, collections)?.let {
            it to SyncIndexEntry(localHash = entry.localHash, remoteRevision = entry.remoteRevision, sent = entry.sent)
        }
    }.toMap()

    /** This document with the marker saying a run is going, and whether it is an automatic one. */
    fun markedAsRunning(isAutomatic: Boolean) = copy(isRunInProgress = true, isAutomaticRunInProgress = isAutomatic)

    /** [index] with what this document remembers of the connection beside the files, which [of] leaves out. */
    fun keptIn(index: SyncIndexDocument) = index.copy(dismissedLibraryMovedNote = dismissedLibraryMovedNote)

    /** This document as a run that is over leaves it, [isCutOff] where it may not know all that moved. */
    fun markedAsEnded(isCutOff: Boolean) = copy(isRunInProgress = isCutOff, isAutomaticRunInProgress = isCutOff && isAutomaticRunInProgress)

    /**
     * This document as [account]'s, if it is: an index written when the key was still the account's e-mail address
     * is filed under the new key instead of being ignored, which would cost the user every deletion made since the
     * run that wrote it. What says it is the same account is the address itself - the services keep those unique,
     * the index is removed on disconnect, and so the only index that can be found under this account's address is
     * the one the previous version wrote for it, and would have accepted on exactly the same evidence.
     *
     * The new key is on disk with the next write, after which this has nothing left to do. An index that belongs to
     * another account comes back unchanged, for the engine to disregard as before.
     */
    fun adoptedBy(account: SyncAccount) = if (accountId.isNotEmpty() && accountId == account.legacyIndexKey()) {
        copy(accountId = account.indexKey())
    } else {
        this
    }

    companion object {

        fun of(
            providerId: String,
            accountId: String,
            lastSyncedAt: Long,
            index: Map<SyncKey, SyncIndexEntry>,
            syncedPreferences: JsonObject?,
            syncedPreferencesFields: Set<String>,
        ) = SyncIndexDocument(
            providerId = providerId,
            accountId = accountId,
            lastSyncedAt = lastSyncedAt,
            syncedPreferences = syncedPreferences,
            syncedPreferencesFields = syncedPreferencesFields,
            isRunInProgress = false,
            isAutomaticRunInProgress = false,
            entries = index.entries.associate { (key, entry) ->
                key.path to Entry(localHash = entry.localHash, remoteRevision = entry.remoteRevision, sent = entry.sent)
            },
        )
    }
}
