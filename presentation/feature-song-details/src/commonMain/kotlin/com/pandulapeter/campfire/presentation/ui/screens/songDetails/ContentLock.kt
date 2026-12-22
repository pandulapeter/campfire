/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.song.Song

/**
 * Whether nothing of what [song] says can be changed here: where nothing at all can ([isReadOnly]), and in a song of a
 * followed link, which is its sender's to change and its reader's to play, so that its key, tempo, and capo stay to be set.
 */
internal fun isContentLocked(song: Song?, isReadOnly: Boolean) = isReadOnly || song != null && FollowedName.isFollowed(song.fileName)
