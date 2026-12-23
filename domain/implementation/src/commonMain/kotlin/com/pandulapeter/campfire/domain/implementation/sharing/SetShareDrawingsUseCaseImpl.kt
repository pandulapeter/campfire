/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.sharing

import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.domain.api.sharing.SetShareDrawingsUseCase
import org.koin.core.annotation.Factory

@Factory
internal class SetShareDrawingsUseCaseImpl(
    private val sharedLinksRepository: SharedLinksRepository,
    private val syncRepository: SyncRepository,
) : SetShareDrawingsUseCase {

    override suspend operator fun invoke(shareId: String, isIncluded: Boolean) =
        sharedLinksRepository.setDrawingsIncluded(shareId = shareId, isIncluded = isIncluded).also { failure ->
            if (failure == null) syncRepository.scheduleSynchronization()
        }
}
