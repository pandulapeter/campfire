/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.model.MetronomePattern

/**
 * The two lines the platform's media controls show for a playing click, see `MetronomeNotification`, and whether a backing
 * track plays it rather than the metronome.
 */
internal data class MetronomeNowPlaying(val title: String, val artist: String, val isBacking: Boolean)

/**
 * What the platform's media controls (Now Playing, Android's media card, the browser's media session) name for the
 * [pattern] being heard: the song it plays for by its artist, else the tempo and the time signature ([tempoAndMeter]) by
 * what plays them. What plays them, which also stands in for a song with no artist, is the backing track where one plays
 * (from its count-in on, and with the clicks on or off), else the metronome. Read from the heard pattern, so it changes as
 * a backing comes in or is taken away, not as it is asked for. With nothing heard ([pattern] and [tempoAndMeter] null), a
 * song's backing is starting or paused, which its song names, else the backing track.
 */
internal fun metronomeNowPlayingOf(
    pattern: MetronomePattern?,
    songTitle: String?,
    songArtist: String?,
    tempoAndMeter: String?,
    metronomeTitle: String,
    backingTitle: String,
): MetronomeNowPlaying {
    val isBacking = pattern == null || pattern.accompaniment != null
    return MetronomeNowPlaying(
        title = songTitle ?: tempoAndMeter ?: backingTitle,
        artist = songArtist?.takeIf { songTitle != null && it.isNotBlank() } ?: if (isBacking) backingTitle else metronomeTitle,
        isBacking = isBacking,
    )
}
