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

import com.pandulapeter.campfire.data.model.song.SongOnScreen
import com.pandulapeter.campfire.data.source.local.api.SongOnScreenLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import org.koin.core.annotation.Single

/**
 * A line of text, the time and the address, which holds no space: nothing else is ever kept of a song that is opened again
 * within hours or not at all. Out of the device backup, as the editor's draft is (`isInDeviceBackup`).
 */
@Single
internal class SongOnScreenLocalSourceImpl(
    private val fileStorage: FileStorage,
) : SongOnScreenLocalSource {

    override suspend fun loadSongOnScreen(): SongOnScreen? {
        val text = fileStorage.readText(StorageDirectory.PREFERENCES, FILE_NAME) ?: return null
        val atEpochMillis = text.substringBefore(' ').toLongOrNull() ?: return null
        return SongOnScreen(path = text.substringAfter(' ', missingDelimiterValue = "").ifBlank { return null }, atEpochMillis = atEpochMillis)
    }

    override suspend fun saveSongOnScreen(song: SongOnScreen?) {
        if (song == null) {
            fileStorage.delete(StorageDirectory.PREFERENCES, FILE_NAME)
        } else {
            fileStorage.writeText(StorageDirectory.PREFERENCES, FILE_NAME, "${song.atEpochMillis} ${song.path}")
        }
    }

    private companion object {
        const val FILE_NAME = "song-on-screen.txt"
    }
}
