/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.grooves

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.groove.Groove
import kotlinx.coroutines.flow.Flow

interface GetGroovesUseCase {

    /**
     * The library's grooves, in no particular order, as they are read and changed; [LoadGroovesUseCase] starts the first
     * read. A groove's style is read from its text with `ChordProBacking.stylesIn`.
     */
    operator fun invoke(): Flow<DataState<List<Groove>>>
}
