/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * Deletions, and the two questions asked of the folder by id rather than of a listing: whether a file the listing left
 * out is still there ([stillHolds]), and bringing back one deleted ([restoreDeleted]).
 */
internal class DriveDeletions(
    private val requests: DriveRequests,
    private val ids: DriveIds,
    private val view: DriveFolderView,
    private val logger: Logger,
) {

    /**
     * Six files at once (Drive trashed about eight a second so, refusing none). A deletion knowing a revision asks the file
     * by id first: gone, or trashed already (deleted by another device, or replaced by its edit), is deleted, and is left
     * as it is; a head that moved means the file changed since, and is left too, counted as deleted, as the contract says,
     * for the next run to see as changed. Else it is trashed and marked deleted in one call, asking for the head in the
     * answer, and a head that moved in between is taken out of the trash again, its mark removed in the same call. The mark
     * is what keeps it deleted once its folder is taken back out of the trash, which brings back every file in it
     * ([DriveListing]). The trash must never be undone for a file that was in it before: one another
     * device deleted would come back for good, and one it replaced until a listing trashes it again ([DriveListing]). The
     * trash's own answer cannot tell that file apart, since a version a writer outside Campfire changed during an edit
     * stands live with the same mark (`DriveUploads`), so only the look first can. A deletion can never destroy an edit
     * made meanwhile, since an edit is another file.
     */
    suspend fun delete(deletions: List<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> = coroutineScope {
        val permits = Semaphore(PARALLEL_DELETIONS)
        deletions.map { deletion -> async { permits.withPermit { deletion to deleteOne(deletion).also { onFinished(1) } } } }.awaitAll()
            .mapNotNull { (deletion, failure) -> failure?.let { deletion to it } }.toMap()
    }

    private suspend fun deleteOne(deletion: RemoteDeletion): String? {
        val role = DriveRole.Collection(deletion.kind)
        val id = deletion.expectedRevision?.let(DriveRevision::idOf) ?: view.fileNamed(role, deletion.name)?.id ?: return null
        val expectedHead = deletion.expectedRevision?.let(DriveRevision::headOf)
        return try {
            val before = if (expectedHead == null) null else requests.get(id) ?: return null
            if (before != null && (before.trashed || before.headRevisionId != expectedHead)) return null
            val trashed = requests.update(id = id, trashed = true, appProperties = mapOf(DriveRequests.DELETED to true.toString())) ?: return null
            if (expectedHead != null && trashed.headRevisionId != expectedHead) {
                val restored = requests.update(id = id, trashed = false, appProperties = mapOf(DriveRequests.DELETED to null))
                // Another device's edit may have trashed it as replaced between the two requests, which the second one
                // undid: its mark tells, and the replacement's trash is put back.
                val supersededBy = restored?.appProperties?.get(DriveRequests.SUPERSEDED_BY)
                if (supersededBy != null && supersededBy != before?.appProperties?.get(DriveRequests.SUPERSEDED_BY)) {
                    requests.update(id = id, trashed = true)
                }
            } else {
                view.trashed(role, id)
            }
            null
        } catch (exception: DriveApiException) {
            exception.reason.ifEmpty { "${exception.statusCode}" }
        }
    }

    /**
     * Held where the file is live under a folder of its collection, or trashed and superseded by a file that is: an edit
     * whose new file the listing does not show yet. The song is there, in its next version, and must not be deleted here.
     * A folder the last look did not find (a search that lagged behind a duplicate) is asked by id, and is the
     * collection's while it is live and marked as it. As many at once as deletions go: a library folder lost makes this
     * every file of the library.
     */
    suspend fun stillHolds(files: List<RemoteDeletion>, onAnswered: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> = coroutineScope {
        val library = view.library()
        val permits = Semaphore(PARALLEL_DELETIONS)
        val foldersAsked = FoldersAsked()
        files.map { deletion ->
            async {
                permits.withPermit {
                    val revision = deletion.expectedRevision ?: return@withPermit null
                    val folders = library.folderIds(DriveRole.Collection(deletion.kind))
                    var current = requests.get(DriveRevision.idOf(revision))
                    var followed = 0
                    while (current != null && current.trashed && followed < MAXIMUM_REPLACEMENTS_FOLLOWED) {
                        current = current.appProperties[DriveRequests.SUPERSEDED_BY]?.let { requests.get(it) }
                        followed++
                    }
                    // Held under the name asked about, not merely held: a file DriveListing numbered aside as a conflict
                    // copy is still there by its id, but the name it was asked under now leads elsewhere, and answering it
                    // held would keep this device's copy of that name for good.
                    val listedName = current?.let { view.knownFile(it.id)?.second ?: it.name }
                    val isHeld = current != null && !current.trashed && listedName != null && LibraryFiles.isSameLibraryName(listedName, deletion.name) &&
                        current.parents.any { it in folders || foldersAsked.isFolderOf(deletion.kind, it) }
                    if (isHeld) deletion to DriveRevision.of(id = current.id, headRevisionId = current.headRevisionId.orEmpty()) else null
                }.also { onAnswered(1) }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    /** The folders [stillHolds] asked about by id, each asked once. */
    private inner class FoldersAsked {
        private val mutex = Mutex()
        private val answers = mutableMapOf<String, Boolean>()

        suspend fun isFolderOf(kind: SyncCollection, id: String): Boolean {
            mutex.withLock { answers[id] }?.let { return it }
            val folder = requests.get(id)
            val isOfKind = folder != null && folder.isFolder && !folder.trashed && folder.appProperties[DriveRequests.CAMPFIRE_MARK] == kind.id
            return isOfKind.also { mutex.withLock { answers[id] = it } }
        }
    }

    /**
     * The newest trashed file of the name in its collection's folders that a deletion trashed, else the newest of those
     * trashed as a duplicate or an older version (marked `supersededBy`, which may be a damaged copy), written again as a
     * new file under its own spelling; any refusal is "not restored". Never taken out of the trash: that keeps its
     * revision, which a device whose index still holds it (a run killed before its index was saved) would take for the
     * copy it already has, and never download again. A new file is a new revision, as a restore is on Dropbox.
     */
    suspend fun restoreDeleted(kind: SyncCollection, name: String): Boolean = try {
        val role = DriveRole.Collection(kind)
        val library = view.library()
        val newest = library.folderIds(role).flatMap { requests.children(it, trashed = true) }
            .filter { !it.isFolder && it.headRevisionId != null && LibraryFiles.isSameLibraryName(it.name, name) }
            .maxWithOrNull(compareBy<DriveFileResource> { it.appProperties[DriveRequests.SUPERSEDED_BY] == null }.then(DriveFolders.CREATION_ORDER))
        val media = newest?.let { requests.media(it.id, declaredSize = it.size?.toLongOrNull() ?: 0, maxSize = kind.maxSize) }
        val restored = (media as? DriveRequests.Media.Read)?.let { read ->
            ids.creating { id -> requests.createFile(id = id, name = newest.name, parentId = library.target(role).id, bytes = read.bytes) }.toDriveFile()
        }
        restored?.let { view.written(role, it) }
        restored != null
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: DriveApiException) {
        logger.log("Could not restore a deleted Google Drive file: ${exception.message}")
        false
    }

    private companion object {
        const val PARALLEL_DELETIONS = 6
        const val MAXIMUM_REPLACEMENTS_FOLLOWED = 5
    }
}
