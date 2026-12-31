/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.song.Song

/**
 * Plays the song opened from [setlistFileName], or from the library for null, in a key picked by its name, for which
 * [transpositionOf] answers the transposition. It is asked when the write has its turn, with the song and how it is played
 * as they are by then: a Move to song file still being written as the key was picked has moved the file's own key, and a
 * transposition counted from the old one would land the song in another key than the one named. Null where the key cannot
 * be told any more, which changes nothing.
 */
fun PlayingOverrides.pickKey(songFileName: String, setlistFileName: String?, transpositionOf: (song: Song, playback: SongPlayback) -> Int?) {
    val listed = readingOf(songFileName)
    changeTransposition(songFileName = songFileName, setlistFileName = setlistFileName) { place ->
        // The library has yet to list a song by a name it was just given.
        val song = readingOf(place.songFileName) ?: listed?.copy(fileName = place.songFileName)
        val transposition = song?.let { transpositionOf(it, songPlaybackOf(it, place.setlistFileName, snapshotNow())) }
        return@changeTransposition { stored -> transposition ?: stored }
    }
}
