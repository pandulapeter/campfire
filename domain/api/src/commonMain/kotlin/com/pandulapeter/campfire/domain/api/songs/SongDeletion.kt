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

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted

/**
 * What [DeleteSongUseCase] did, the file being gone either way.
 *
 * @param haveReferencesBeenRemoved False leaves a setlist or a saved transposition naming a file that is gone: a setlist
 *   then shows the song as missing.
 * @param deleted What brings the song back, null where its file could not be read before it went.
 */
data class SongDeletion(
    val haveReferencesBeenRemoved: Boolean,
    val deleted: RecentlyDeleted.Song?,
)
