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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteFile
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import kotlinx.coroutines.CancellationException

/**
 * The documents the user put where this device held none, until a run has sent them or found them in step with the folder:
 * what tells a file put back after a deletion from one another device deleted, which no index and no listing can say. The app
 * marks each before it writes the file, under the library's file lock, with a generation later than any before it; sync's own
 * writes are never marked. Keys are [folded].
 *
 * A mark counts only where the folder does not list its file, which then goes up instead of being deleted here, and after a
 * run cut off, whose index may be older than what it sent: see [preparePass]. Everywhere else a marked file is any other.
 *
 * A mark counts only with its file, since an import marks its songs before it writes them: one without is removed as a pass
 * lists the library ([heldIn]), and one whose file sync itself writes, as it does ([SyncRun.onCreating]).
 */
internal interface CreatedFiles {

    /** The generation of every mark. */
    suspend fun marks(): Map<SyncKey, Long>

    /** The generation of the mark on [key], in any spelling, or null where it has none. */
    suspend fun markOf(key: SyncKey): Long?

    /** Removes the [marks] no later one has replaced. */
    suspend fun forget(marks: Map<SyncKey, Long>)

    /** Removes every mark, with the index they are held against. */
    suspend fun clear()
}

/**
 * Those of [marks] whose file is in [listing], which was read after them. Any other is forgotten: its file was deleted
 * again, which is carried out as any other deletion, or is still to be written, which marks it anew.
 */
internal suspend fun CreatedFiles.heldIn(listing: LocalListing, marks: Map<SyncKey, Long>, libraryFileLock: LibraryFileLock): Set<SyncKey> {
    val held = (listing.states.map { it.key } + listing.tooLarge + listing.unreadable).mapTo(hashSetOf()) { it.folded() }
    val (created, gone) = marks.entries.partition { it.key in held }
    if (gone.isNotEmpty()) libraryFileLock.withLock { forget(gone.associate { it.key to it.value }) }
    return created.mapTo(mutableSetOf()) { it.key }
}

/**
 * Those of [marks] a completed run needs no more though it sent nothing of their files: [index] has them at the revision
 * [listed] named. A folder whose listings lag is asked first, since one recorded from a listing that still showed a deleted
 * file, or an edited one as it was, would be read as another device's deletion or edit by the next run without its mark;
 * unanswered, every mark stays.
 */
internal suspend fun SyncFolder.marksInStep(
    marks: Map<SyncKey, Long>,
    index: Map<SyncKey, SyncIndexEntry>,
    listed: List<RemoteFile>,
    logger: Logger,
): Map<SyncKey, Long> {
    if (marks.isEmpty()) return emptyMap()
    val revisions = listed.associate { SyncKey(kind = it.kind, name = it.name).folded() to it.revision }
    val inStep = index.filter { (key, entry) -> key.folded().let { it in marks && revisions[it] == entry.remoteRevision } }
        .map { (key, entry) -> RemoteDeletion(kind = key.kind, name = key.name, expectedRevision = entry.remoteRevision) }
    val held = if (inStep.isEmpty() || !confirmsAbsences) inStep else try {
        val held = stillHolds(inStep)
        inStep.filter { held[it] == it.expectedRevision }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        logger.log("Sync: could not ask the folder about ${inStep.size} files put here: ${exception.message}")
        emptyList()
    }
    return held.map { SyncKey(kind = it.kind, name = it.name).folded() }.associateWith(marks::getValue)
}
