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

import kotlinx.serialization.Serializable

/**
 * The parts of Drive's answers the provider reads. Unknown keys are ignored and optional fields defaulted; what an answer
 * exists to carry is required, so that an answer that is not Drive's (an empty object from something in between) is a
 * failure rather than an empty folder.
 *
 * @param size Drive writes it as a string; absent for folders.
 */
@Serializable
internal data class DriveFileResource(
    val id: String,
    val name: String = "",
    val mimeType: String = "",
    val parents: List<String> = emptyList(),
    val trashed: Boolean = false,
    val headRevisionId: String? = null,
    val sha256Checksum: String? = null,
    val size: String? = null,
    val createdTime: String = "",
    val appProperties: Map<String, String> = emptyMap(),
) {
    val isFolder get() = mimeType == DriveRequests.FOLDER_MIME_TYPE

    /** Null for what Campfire never writes: a folder, or a Google Workspace file, which has no head revision. */
    fun toDriveFile() = headRevisionId?.takeUnless { isFolder }?.let { head ->
        DriveFile(
            id = id,
            name = name,
            headRevisionId = head,
            sha256Checksum = sha256Checksum,
            size = size?.toLongOrNull() ?: 0,
            createdTime = createdTime,
            replaces = appProperties[DriveRequests.REPLACES],
            supersededBy = appProperties[DriveRequests.SUPERSEDED_BY],
            keptBeside = appProperties[DriveRequests.KEPT_BESIDE],
            merged = appProperties[DriveRequests.MERGED]?.split(',')?.filter { it.isNotEmpty() }.orEmpty(),
            isDeleted = appProperties[DriveRequests.DELETED] != null,
        )
    }
}

@Serializable
internal data class DriveFileList(
    val files: List<DriveFileResource>,
    val nextPageToken: String? = null,
    val incompleteSearch: Boolean = false,
)

@Serializable
internal data class DriveChangeList(
    val changes: List<DriveChange>,
    val nextPageToken: String? = null,
    val newStartPageToken: String? = null,
)

/** One entry of the change feed: [file] is absent where [removed] (deleted for good, or no longer visible to the app). */
@Serializable
internal data class DriveChange(
    val fileId: String = "",
    val removed: Boolean = false,
    val file: DriveFileResource? = null,
)

@Serializable
internal data class DriveStartPageToken(val startPageToken: String)

@Serializable
internal data class DriveGeneratedIds(val ids: List<String>)

@Serializable
internal data class DriveAbout(val user: DriveUser)

/** [permissionId] is the account's stable id under every scope, `drive.file` included (S1). */
@Serializable
internal data class DriveUser(
    val permissionId: String,
    val displayName: String = "",
    val emailAddress: String = "",
)

@Serializable
internal data class DrivePermission(val id: String = "")

@Serializable
internal data class DriveErrorResponse(val error: DriveErrorBody = DriveErrorBody())

@Serializable
internal data class DriveErrorBody(
    val code: Int = 0,
    val message: String = "",
    val errors: List<DriveErrorItem> = emptyList(),
)

@Serializable
internal data class DriveErrorItem(
    val reason: String = "",
    val domain: String = "",
)
