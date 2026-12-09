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

import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteChanges
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteFile
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Drive's change feed. Drive holds no request open without a server of the app's own (its push needs a webhook), so
 * [awaitChanges] polls: every half a minute while in front, two listing calls a minute, a sliver of the quota.
 *
 * Mapped by the folder a file is in: a live file is a file, with its `<id>:<head>` revision (without the head, every
 * write of this device's own would look like another device's and cost a run), a trashed one a deletion, a library
 * document by its name, and nothing under the shared copies' folder, ever. A version trashed as superseded is no
 * deletion: an edit is a new file and a trash of the old one under the same name, and the new file is reported for
 * itself, so this device's own edits wake no other device.
 */
internal class DriveChangeFeed(
    private val requests: DriveRequests,
    private val view: DriveFolderView,
    private val pollInterval: Duration = POLL_INTERVAL,
    private val pollTime: Duration = POLL_TIME,
) {

    /** True at the first change that is not a shared copy's, false after [pollTime] without one: a poll at either end. */
    suspend fun awaitChanges(cursor: String): Boolean {
        var token = cursor
        val polls = (pollTime / pollInterval).toInt() + 1
        repeat(polls) { poll ->
            if (poll > 0) delay(pollInterval)
            val page = try {
                readAll(token)
            } catch (exception: DriveApiException) {
                // A token Drive no longer takes: what changed since is unknown, which changesSince says by throwing.
                if (exception.statusCode == HttpStatusCode.BadRequest.value || exception.isNotFound) return true
                throw exception
            }
            if (mapped(page.changes).isNotEmpty) return true
            token = page.cursor
        }
        return false
    }

    suspend fun changesSince(cursor: String): RemoteChanges {
        val page = readAll(cursor)
        val mapped = mapped(page.changes)
        return RemoteChanges(files = mapped.files, deletedFiles = mapped.deletedFiles, documents = mapped.documents, cursor = page.cursor)
    }

    private suspend fun readAll(cursor: String): Page {
        val changes = mutableListOf<DriveChange>()
        var token = cursor
        while (true) {
            val page = requests.changes(token)
            changes += page.changes
            token = page.nextPageToken ?: return Page(changes, page.newStartPageToken ?: throw DriveApiException(HttpStatusCode.OK.value, "the feed named no next token"))
        }
    }

    /**
     * A change Drive answers without a file is one deleted for good, or no longer the app's to see. Campfire itself never
     * deletes a library file for good, only trashes it, and a trash comes as a change of its own first; what Drive
     * purges routinely is the trash (after 30 days, and every edit leaves a replaced version there), and another
     * device's stopped shared copies. So such a change is a deletion only while the name this process last listed the
     * file under still leads to it (a file the user deleted for good in Drive), and is ignored otherwise.
     */
    private suspend fun mapped(changes: List<DriveChange>): Mapped {
        val library = view.library()
        val files = mutableListOf<RemoteFile>()
        val deleted = mutableListOf<RemoteChanges.DeletedFile>()
        val documents = mutableSetOf<String>()
        changes.forEach { change ->
            val file = change.file
            if (change.removed || file == null) {
                val known = view.knownFile(change.fileId)?.takeIf { (role, name) -> view.namedId(role, name) == change.fileId }
                when (val role = known?.first) {
                    is DriveRole.Collection -> deleted += RemoteChanges.DeletedFile(kind = role.collection, name = known.second)
                    DriveRole.Documents -> documents += known.second
                    DriveRole.Shared, null -> Unit
                }
                return@forEach
            }
            if (file.isFolder) {
                // A folder of the library trashed whole (by the user, in Drive) may come as that one change, and one of
                // Campfire's taken back out of the trash after a listing made another in its place as that change and a
                // few of its files' (measured: 13 of about 50), files of a folder no listing has found. A live folder
                // this process listed is not reported: it made it itself, or moved it, in a listing just past.
                val isListed = library.folders.values.flatten().any { it.id == file.id }
                val isUnlisted = !isListed && !file.trashed && file.appProperties[DriveRequests.CAMPFIRE_MARK] != null
                if ((file.trashed && isListed) || isUnlisted) documents += file.name
                return@forEach
            }
            val role = library.roleOf(file) ?: return@forEach
            val isSuperseded = file.trashed && file.appProperties[DriveRequests.SUPERSEDED_BY] != null
            when {
                role == DriveRole.Shared || isSuperseded -> Unit
                role == DriveRole.Documents -> documents += file.name
                role is DriveRole.Collection && file.trashed -> deleted += RemoteChanges.DeletedFile(kind = role.collection, name = file.name)
                role is DriveRole.Collection -> file.toDriveFile()?.let { driveFile ->
                    files += RemoteFile(kind = role.collection, name = driveFile.name, revision = driveFile.revision, contentHash = driveFile.sha256Checksum, size = driveFile.size)
                }
            }
        }
        return Mapped(files, deleted, documents)
    }

    private class Page(val changes: List<DriveChange>, val cursor: String)

    private class Mapped(val files: List<RemoteFile>, val deletedFiles: List<RemoteChanges.DeletedFile>, val documents: Set<String>) {
        val isNotEmpty get() = files.isNotEmpty() || deletedFiles.isNotEmpty() || documents.isNotEmpty()
    }

    companion object {
        val POLL_INTERVAL = 30.seconds
        val POLL_TIME = 4.minutes
    }
}
