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

import com.pandulapeter.campfire.data.model.song.SongOnScreen

/**
 * The song on screen, kept in a file of its own outside the library and the preferences: written at every song turned to,
 * it must neither reach whoever watches the preferences nor be said to have failed. Never exported, synced or backed up.
 */
interface SongOnScreenLocalSource {

    /** Null when there is none, and when the one there does not read as one. */
    suspend fun loadSongOnScreen(): SongOnScreen?

    /** Replaces the stored song; null deletes it. */
    suspend fun saveSongOnScreen(song: SongOnScreen?)
}
