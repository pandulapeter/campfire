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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A song's backing on song details: the song's grids played by the one [player], at the pitch and tempo the song is
 * played at on this device ([sourceOf]), which the file never holds. One song at a time, by its file name ([song]); the
 * player stopping any other way (its screen left, the engine stopped) lets go of it, so a song is never shown playing
 * once nothing does.
 */
class SongBackingPlayback(
    scope: CoroutineScope,
    private val player: BackingPlayer,
) {

    private val _song = MutableStateFlow<String?>(null)

    /** The file name of the song whose backing plays (or is starting), null while none does. */
    val song: StateFlow<String?> = _song.asStateFlow()

    /** Starts the backing of the song [fileName], or stops it where it plays; the song's text and playback are [text] and [playback]. */
    fun toggle(fileName: String, text: String, playback: SongPlayback) {
        if (_song.value == fileName && player.isPlaying.value) {
            println("Song backing stopped")
            stop()
            return
        }
        // Another song's would otherwise be updated to this one's text rather than started over.
        if (player.isPlaying.value) player.stop()
        println("Song backing played")
        _song.value = fileName
        player.start(sourceOf(text, playback))
    }

    /** Hands the playing backing of [fileName] its new [text] or [playback], heard from the next beat; nothing where another plays. */
    fun update(fileName: String, text: String, playback: SongPlayback) {
        if (_song.value == fileName && player.isPlaying.value) player.update(sourceOf(text, playback))
    }

    /** Stops a song's backing unless it is [fileName]'s: the page turned to another song of the setlist. */
    fun stopUnless(fileName: String?) {
        val playing = _song.value ?: return
        if (playing != fileName) {
            println("Song backing stopped: another song shown")
            stop()
        }
    }

    private fun stop() {
        _song.value = null
        player.stop()
    }

    init {
        scope.launch { player.isPlaying.collect { isPlaying -> if (!isPlaying) _song.value = null } }
    }

    companion object {

        /**
         * What the player hears of a song's [text] played as [playback]: its chords moved as `ui/playing` rules a capo
         * ([backingPitchOf]), at the tempo it is played at on this device ([SongPlayback.tempo]) where that is not the
         * file's own, which is then written into the header the player reads alone.
         */
        fun sourceOf(text: String, playback: SongPlayback) = BackingSource(
            text = if (playback.tempo.isDefault) text else BackingDraftText.withTempo(text, playback.tempo.bpm),
            pitch = backingPitchOf(playback),
        )
    }
}
