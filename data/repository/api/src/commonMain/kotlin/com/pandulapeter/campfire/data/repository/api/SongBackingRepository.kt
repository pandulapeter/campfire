/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.groove.StoredSongBacking

/**
 * Edit backing's working text, a song's whole text kept on the device outside the library and the preferences until it
 * is saved or discarded: never exported, synced, or backed up.
 */
interface SongBackingRepository {

    /** Null when there is none, and when the one there cannot be read. */
    suspend fun loadSongBacking(): StoredSongBacking?

    /** Replaces the stored working text, null deleting it. Writes land in the order they were asked for. */
    suspend fun saveSongBacking(songBacking: StoredSongBacking?)
}
