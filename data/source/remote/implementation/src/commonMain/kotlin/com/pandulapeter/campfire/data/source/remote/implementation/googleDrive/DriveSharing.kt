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

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.api.sync.model.SharedLinkResult
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess

/**
 * Shared copies, `shared/<shareId>.zip`: the one exception to versions being files. A link is the file's id, so a copy
 * is made once (with a generated id, like a library file) and then **updated in place**, after checking that it is still
 * at the expected head; a clobber between the two is harmless, since every device builds the same copy from the same
 * library. A copy that is gone answers a conflict, never a new file: a new id would be served by no link.
 */
internal class DriveSharing(
    private val requests: DriveRequests,
    private val ids: DriveIds,
    private val view: DriveFolderView,
) {

    suspend fun upload(shareId: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        val name = nameOf(shareId)
        val library = view.library()
        val updated = if (expectedRevision == null) {
            if (liveCopies(shareId).isNotEmpty()) return RemoteWriteResult.Conflict
            ids.creating { id -> requests.createFile(id = id, name = name, parentId = library.target(DriveRole.Shared).id, bytes = bytes) }
        } else {
            val id = DriveRevision.idOf(expectedRevision)
            val current = requests.get(id)
            if (current == null || current.trashed || current.headRevisionId != DriveRevision.headOf(expectedRevision)) return RemoteWriteResult.Conflict
            try {
                requests.updateContent(id, bytes)
            } catch (exception: DriveApiException) {
                // Stopped by another device between the check and the update: gone, as the check would have said.
                if (exception.isNotFound) return RemoteWriteResult.Conflict else throw exception
            }
        }
        val file = updated.toDriveFile() ?: throw SyncNetworkException("Google Drive's answer to an upload named no revision.")
        view.written(DriveRole.Shared, file)
        return RemoteWriteResult.Written(file.revision)
    }

    /**
     * Lets anyone with the copy's id download it; asked again, Drive answers the same permission (S4). A Workspace domain
     * that forbids public links answers 400 `invalidSharingRequest`.
     */
    suspend fun createLink(shareId: String): SharedLinkResult {
        nameOf(shareId)
        val copy = liveCopies(shareId).firstOrNull() ?: return SharedLinkResult.Refused
        val response = requests.createPublicPermission(copy.id)
        if (response.status.isSuccess()) return SharedLinkResult.Created(provider = SyncProviderId.GOOGLE_DRIVE, parts = listOf(copy.id))
        if (response.status == HttpStatusCode.BadRequest && response.driveErrorReason() == "invalidSharingRequest") return SharedLinkResult.NotPublic
        // Drive limits how often an account may share, with a 403 of its own: a moment later the same share goes through.
        if (response.status == HttpStatusCode.Forbidden && response.driveErrorReason() == "sharingRateLimitExceeded") {
            throw SyncNetworkException("Google Drive is sharing too often right now.")
        }
        response.ensureDriveSuccess()
        return SharedLinkResult.Refused
    }

    /**
     * Deleted for good, which ends the link at once (S4); already gone is deleted. Looked for in every shared folder Drive
     * finds by its mark too: while there are two library folders, the list of shares is the two lists merged, so a share
     * stopped here may have its copy in the other library, which this process may not have found yet. [linkParts], where
     * the caller knows them, hold the id the link serves, which is asked by too: a listing lags a move, and the search
     * for marked folders may miss one for a while, so a fresh process may find the copy by nothing else.
     */
    suspend fun delete(shareId: String, linkParts: List<String>) {
        nameOf(shareId)
        (liveCopies(shareId, linkedIdOf(linkParts)) + copiesElsewhere(shareId)).distinctBy { it.id }.forEach { copy ->
            requests.delete(copy.id)
            view.trashed(DriveRole.Shared, copy.id)
        }
    }

    /** [linkParts], where the caller knows them, hold the id the link serves, which is asked by too. */
    suspend fun exists(shareId: String, linkParts: List<String>): Boolean {
        nameOf(shareId)
        return liveCopies(shareId, linkedId = linkedIdOf(linkParts)).isNotEmpty()
    }

    private fun linkedIdOf(linkParts: List<String>) = linkParts.singleOrNull()?.takeIf(FILE_ID::matches)

    /**
     * Asked of the copies alone, never answered from a listing that may leave one out (a copy missing once marks its
     * share dead for good): the shared folder listed now, the id the last listing or this process's write knew, every id
     * this process ever saw under the name (a copy a listing hides once it moved, merging a duplicate folder), and
     * [linkedId], the id the share's link serves, which a fresh process whose listing hides the copy knows only from the
     * list of shares; each confirmed by id, as a file, and by its name, since a list anyone can edit may name another file
     * (or a folder the user renamed to a copy's name, which a deletion for good would take with all it holds).
     */
    private suspend fun liveCopies(shareId: String, linkedId: String? = null): List<DriveFileResource> {
        val known = view.fileNamed(DriveRole.Shared, nameOf(shareId))?.id
        val listed = view.listRole(DriveRole.Shared)[LibraryFiles.identityKey(nameOf(shareId))]?.id
        val seen = view.idsSeen(DriveRole.Shared, nameOf(shareId))
        val folders = view.library().folderIds(DriveRole.Shared)
        return (listOfNotNull(listed, known, linkedId) + seen).distinct().mapNotNull { id ->
            requests.get(id)?.takeIf { copy ->
                !copy.trashed && !copy.isFolder && LibraryFiles.isSameLibraryName(copy.name, nameOf(shareId)) && copy.parents.any { it in folders || isSharedFolder(it) }
            }
        }
    }

    private suspend fun copiesElsewhere(shareId: String): List<DriveFileResource> {
        val known = view.library().folderIds(DriveRole.Shared)
        return requests.foldersMarked(DriveFolders.SHARED_MARK).filter { it.id !in known }.flatMap { folder ->
            requests.children(folder.id, trashed = false).filter { LibraryFiles.isSameLibraryName(it.name, nameOf(shareId)) }
        }
    }

    /**
     * Whether [id] is a live shared folder this process has not found: another library folder's, which a search may miss
     * for a while, and whose list of shares the provider merges with this one's, so its copies are this list's too.
     */
    private suspend fun isSharedFolder(id: String) = requests.get(id)?.let { it.isFolder && !it.trashed && it.appProperties[DriveRequests.CAMPFIRE_MARK] == DriveFolders.SHARED_MARK } == true

    /** Checked before any request, by every call. */
    private fun nameOf(shareId: String): String {
        require(SHARE_ID.matches(shareId)) { "A share id is a plain name." }
        return "$shareId.zip"
    }

    private companion object {
        val SHARE_ID = Regex("[A-Za-z0-9_-]+")

        /** A Drive file id, as a link carries it: anything else in a hand-edited list is never put into a request. */
        val FILE_ID = Regex("[A-Za-z0-9_-]{1,128}")
    }
}
