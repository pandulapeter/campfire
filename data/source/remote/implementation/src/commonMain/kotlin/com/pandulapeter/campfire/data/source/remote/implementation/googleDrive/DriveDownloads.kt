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
 * fetched. A library file listed with its checksum skips the first request: its content alone is fetched and checked
 * against what the listing said, a first download of a whole library being one request a file rather than two.
 */
internal class DriveDownloads(
    private val requests: DriveRequests,
    private val view: DriveFolderView,
    private val merger: DriveDocumentMerger,
    private val maxDocumentSize: Long,
) {

    /** A file over [maxSize], or one that is not whole, fails as that one file. */
    suspend fun download(role: DriveRole, name: String, maxSize: Long): RemoteDocument {
        val listed = view.fileNamed(role, name) ?: throw DriveApiException(HttpStatusCode.NotFound.value, "notListed")
        listedDownload(listed, maxSize)?.let { return it }
        return downloadById(role, listed.id, maxSize) { throw DriveApiException(HttpStatusCode.OK.value, "the file is larger than $maxSize bytes") }
    }

    /**
     * The listed version's content, where it is still what the listing said it was (its size and checksum), answered
     * under the listed revision: a version replaced since is still the content of that revision, which the next listing
     * shows the device was behind. Null where that cannot be shown, for the request by id to decide: no checksum listed,
     * a size over [maxSize] listed or arriving, the content gone, or content changed in place by a writer outside
     * Campfire.
     */
    private suspend fun listedDownload(listed: DriveFile, maxSize: Long): RemoteDocument? {
        val checksum = listed.sha256Checksum ?: return null
        if (listed.size > maxSize) return null
        val bytes = when (val media = requests.media(listed.id, declaredSize = listed.size, maxSize = maxSize)) {
            DriveRequests.Media.Gone, DriveRequests.Media.TooLarge -> return null
            is DriveRequests.Media.Read -> media.bytes
        }
        val isListed = bytes.size.toLong() == listed.size && Sha256.hashToHexYielding(bytes) == checksum
        return if (isListed) RemoteDocument(bytes = bytes, revision = listed.revision) else null
    }

    /**
     * No document of the name, listed or found, is none; one over the limit is refused with its revision before its body.
     * The id comes from the last listing, which may be long past (the watcher reads documents between runs): a name it
     * lacks, or a chain of versions too long to follow, is looked for in a listing of the documents made now before the
     * answer is none.
     *
     * A document with a merge is read as the merge will hold it wherever this process cannot tell that one version
     * stands: where its last look kept versions apart, or where the version it knew was replaced since (another device
     * wrote after that look, and may have written beside a merge this process never saw). Read alone, a version of one
     * lineage lacks what the other added or stopped, and an edit answered from it without a write would bring back what
     * the other took out. The documents are looked at again, and the kept version is answered with what the others hold
     * that it lacks, under its own revision, so that a write is checked against the kept version's lineage.
     */
    suspend fun downloadDocument(name: String): RemoteDocument? {
        val isMerged = merger.hasMerge(name)
        val known = view.fileNamed(DriveRole.Documents, name)?.id
        var followed: RemoteDocument? = null
        if (known != null && !(isMerged && view.versionsApart(name).isNotEmpty())) {
            documentById(known)?.let { document ->
                if (!isMerged || DriveRevision.idOf(document.revision) == known) return document
                followed = document
            }
        }
        val key = LibraryFiles.identityKey(name)
        val look = view.lookAtDocuments()
        val listed = look.files[key]?.id ?: return null
        if (!isMerged) return if (listed == known) null else documentById(listed)
        // The kept id and the versions apart from it come from this one look: the view's own may since be a listing's
        // that began before it and saw fewer versions.
        val apart = look.apart[key].orEmpty()
        // Another device's edit since the last look is routine: the version it led to, already read, is the answer
        // wherever the look keeps it alone.
        followed?.let { document -> if (DriveRevision.idOf(document.revision) == listed && apart.isEmpty()) return document }
        return mergedDocument(name, listed, apart)
    }

    /**
     * The version [keptId] the look at the documents listed, with what [apart], the versions it kept apart, hold that it
     * lacks. One of those too large to read is left out, as the listing's merge leaves it.
     */
    private suspend fun mergedDocument(name: String, keptId: String, apart: List<String>): RemoteDocument? {
        val kept = documentById(keptId) ?: return null
        val others = apart.mapNotNull { id ->
            try {
                documentById(id)?.bytes
            } catch (_: SyncDocumentTooLargeException) {
                null
            }
        }
        return if (others.isEmpty()) kept else RemoteDocument(bytes = merger.merged(name, kept.bytes, others), revision = kept.revision)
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
