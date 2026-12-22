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

import com.pandulapeter.campfire.data.model.song.SongContent

interface GetSongContentUseCase {

    /** A song of the library, or one of a followed link by its `FollowedName`. Null if the file is missing or could not be read. */
    suspend operator fun invoke(fileName: String): SongContent?
}
