/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.source.local.api.SyncIndexLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import org.koin.core.annotation.Single

/** The index, there for as long as a cloud is connected. */
internal const val SYNC_INDEX_FILE_NAME = "sync-index.json"

@Single
internal class SyncIndexLocalSourceImpl(
    private val fileStorage: FileStorage,
) : SyncIndexLocalSource {

    override suspend fun loadSyncIndex() = fileStorage.readText(StorageDirectory.PREFERENCES, SYNC_INDEX_FILE_NAME)

    /**
     * The index records what the last run saw from this device. Restored onto another one, where no account is
     * connected yet, it would be a statement about a folder nobody can check, so it stays out of the device backup
     * the way the credentials do (`isInDeviceBackup`); without it the first run there compares the two sides by content.
     */
    override suspend fun saveSyncIndex(document: String?) = write(SYNC_INDEX_FILE_NAME, document)

    override suspend fun isForgettingCredentialsOwed() = fileStorage.exists(StorageDirectory.PREFERENCES, FORGETTING_OWED_FILE_NAME)

    override suspend fun setForgettingCredentialsOwed(isOwed: Boolean) = write(FORGETTING_OWED_FILE_NAME, if (isOwed) "" else null)

    override suspend fun isArrivingFromMove() = fileStorage.exists(StorageDirectory.PREFERENCES, ARRIVING_FROM_MOVE_FILE_NAME)

    override suspend fun setArrivingFromMove(isArriving: Boolean) = write(ARRIVING_FROM_MOVE_FILE_NAME, if (isArriving) "" else null)

    override suspend fun leftMoveNotes() = fileStorage.readText(StorageDirectory.PREFERENCES, LEFT_MOVE_NOTES_FILE_NAME)
        ?.lines()
        ?.filter { it.isNotBlank() }
        .orEmpty()

    override suspend fun setLeftMoveNotes(ids: List<String>) =
        write(LEFT_MOVE_NOTES_FILE_NAME, ids.takeIf { it.isNotEmpty() }?.joinToString(separator = "\n"))

    private suspend fun write(name: String, document: String?) = if (document == null) {
        fileStorage.delete(StorageDirectory.PREFERENCES, name)
    } else {
        fileStorage.writeText(StorageDirectory.PREFERENCES, name, document)
    }

    private companion object {
        const val FORGETTING_OWED_FILE_NAME = "sync-credentials-forget-pending"
        const val ARRIVING_FROM_MOVE_FILE_NAME = "sync-arriving-from-move"
        const val LEFT_MOVE_NOTES_FILE_NAME = "sync-left-move-notes"
    }
}
