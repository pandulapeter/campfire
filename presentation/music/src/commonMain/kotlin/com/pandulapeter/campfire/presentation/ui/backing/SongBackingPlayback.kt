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
 *
 * Each section's play chip plays the song from the section's first bar ([play]) to the end of its last bar, where it
 * ends by itself as a stop made on that bar line would (never round to the song's start, which only the groovebox's loop
 * does); pressed while the song plays, it moves the playing loop there at the next bar line, the player being in time
 * already. Until the loop is heard there, the section pressed is [pending], whose chip shows the wait.
 */
class SongBackingPlayback(
    scope: CoroutineScope,
    private val player: BackingPlayer,
) {

    private val _song = MutableStateFlow<String?>(null)

    /** The file name of the song whose backing plays (or is starting), null while none does. */
    val song: StateFlow<String?> = _song.asStateFlow()

    private val _pending = MutableStateFlow<SongBackingSection?>(null)

    /** The section a press started the backing from or moved it to, until its first bar is heard; null otherwise. */
    val pending: StateFlow<SongBackingSection?> = _pending.asStateFlow()

    /**
     * Plays the backing of the song [fileName] from [section]'s first bar, the song's text and playback being [text] and
     * [playback]: from silence where it does not play (another song's stopped first), else by moving the playing loop.
     */
    fun play(fileName: String, text: String, playback: SongPlayback, section: SongBackingSection) {
        if (_song.value == fileName && player.isPlaying.value) {
            println("Song backing moved to ${section.named()}, bar ${section.firstBar}")
            _pending.value = section
            player.moveTo(section.firstBar)
            return
        }
        // Another song's would otherwise be updated to this one's text rather than started over.
        if (player.isPlaying.value) player.stop()
        println("Song backing played from ${section.named()}, bar ${section.firstBar}")
        _song.value = fileName
        _pending.value = section
        player.start(sourceOf(text, playback), startBar = section.firstBar, isPlayedOnce = true, isTrackMixed = false)
    }

    /** Stops the backing of the song [fileName]; nothing where another plays. */
    fun stop(fileName: String) {
        if (_song.value != fileName) return
        println("Song backing stopped")
        stop()
    }

    /**
     * Lets go of the backing of [fileName] without stopping it, for the groove sheet that takes it over
     * ([BackingPlayer.takeOver]): the page lights nothing of it any more. Answers whether it was handed over: only one
     * the engine plays, heard or counting in; one still being arranged has nothing to go on from, and another song's is
     * not this one's.
     */
    fun handOver(fileName: String): Boolean {
        if (_song.value != fileName || !player.isOnEngine) return false
        println("Song backing handed to the groove sheet")
        _song.value = null
        _pending.value = null
        player.takeOver()
        return true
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

    private fun SongBackingSection.named() = if (sung != null) "sung section $sung" else "grid ${environments.firstOrNull()}"

    private fun stop() {
        _song.value = null
        _pending.value = null
        player.stop()
    }

    /** Lets go of the song and the section pressed however the player stops. */
    private fun startFollowingPlayer(scope: CoroutineScope) = scope.launch {
        player.isPlaying.collect { isPlaying ->
            if (!isPlaying) {
                _song.value = null
                _pending.value = null
            }
        }
    }

    /** Lets go of the section pressed once its first bar is heard, so its chip shows the loop playing there. */
    private fun startFollowingBars(scope: CoroutineScope) = scope.launch {
        player.heardBeat.collect { beat ->
            val bar = beat?.accompanimentBar ?: return@collect
            val bars = player.loop.value?.accompaniment?.bars ?: return@collect
            if (_pending.value?.firstBar?.mod(bars) == bar) _pending.value = null
        }
    }

    init {
        startFollowingPlayer(scope)
        startFollowingBars(scope)
    }

    companion object {

        /**
         * What the player hears of a song's [text] played as [playback]: its chords moved as `ui/playing` rules a capo
         * ([backingPitchOf]), at the tempo it is played at on this device ([SongPlayback.tempo]) where that is not the
         * file's own, its later tempos keeping their ratio to the file's opening one, as the click's do.
         */
        fun sourceOf(text: String, playback: SongPlayback) = BackingSource(
            text = text,
            pitch = backingPitchOf(playback),
            tempo = playback.tempo.takeUnless { it.isDefault }?.bpm,
        )
    }
}
