/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.domain.api.library.GetNewerVersionFilesUseCase
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import org.koin.core.annotation.Factory

@Factory
internal class GetNewerVersionFilesUseCaseImpl(
    private val songRepository: SongRepository,
    private val setlistRepository: SetlistRepository,
) : GetNewerVersionFilesUseCase {

    override operator fun invoke() = combine(songRepository.songs, setlistRepository.setlists, setlistRepository.newerFileNames) { songs, setlists, newerFileNames ->
        // Counted once for the whole library, rather than again for every batch of it that arrives.
        if (songs is DataState.Loading || setlists is DataState.Loading) {
            null
        } else {
            NewerVersionFiles(
                unreadableSetlists = newerFileNames,
                partlyRead = songs.data.orEmpty().filter { it.needsNewerVersion }.mapTo(mutableSetOf()) { it.fileName } +
                    setlists.data.orEmpty().filter { it.needsNewerVersion }.map { it.fileName },
            )
        }
    }.filterNotNull().distinctUntilChanged()
}
