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
import com.pandulapeter.campfire.data.model.song.EditorDraft

/**
 * A song deleted from the library, with everything bringing it back takes.
 *
 * @param text What its file held.
 * @param setlists Its place in each setlist that held it.
 * @param overrides What the preferences kept for it.
 * @param unsavedTexts What was typed in it and never saved, each alone, so that it is gone for good only with the song.
 */
data class DeletedSong(
    val fileName: String,
    val text: String,
    val setlists: List<Place>,
    val overrides: SongOverrides,
    val unsavedTexts: List<EditorDraft> = emptyList(),
) {

    /**
     * @param setlistFileName Two places may name two setlists by one name, one of them having taken it over from the other.
     * @param entries Those of the setlist as they were with the song: what says where among the others it stood, and how
     *   that setlist plays it.
     * @param since When the setlist took [setlistFileName], in milliseconds since the epoch, which tells it apart from one
     *   deleted under that name before. Null where it had the name when the song was deleted.
     */
    data class Place(
        val setlistFileName: String,
        val entries: List<Setlist.Entry>,
        val since: Long? = null,
    )
}
