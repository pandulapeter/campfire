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

import com.pandulapeter.campfire.data.model.song.SongOnScreen

/** The song on screen, noted on this device alone for a start soon after to open again. Every failure is thrown, for the caller to keep quiet about. */
interface SongOnScreenRepository {

    /** Takes the note off the device and answers it, or null where there is none; throws where it cannot be taken off. */
    suspend fun takeSongOnScreen(): SongOnScreen?

    /** Replaces the note, null deleting it. Writes land in the order they were asked for. */
    suspend fun noteSongOnScreen(song: SongOnScreen?)
}
