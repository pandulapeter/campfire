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

import com.pandulapeter.campfire.data.model.song.SongOnScreen

interface TakeSongOnScreenUseCase {

    /** Takes the song a previous run had on screen off the device and answers it, or null where there is none. Throws where it cannot be taken off, and must not be opened. */
    suspend operator fun invoke(): SongOnScreen?
}
