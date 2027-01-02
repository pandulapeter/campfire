/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.setlists

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.Factory

@Factory
internal class CreateSetlistUseCaseImpl(
    private val setlistRepository: SetlistRepository,
) : CreateSetlistUseCase {

    override suspend operator fun invoke(
        title: String,
        description: String,
        date: LocalDate,
        isCountdownShown: Boolean,
        entries: List<Setlist.Entry>,
        closingBreaks: List<Setlist.Break>,
    ) = setlistRepository.createSetlist(
        title = title.trim(),
        description = description.trim(),
        date = date,
        isCountdownShown = isCountdownShown,
        entries = entries,
        closingBreaks = closingBreaks,
    )
}
