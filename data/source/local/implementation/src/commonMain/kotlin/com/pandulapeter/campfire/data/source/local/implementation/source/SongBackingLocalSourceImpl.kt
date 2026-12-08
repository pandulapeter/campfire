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
import com.pandulapeter.campfire.data.model.groove.StoredSongBacking
import com.pandulapeter.campfire.data.source.local.api.SongBackingLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.model.SongBackingDocument
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

/**
 * One document holding the song's name and the texts beside the working one, which no plain ChordPro file could say. It
 * stays out of the device backup, as the editor's draft does (`isInDeviceBackup`): it is one device's work in progress.
 */
@Single
internal class SongBackingLocalSourceImpl(
    private val fileStorage: FileStorage,
    private val logger: Logger,
) : SongBackingLocalSource {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun loadSongBacking() = try {
        fileStorage.readText(StorageDirectory.PREFERENCES, FILE_NAME)?.let { text ->
            json.decodeFromString<SongBackingDocument>(text).let { StoredSongBacking(it.fileName, it.fileText, it.openedText, it.text) }
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        // Only the kind of failure goes into the log: a message is free to quote what it failed on.
        logger.log("Could not read Edit backing's working text: ${exception::class.simpleName}")
        null
    }

    override suspend fun saveSongBacking(songBacking: StoredSongBacking?) {
        if (songBacking == null) {
            fileStorage.delete(StorageDirectory.PREFERENCES, FILE_NAME)
        } else {
            val document = SongBackingDocument(songBacking.fileName, songBacking.fileText, songBacking.openedText, songBacking.text)
            fileStorage.writeText(StorageDirectory.PREFERENCES, FILE_NAME, json.encodeToString(document))
        }
    }

    private companion object {
        const val FILE_NAME = "song-backing.json"
    }
}
