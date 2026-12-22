/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.koin.core.annotation.Factory

@Factory
internal class LoadScreenDataUseCaseImpl(
    private val setlistRepository: SetlistRepository,
    private val songRepository: SongRepository,
    private val styleRepository: StyleRepository,
    private val imageRepository: ImageRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val followedRepository: FollowedRepository,
) : LoadScreenDataUseCase {

    /**
     * Every source is loaded even if another one has already failed, so that one broken part of the screen does not
     * keep the rest of it empty: the repositories never throw for a failed read, each reports its own failure through
     * its `DataState`. They run side by side in the caller's own scope, so a caller that goes away takes the reads with
     * it rather than leaving them running in a scope nothing ever cancels. The styles are read with the songs, though
     * no list screen shows them, since they are library files counted in the library's size, and a rescan that
     * missed them would leave a style added by hand uncounted until the next launch. A rescan has the pictures and the
     * attachments looked at again too, in one listing of their folder, for one put back by hand.
     */
    override suspend operator fun invoke(isRescan: Boolean) {
        coroutineScope {
            listOf(
                async { if (isRescan) songRepository.rescan() else songRepository.loadSongsIfNeeded() },
                async { if (isRescan) setlistRepository.rescan() else setlistRepository.loadSetlistsIfNeeded() },
                async { if (isRescan) styleRepository.rescan() else styleRepository.loadStylesIfNeeded() },
                async { userPreferencesRepository.loadUserPreferencesIfNeeded() },
                async { followedRepository.loadIfNeeded() },
            ).awaitAll()
        }
        if (isRescan) imageRepository.onLibraryImagesChanged()
    }
}
