/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.setlists

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class RestoreSetlistUseCaseImpl(
    private val setlistRepository: SetlistRepository,
) : RestoreSetlistUseCase {

    /** Not cancellable, so that a written file is never left out of the list. */
    override suspend operator fun invoke(setlist: Setlist) = withContext(NonCancellable) {
        setlistRepository.adoptImported(listOf(setlistRepository.importSetlist(setlist, shouldReplace = false)))
    }
}
