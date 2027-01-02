/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.notes

/** What is about to be put above [line] of a song's text as it is now, or on the song as a whole where that is null, see [SongNote]. */
data class NewSongNote(
    val line: Int?,
    val content: SongNote.Content,
)
