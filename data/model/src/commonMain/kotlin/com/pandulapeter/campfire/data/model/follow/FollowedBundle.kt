/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.follow

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song

/**
 * What a followed link's shared copy holds, as it was last downloaded. Every file name in it, the setlist's entries
 * included, is a [FollowedName], so that nothing of it can be taken for the library's.
 *
 * @param setlist Null for a link to one song. Never archived, whatever its sender did with theirs.
 */
data class FollowedBundle(
    val setlist: Setlist?,
    val songs: List<Song>,
)
