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

import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncDocumentTooLargeException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDocument
import io.ktor.http.HttpStatusCode

/**
 * Downloads by id: the file's size, head, and checksum first, then its content, read no further than the size it
 * declared and checked against the checksum. A version found trashed and superseded is followed to the version that
 * replaced it, since another device's edit makes a new file under the same name; the revision answered is the one
 * fetched.
 */
internal class DriveDownloads(
    private val requests: DriveRequests,
    private val view: DriveFolderView,
    private val maxDocumentSize: Long,
) {

    /** A file over [maxSize], or one that is not whole, fails as that one file. */
    suspend fun download(role: DriveRole, name: String, maxSize: Long): RemoteDocument {
        val listed = view.fileNamed(role, name) ?: throw DriveApiException(HttpStatusCode.NotFound.value, "notListed")
        return downloadById(role, listed.id, maxSize) { throw DriveApiException(HttpStatusCode.OK.value, "the file is larger than $maxSize bytes") }
    }

    /**
     * No document of the name, listed or found, is none; one over the limit is refused with its revision before its body.
     * The id comes from the last listing, which may be long past (the watcher reads documents between runs): a name it
     * lacks, or a chain of versions too long to follow, is looked for in a listing of the documents made now before the
     * answer is none.
     */
    suspend fun downloadDocument(name: String): RemoteDocument? {
        val known = view.fileNamed(DriveRole.Documents, name)?.id
        known?.let { id -> documentById(id)?.let { return it } }
        val listed = view.listRole(DriveRole.Documents)[LibraryFiles.identityKey(name)]?.id ?: return null
        return if (listed == known) null else documentById(listed)
    }

    private suspend fun documentById(id: String) = try {
        downloadById(DriveRole.Documents, id, maxDocumentSize) { revision -> throw SyncDocumentTooLargeException(revision = revision) }
    } catch (exception: DriveApiException) {
        if (exception.isNotFound) null else throw exception
    }

    /**
     * A body that does not match the declared size or checksum (the file changed between the two requests, or the
     * transfer was cut) is read once more, and then fails this file: nothing is written, and the next run tries again.
     */
    private suspend fun downloadById(role: DriveRole, id: String, maxSize: Long, tooLarge: (revision: String) -> Nothing): RemoteDocument {
        var currentId = id
        val followed = mutableSetOf(id)
        var mismatches = 0
        while (true) {
            val metadata = requests.get(currentId) ?: throw DriveApiException(HttpStatusCode.NotFound.value, "notFound")
            if (metadata.trashed) {
                // A chain that comes back to a version already read has no live end: none of it stands.
                val replacement = metadata.appProperties[DriveRequests.SUPERSEDED_BY]
                if (replacement == null || followed.size > MAXIMUM_REPLACEMENTS_FOLLOWED || !followed.add(replacement)) {
                    throw DriveApiException(HttpStatusCode.NotFound.value, "trashed")
                }
                currentId = replacement
                continue
            }
            val file = metadata.toDriveFile() ?: throw DriveApiException(HttpStatusCode.OK.value, "not a file")
            if (currentId != id) view.followed(role, from = id, to = file)
            if (file.size > maxSize) tooLarge(file.revision)
            val bytes = when (val media = requests.media(currentId, declaredSize = file.size, maxSize = maxSize)) {
                DriveRequests.Media.Gone -> throw DriveApiException(HttpStatusCode.NotFound.value, "notFound")
                DriveRequests.Media.TooLarge -> tooLarge(file.revision)
                is DriveRequests.Media.Read -> media.bytes
            }
            val isWhole = bytes.size.toLong() == file.size && (file.sha256Checksum == null || Sha256.hashToHexYielding(bytes) == file.sha256Checksum)
            if (isWhole) return RemoteDocument(bytes = bytes, revision = file.revision)
            if (mismatches++ >= 1) throw DriveApiException(HttpStatusCode.OK.value, "the download did not match its size or checksum")
        }
    }

    private companion object {
        /** A chain longer than this is edits racing the download; the next run reads the file again. */
        const val MAXIMUM_REPLACEMENTS_FOLLOWED = 5
    }
}
