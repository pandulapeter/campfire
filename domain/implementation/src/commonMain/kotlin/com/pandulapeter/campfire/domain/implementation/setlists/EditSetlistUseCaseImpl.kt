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
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.Factory

@Factory
internal class EditSetlistUseCaseImpl(
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val setlistRepository: SetlistRepository,
    private val sharedLinksRepository: SharedLinksRepository,
) : EditSetlistUseCase {

    /**
     * A new title renames the file, and a link to the setlist follows it, which only this device can tell from a deletion,
     * as do the places deleted songs had in it. Both while the file is there under both names, so that a process killed at
     * any moment, or an old file that cannot be deleted, leaves neither on a name that is gone.
     */
    override suspend operator fun invoke(fileName: String, title: String, description: String, date: LocalDate, isCountdownShown: Boolean): Setlist? =
        setlistRepository.renameSetlist(
            fileName = fileName,
            title = title.trim(),
            description = description.trim(),
            date = date,
            isCountdownShown = isCountdownShown,
            onBeforeDeletion = { newFileName ->
                sharedLinksRepository.followRename(SharedLinkKind.SETLIST, fileName, newFileName)
                recentlyDeletedRepository.followSetlist(fileName, newFileName)
            },
        )
}
