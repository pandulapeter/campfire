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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.local.api.BackingDraftLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.CancellationException
import org.koin.core.annotation.Single

/**
 * The draft as the plain ChordPro text it is, so that the file reads as a song does. It stays out of the device backup,
 * as the editor's draft does (`isInDeviceBackup`): it is one device's work in progress, not the library.
 */
@Single
internal class BackingDraftLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : BackingDraftLocalSource {

    override suspend fun loadBackingDraft() = try {
        fileStorage.readText(StorageDirectory.PREFERENCES, FILE_NAME)?.takeIf { it.isNotBlank() }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        // Only the kind of failure goes into the log: a message is free to quote what it failed on.
        logger.log("Could not read the backing draft: ${exception::class.simpleName}")
        null
    }

    override suspend fun saveBackingDraft(text: String?) {
        if (text == null) {
            fileStorage.delete(StorageDirectory.PREFERENCES, FILE_NAME)
        } else {
            fileStorage.writeText(StorageDirectory.PREFERENCES, FILE_NAME, text)
        }
    }

    private companion object {
        const val FILE_NAME = "backing-draft.cho"
    }
}
