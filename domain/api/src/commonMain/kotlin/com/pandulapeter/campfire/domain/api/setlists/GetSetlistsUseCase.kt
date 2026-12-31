/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.setlists

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlinx.coroutines.flow.Flow

interface GetSetlistsUseCase {

    /**
     * The library's setlists as [UpdateSetlistUseCase] last left them, each entry naming its song as its file does, for
     * whoever needs a change that was just made: what the screens list is worked out with the whole library, and later.
     */
    operator fun invoke(): Flow<DataState<List<Setlist>>>
}
