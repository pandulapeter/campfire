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

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class RestoreSetlistUseCaseImpl(
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val setlistRepository: SetlistRepository,
) : RestoreSetlistUseCase {

    /** Not cancellable, so that a written file is never left out of the list. */
    override suspend operator fun invoke(deleted: RecentlyDeleted.Setlist) = withContext(NonCancellable) {
        recentlyDeletedRepository.restoring(deleted) { latest ->
            if (!isInLibrary(latest.setlist)) setlistRepository.adoptImported(listOf(setlistRepository.importSetlist(latest.setlist, shouldReplace = false)))
        } ?: Unit
    }

    /** Whether the very setlist is filed under its name, as where the deletion was cut off before its file went. */
    private suspend fun isInLibrary(setlist: Setlist): Boolean {
        val filed = setlistRepository.loadSetlistDocument(setlist.fileName)?.let { setlistRepository.parseSetlist(it) }?.setlist
        // Neither is of the document: a parsed one is named by its title and has no size.
        return filed?.copy(fileName = setlist.fileName, size = setlist.size) == setlist
    }
}
