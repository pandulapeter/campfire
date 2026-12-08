/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.groove.StoredSongBacking

/**
 * Edit backing's working text, one slot of its own beside the Backing screen's draft and the editor's, outside the
 * library and the preferences document: a song's whole text, rewritten every time an edit holds still. Never exported,
 * synced, or backed up.
 */
interface SongBackingLocalSource {

    /** Null when there is none, and when the one there cannot be read: a working text is worth keeping, not failing over. */
    suspend fun loadSongBacking(): StoredSongBacking?

    /** Replaces the stored working text; null deletes it. */
    suspend fun saveSongBacking(songBacking: StoredSongBacking?)
}
