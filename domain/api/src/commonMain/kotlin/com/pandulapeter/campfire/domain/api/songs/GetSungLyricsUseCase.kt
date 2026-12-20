/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.songs

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlinx.coroutines.flow.Flow

interface GetSungLyricsUseCase {

    /**
     * The words of each of these songs as they are sung, read from its file as the player of [instrument] reads it, for a
     * search through the whole library. A song whose file is missing or could not be read is left out.
     *
     * Each song is emitted as it is worked out, on the collector's dispatcher, so a collector on the web's only thread
     * can give the thread up between two songs.
     */
    operator fun invoke(fileNames: List<String>, instrument: UserPreferences.Instrument): Flow<SungLyrics>
}
