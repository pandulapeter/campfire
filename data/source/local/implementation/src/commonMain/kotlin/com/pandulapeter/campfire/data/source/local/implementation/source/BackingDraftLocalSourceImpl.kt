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
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.data.source.local.api.BackingDraftLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toDocument
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.model.BackingDraftOriginDocument
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

/**
 * The draft as the plain ChordPro text it is, so that the file reads as a song does, and what the text cannot say (`BackingDraftOriginDocument`) as a small
 * document beside it. Both stay out of the device backup, as the editor's draft does (`isInDeviceBackup`): they are one device's
 * work in progress, not the library.
 */
@Single
internal class BackingDraftLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : BackingDraftLocalSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun loadBackingDraft(): StoredBackingDraft? {
        val text = try {
            fileStorage.readText(StorageDirectory.PREFERENCES, FILE_NAME)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            setAside(readFailure = exception)
            return null
        }
        if (text.isNullOrBlank()) return null
        val origins = loadOrigins()
        return StoredBackingDraft(
            text = text,
            origin = origins?.toModel(fileStorage::listedNameOf),
            styleOrigins = origins?.styles.orEmpty().mapNotNull { (name, origin) -> origin.toModel(fileStorage::listedNameOf)?.let { name to it } }.toMap(),
            trackVolumes = origins?.trackVolumes.orEmpty(),
            takenChart = origins?.takenChart,
        )
    }

    /**
     * Moves a draft that could not be read to a name of its own beside it, replacing one set aside before, so that the
     * screen starts afresh and saves as usual without writing over somebody's work. The name stays out of the device
     * backup, as the draft does (`isInDeviceBackup`). Where the move fails too, [readFailure] is thrown, and the caller
     * writes nothing over the draft.
     */
    private suspend fun setAside(readFailure: Exception) {
        try {
            fileStorage.moveInto(StorageDirectory.PREFERENCES, FILE_NAME, StorageDirectory.PREFERENCES, UNREADABLE_FILE_NAME)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not read the backing draft (${readFailure::class.simpleName}) nor set it aside (${exception::class.simpleName})")
            throw readFailure
        }
        // Only the kind of failure goes into the log: a message is free to quote what it failed on.
        logger.log("Set the backing draft aside, unreadable (${readFailure::class.simpleName}), and started afresh")
    }

    private suspend fun loadOrigins(): BackingDraftOriginDocument? = try {
        fileStorage.readText(StorageDirectory.PREFERENCES, ORIGIN_FILE_NAME)?.let { json.decodeFromString<BackingDraftOriginDocument>(it) }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        // The draft is worth more than knowing where its style came from: without it the style is named as an unsaved one.
        logger.log("Could not read the backing draft's origin: ${exception::class.simpleName}")
        null
    }

    override suspend fun saveBackingDraft(draft: StoredBackingDraft?) {
        if (draft == null) {
            fileStorage.delete(StorageDirectory.PREFERENCES, FILE_NAME)
        } else {
            fileStorage.writeText(StorageDirectory.PREFERENCES, FILE_NAME, draft.text)
        }
        val origin = draft?.origin
        val styleOrigins = draft?.styleOrigins.orEmpty()
        val trackVolumes = draft?.trackVolumes.orEmpty()
        if (origin == null && styleOrigins.isEmpty() && trackVolumes.isEmpty() && draft?.takenChart == null) {
            fileStorage.delete(StorageDirectory.PREFERENCES, ORIGIN_FILE_NAME)
        } else {
            val document = (origin?.toDocument() ?: BackingDraftOriginDocument()).copy(
                styles = styleOrigins.mapValues { it.value.toDocument() },
                trackVolumes = trackVolumes,
                takenChart = draft?.takenChart,
            )
            fileStorage.writeText(StorageDirectory.PREFERENCES, ORIGIN_FILE_NAME, json.encodeToString(document))
        }
    }

    private companion object {
        const val FILE_NAME = "backing-draft.cho"
        const val ORIGIN_FILE_NAME = "backing-draft-origin.json"
        const val UNREADABLE_FILE_NAME = "backing-draft.cho.bad"
    }
}
