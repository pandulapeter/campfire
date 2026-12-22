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

import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * A song [DeleteSongUseCase] deleted, as [RestoreSongUseCase] brings it back.
 *
 * @param text What its file held.
 * @param setlists The entries of each setlist that held it, by the setlist's file name, as they were with it: what says
 *   where among the others it stood, and how that setlist plays it.
 * @param overrides What the preferences kept for it.
 */
data class DeletedSong(
    val fileName: String,
    val text: String,
    val setlists: Map<String, List<Setlist.Entry>>,
    val overrides: SongOverrides,
)
