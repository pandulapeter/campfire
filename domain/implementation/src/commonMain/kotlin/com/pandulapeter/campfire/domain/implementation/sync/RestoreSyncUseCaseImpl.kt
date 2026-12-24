/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.sync

import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.domain.api.sync.RestoreSyncUseCase
import com.pandulapeter.campfire.domain.api.sync.SynchronizeLibraryUseCase
import org.koin.core.annotation.Factory

@Factory
internal class RestoreSyncUseCaseImpl(
    private val syncRepository: SyncRepository,
    private val synchronizeLibrary: SynchronizeLibraryUseCase,
) : RestoreSyncUseCase {

    override suspend operator fun invoke(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit): Boolean {
        val result = syncRepository.restore(onReturnedFromAuthorization = onReturnedFromAuthorization)
        // A run the user stopped stays stopped, which only a start up later in the same process can find. One the
        // process never came back from is taken up again by this run, which asks before deleting most of the library.
        if (result.isConnected && !result.wasInterrupted) {
            synchronizeLibrary()
        }
        return result.isConnected
    }
}
