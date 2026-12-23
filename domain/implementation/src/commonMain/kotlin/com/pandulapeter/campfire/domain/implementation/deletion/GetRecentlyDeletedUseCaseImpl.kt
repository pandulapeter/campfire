/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.deletion

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.domain.api.deletion.GetRecentlyDeletedUseCase
import com.pandulapeter.campfire.domain.api.deletion.RecentlyDeletedItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.koin.core.annotation.Factory

@Factory
internal class GetRecentlyDeletedUseCaseImpl(
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val songRepository: SongRepository,
    private val imageRepository: ImageRepository,
) : GetRecentlyDeletedUseCase {

    override operator fun invoke() = combine(
        recentlyDeletedRepository.entries.onStart { recentlyDeletedRepository.loadIfNeeded() }.map { entries ->
            entries.orEmpty() to entries.orEmpty().filterIsInstance<RecentlyDeleted.Song>().flatMapTo(mutableSetOf()) { it.libraryFileNames }
        },
        songRepository.songs.map { songs -> songs.data.orEmpty().flatMapTo(mutableSetOf()) { it.libraryFileNames } }.distinctUntilChanged(),
        imageRepository.librarySizes,
    ) { (entries, heldFiles), libraryFiles, sizes ->
        RecentlyDeletedItems(
            entries = entries,
            size = entries.sumOf { it.size } + heldFiles.sumOf { name -> if (name in libraryFiles) 0 else sizes?.fileSizes?.get(name) ?: 0 },
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)
}
