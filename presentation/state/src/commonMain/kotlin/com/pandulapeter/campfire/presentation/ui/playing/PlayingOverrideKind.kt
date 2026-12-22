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

import com.pandulapeter.campfire.data.model.follow.FollowedOverride
import com.pandulapeter.campfire.data.model.follow.FollowedPlaying
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song

/** One of the overrides of how a song is played, and where each store keeps it. */
internal enum class PlayingOverrideKind {
    TRANSPOSITION,
    TEMPO,
    CAPO;

    fun of(preferences: UserPreferences) = when (this) {
        TRANSPOSITION -> preferences.transpositions
        TEMPO -> preferences.tempos
        CAPO -> preferences.capos
    }

    fun with(preferences: UserPreferences, overrides: Map<String, Int>) = when (this) {
        TRANSPOSITION -> preferences.copy(transpositions = overrides)
        TEMPO -> preferences.copy(tempos = overrides)
        CAPO -> preferences.copy(capos = overrides)
    }

    fun of(entry: Setlist.Entry) = when (this) {
        TRANSPOSITION -> entry.transposition.takeIf { it != 0 }
        TEMPO -> entry.tempo
        CAPO -> entry.capo
    }

    fun with(entry: Setlist.Entry, value: Int?) = when (this) {
        TRANSPOSITION -> entry.copy(transposition = value ?: 0)
        TEMPO -> entry.copy(tempo = value)
        CAPO -> entry.copy(capo = value)
    }

    fun of(playing: FollowedPlaying) = when (this) {
        TRANSPOSITION -> playing.transposition
        TEMPO -> playing.tempo
        CAPO -> playing.capo
    }

    fun with(playing: FollowedPlaying, override: FollowedOverride?) = when (this) {
        TRANSPOSITION -> playing.copy(transposition = override)
        TEMPO -> playing.copy(tempo = override)
        CAPO -> playing.copy(capo = override)
    }

    /**
     * What a followed copy says about it for [song], in [entry] of its setlist or by itself: what sounds, so that a key
     * changed in the song's file and one changed in the setlist are the same news to the reader.
     */
    fun sentBy(song: Song?, entry: Setlist.Entry?) = when (this) {
        TRANSPOSITION -> "${entry?.transposition ?: 0} ${song?.transpose ?: 0} ${song?.key.orEmpty()}"
        TEMPO -> "${entry?.tempo ?: song?.tempo}"
        CAPO -> "${entry?.capo ?: song?.capo}"
    }
}
