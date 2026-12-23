/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.deletion

import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * A song deleted from the library, with everything bringing it back takes.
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
