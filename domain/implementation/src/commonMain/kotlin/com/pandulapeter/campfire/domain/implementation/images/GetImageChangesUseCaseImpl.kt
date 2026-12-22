/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.images

import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.domain.api.images.GetImageChangesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import org.koin.core.annotation.Factory

@Factory
internal class GetImageChangesUseCaseImpl(
    private val imageRepository: ImageRepository,
    private val followedRepository: FollowedRepository,
) : GetImageChangesUseCase {

    override operator fun invoke(): Flow<Unit> = merge(
        imageRepository.changes.drop(1),
        followedRepository.followed.map { state -> state.data.orEmpty().map { it.bundle } }.distinctUntilChanged().drop(1),
    ).map { }.conflate()
}
