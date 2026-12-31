/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.song.SongOnScreen
import com.pandulapeter.campfire.data.repository.api.SongOnScreenRepository
import com.pandulapeter.campfire.data.source.local.api.SongOnScreenLocalSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.annotation.Single

/** Holds no cache, as the note is read once per start. The lock keeps a song turned to and its leaving in the order they came. */
@Single
internal class SongOnScreenRepositoryImpl(
    private val songOnScreenLocalSource: SongOnScreenLocalSource,
) : SongOnScreenRepository {

    private val mutex = Mutex()

    override suspend fun takeSongOnScreen() = mutex.withLock {
        songOnScreenLocalSource.loadSongOnScreen()?.also { songOnScreenLocalSource.saveSongOnScreen(null) }
    }

    override suspend fun noteSongOnScreen(song: SongOnScreen?) = mutex.withLock { songOnScreenLocalSource.saveSongOnScreen(song) }
}
