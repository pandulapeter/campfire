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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import kotlinx.coroutines.CancellationException

/**
 * Writes of library files and folder documents. **Versions are files**: Drive has no precondition on an update, so a
 * file once made is never written again. An edit makes a new file under the same name, marked as replacing the old one,
 * then trashes the old one in one call that also marks it as superseded by the new one. At every moment each version is
 * a live file or a trashed one that a newer live file replaced; a writer stopped between the two leaves both live, and
 * the next listing finishes the trash ([DriveListing]).
 */
internal class DriveUploads(
    private val requests: DriveRequests,
    private val ids: DriveIds,
    private val view: DriveFolderView,
    private val logger: Logger,
) {

    /**
     * Expecting no file: a live one under the name is a conflict, else a new file (two devices making one at once make
     * a duplicate, which the listing numbers). Expecting `<id>:<head>`: a version deleted by a device since (gone, or
     * trashed with no replacement) is written again as a new file, as Dropbox writes an update over a deleted file;
     * one replaced, changed, or renamed since is a conflict.
     */
    suspend fun upload(role: DriveRole, name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        val library = view.library()
        val replaced = if (expectedRevision == null) {
            null
        } else {
            val old = requests.get(DriveRevision.idOf(expectedRevision))
            when {
                old == null || old.trashed && old.appProperties[DriveRequests.SUPERSEDED_BY] == null -> null
                old.trashed || old.headRevisionId != DriveRevision.headOf(expectedRevision) || !LibraryFiles.isSameLibraryName(old.name, name) ->
                    return RemoteWriteResult.Conflict
                else -> old
            }
        }
        if (replaced == null && holdsLive(role, name, library)) return RemoteWriteResult.Conflict
        // The version replaced keeps its spelling, as SyncFolder asks: the engine may address it by a local name
        // differing only by case or Unicode form.
        val created = requests.createFile(
            id = ids.next(),
            name = replaced?.name ?: name,
            parentId = library.target(role).id,
            bytes = bytes,
            appProperties = replaced?.let { mapOf(DriveRequests.REPLACES to it.id) }.orEmpty(),
        ).toDriveFile() ?: throw SyncNetworkException("Google Drive's answer to an upload named no revision.")
        view.written(role, created)
        if (replaced != null) supersede(role, replaced, created)
        return RemoteWriteResult.Written(created.revision)
    }

    /**
     * Writes a folder document as a library file, then **looks again**: a document cannot be numbered, so of two written
     * at once the older stands, and the newer one's writer trashes its own and answers a conflict, which the registry's
     * and the preferences' retries are written for. Where the listing lags and both stand, the next read keeps the older.
     * The write has landed by the look: a look that fails leaves its outcome unknown, which only [SyncNetworkException]
     * says.
     */
    suspend fun uploadDocument(name: String, bytes: ByteArray, expectedRevision: String?): RemoteWriteResult {
        val written = upload(DriveRole.Documents, name, bytes, expectedRevision)
        if (written !is RemoteWriteResult.Written) return written
        val standing = try {
            view.listRole(DriveRole.Documents)[LibraryFiles.identityKey(name)]
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: SyncNetworkException) {
            throw exception
        } catch (exception: Exception) {
            throw SyncNetworkException("Google Drive could not be asked whether a written document stands: ${exception.message}", exception)
        }
        return if (standing == null || standing.id == DriveRevision.idOf(written.revision)) written else RemoteWriteResult.Conflict
    }

    /**
     * Whether a live file holds the name now. The name is looked up in the last listing (with this process's writes) and
     * confirmed by id; a file another device made since that listing is not seen, and makes a duplicate.
     */
    private suspend fun holdsLive(role: DriveRole, name: String, library: DriveLibrary): Boolean {
        val listed = view.fileNamed(role, name) ?: return false
        val current = requests.get(listed.id) ?: return false
        return !current.trashed && current.parents.any { it in library.folderIds(role) }
    }

    /**
     * Trashes the version [created] replaces, marked as superseded by it, asking for its head in the same call. A head
     * that moved means a writer outside Campfire changed it in between: it is taken out of the trash at once (keeping the
     * mark, so the listing reads it as a duplicate and keeps both). Whatever happens here, the new file exists and the
     * upload was written: a failure is the next listing's to finish.
     */
    private suspend fun supersede(role: DriveRole, replaced: DriveFileResource, created: DriveFile) {
        try {
            val trashed = requests.update(id = replaced.id, trashed = true, appProperties = mapOf(DriveRequests.SUPERSEDED_BY to created.id))
            if (trashed != null && trashed.headRevisionId != replaced.headRevisionId) {
                requests.update(id = replaced.id, trashed = false)
            } else {
                view.trashed(role, replaced.id)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not trash a replaced Google Drive version: ${exception.message}")
        }
    }
}
