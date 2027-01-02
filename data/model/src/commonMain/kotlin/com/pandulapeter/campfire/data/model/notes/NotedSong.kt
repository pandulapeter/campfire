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

/**
 * The song a [SongNotes] is about, in words, for finding it again and for telling the reader of it where it is gone.
 *
 * @param fileName The song's file name, or what a song of a followed link is called (`FollowedName`).
 */
data class NotedSong(
    val fileName: String,
    val title: String,
    val artist: String,
)
