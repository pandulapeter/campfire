/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import org.koin.core.annotation.Factory

@Factory
internal class GetSongContentUseCaseImpl(
    private val songContentRepository: SongContentRepository,
    private val followedRepository: FollowedRepository,
) : GetSongContentUseCase {

    override suspend operator fun invoke(fileName: String): SongContent? {
        val followed = FollowedName.parse(fileName) ?: return songContentRepository.loadSongContent(fileName)
        return followedRepository.loadSongText(followed)?.let { SongContent(fileName = fileName, text = it) }
    }
}
