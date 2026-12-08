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

import com.pandulapeter.campfire.data.model.groove.StoredSongBacking
import com.pandulapeter.campfire.data.repository.api.SongBackingRepository
import com.pandulapeter.campfire.data.source.local.api.SongBackingLocalSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.annotation.Single

/**
 * Holds no cache: the working text is read once per start, and Edit backing holds it from then on. The lock keeps a
 * debounced write, the one the way out makes, and the deletion a save or a discard makes in the order they were asked for.
 */
@Single
internal class SongBackingRepositoryImpl(
    private val songBackingLocalSource: SongBackingLocalSource,
) : SongBackingRepository {

    private val mutex = Mutex()

    override suspend fun loadSongBacking() = mutex.withLock { songBackingLocalSource.loadSongBacking() }

    override suspend fun saveSongBacking(songBacking: StoredSongBacking?) = mutex.withLock { songBackingLocalSource.saveSongBacking(songBacking) }
}
