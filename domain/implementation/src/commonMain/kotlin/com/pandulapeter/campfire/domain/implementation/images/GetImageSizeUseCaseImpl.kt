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
import com.pandulapeter.campfire.domain.api.images.GetImageSizeUseCase
import org.koin.core.annotation.Factory

@Factory
internal class GetImageSizeUseCaseImpl(
    private val imageRepository: ImageRepository,
    private val followedRepository: FollowedRepository,
) : GetImageSizeUseCase {

    override suspend operator fun invoke(name: String) =
        imageRepository.loadImageSize(name) ?: followedRepository.loadLibraryFile(name)?.let { imageRepository.readImageSize(it) }
}
