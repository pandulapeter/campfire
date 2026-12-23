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

import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.domain.api.deletion.ForgetDeletedUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class ForgetDeletedUseCaseImpl(
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val imageRepository: ImageRepository,
) : ForgetDeletedUseCase {

    override suspend operator fun invoke(id: String?) = withContext(NonCancellable) {
        try {
            if (id == null) recentlyDeletedRepository.deleteAll() else recentlyDeletedRepository.delete(id)
        } finally {
            imageRepository.releaseDeletedFiles()
        }
    }
}
