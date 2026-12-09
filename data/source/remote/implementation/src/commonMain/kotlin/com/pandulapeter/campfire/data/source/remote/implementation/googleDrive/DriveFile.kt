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

import com.pandulapeter.campfire.data.model.library.SyncCollection

/**
 * One file as Drive lists it, with only the fields the provider decides by.
 *
 * @param replaces The id of the version this file was written to replace (`appProperties.replaces`): an edit is a new
 *   file, and the one it replaces is trashed after it is made.
 * @param supersededBy The id of the file that replaced this one (`appProperties.supersededBy`), set in the call that
 *   trashes it. A live file carrying it was taken back out of the trash: by the user, or with its folder.
 * @param keptBeside The id of the file an edit made to replace this one, set where a writer outside Campfire changed
 *   this one in between, so that it was taken back out of the trash to stand beside it (`appProperties.keptBeside`).
 *   While it names the file [supersededBy] does, this version is live on purpose ([isKeptBeside]).
 * @param createdTime Drive's RFC 3339 time, always in UTC with milliseconds, so that its text sorts as the time does.
 * @param merged The other versions of a folder document this one was written to hold all of (`appProperties.merged`),
 *   which [DriveListing] orders after it.
 * @param isDeleted Whether a deletion trashed it (`appProperties.deleted`): live, it came back out of the trash with its
 *   folder, or by hand.
 */
internal data class DriveFile(
    val id: String,
    val name: String,
    val headRevisionId: String,
    val sha256Checksum: String?,
    val size: Long,
    val createdTime: String,
    val replaces: String? = null,
    val supersededBy: String? = null,
    val keptBeside: String? = null,
    val merged: List<String> = emptyList(),
    val isDeleted: Boolean = false,
) {

    /** What the engine stores for this version: opaque to it, and naming the file itself, see [DriveRevision]. */
    val revision get() = DriveRevision.of(id = id, headRevisionId = headRevisionId)

    /** Live beside the edit that replaced it, since a writer outside Campfire changed it in between; not since replaced again. */
    val isKeptBeside get() = keptBeside != null && keptBeside == supersededBy
}

/**
 * The revision the engine stores, `<fileId>:<headRevisionId>`. It carries the id, so that an upload, a deletion, and
 * [com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder.stillHolds] address exactly the version the device
 * knew, whatever file the name leads to now; and the head, since a writer outside Campfire may still change a file in
 * place. Drive's ids hold no colon.
 */
internal object DriveRevision {

    fun of(id: String, headRevisionId: String) = "$id:$headRevisionId"

    fun idOf(revision: String) = revision.substringBefore(':')

    fun headOf(revision: String) = revision.substringAfter(':', missingDelimiterValue = "")
}

/** What a folder of the library is for, by its `appProperties.campfire` mark. */
internal sealed interface DriveRole {

    /** A [SyncCollection]'s folder, named and marked by its id. */
    data class Collection(val collection: SyncCollection) : DriveRole

    /** The library folder itself, whose files are the folder documents. */
    data object Documents : DriveRole

    /** The shared copies' folder. */
    data object Shared : DriveRole
}
