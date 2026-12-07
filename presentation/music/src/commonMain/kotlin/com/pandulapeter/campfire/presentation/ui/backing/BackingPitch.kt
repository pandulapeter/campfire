/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback

/**
 * Where a backing's chords sound: the file's chords moved by [shapeTransposition] are the shapes fingered, and every one
 * of them sounds [capo] semitones higher, as a shape above a capo does.
 *
 * The caller moves the song by [shapeTransposition] (`ChordProTransposer.transpose`) before reading its grids, so that the
 * grid names the shapes and a `{define}` or a player's pick is found for them as `ui/chords` finds it, and hands [capo] to
 * the arranger ([BackingSetting.capo]).
 */
data class BackingPitch(
    val shapeTransposition: Int,
    val capo: Int,
)

/**
 * What a song played as [playback] sounds: a capo keeps the shapes and raises the pitch, unless the reader keeps the key
 * ([SongPlayback.capoKeepsKey]), when the pitch counts the file's own `{capo}` alone and a capo the setlist or the device
 * puts on moves the shapes down by itself instead, as `ui/playing` rules it.
 */
fun backingPitchOf(playback: SongPlayback): BackingPitch {
    val fret = playback.capo.fret
    val shapeTransposition = if (playback.capoKeepsKey) playback.transposition - (fret - playback.capo.songFret) else playback.transposition
    return BackingPitch(shapeTransposition = shapeTransposition, capo = fret)
}
