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

import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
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
 * already. Until the loop is heard there, the section pressed is [pending], whose chip shows the wait. A tab the song
 * does not play at its place loops alone instead ([playTab], [tab]), as the groovebox's draft does.
 *
 * Every text is handed with the reader its tabs are read for (`TabReading.player`, the page's) and its tunes as heard
 * (`rememberPlayableTunes`), which the page's own reading of the plays (`songBackingPlaysOf`) is given too, so that the
 * loop's bars are the page's.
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

    private val _tab = MutableStateFlow<Int?>(null)

    /** The tab (its `PlayableTab.environment`) looping alone ([playTab]), null while the song plays or nothing does. */
    val tab: StateFlow<Int?> = _tab.asStateFlow()

    /**
     * Plays the backing of the song [fileName] from [section]'s first bar, the song's text and playback being [text] and
     * [playback]: from silence where it does not play (another song's stopped first), else by moving the playing loop.
     * [tab] is the tab the section is, which the breadcrumbs count the bars of.
     */
    fun play(
        fileName: String,
        text: String,
        playback: SongPlayback,
        tabs: TabPlayer?,
        section: SongBackingSection,
        tab: PlayableTab? = null,
        tunes: Map<Int, PlayableTune> = emptyMap(),
    ) {
        if (_song.value == fileName && player.isPlaying.value && _tab.value == null) {
            println("Song backing moved to ${section.named()}, bar ${section.firstBar}")
            tab?.let { println("Song backing moved to a tab in the song: ${it.barCounts()}") }
            _pending.value = section
            player.moveTo(section.firstBar)
            return
        }
        // Another song's would otherwise be updated to this one's text rather than started over.
        if (player.isPlaying.value) player.stop()
        println("Song backing played from ${section.named()}, bar ${section.firstBar}")
        tab?.let { println("Song backing started with a tab in the song: ${it.barCounts()}") }
        _song.value = fileName
        _pending.value = section
        _tab.value = null
        if (tunes.isNotEmpty()) println("Song backing started with ${tunes.size} tunes, ${tunes.values.sumOf { it.notes.size }} notes")
        player.start(sourceOf(text, playback, tabs, tunes), startBar = section.firstBar, isPlayedOnce = true, isTrackMixed = false)
    }

    /**
     * Loops the tab [tab] of the song [fileName] alone, from its first bar, in its own style (none where it names
     * none) after the count-in, round and round until stopped: a learner's loop of a picking pattern or a riff the song
     * does not play at its place. Whatever played is stopped first.
     */
    fun playTab(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer, tab: PlayableTab, tunes: Map<Int, PlayableTune> = emptyMap()) {
        if (player.isPlaying.value) player.stop()
        println("Song backing played a tab alone: ${tab.barCounts()}")
        _song.value = fileName
        _pending.value = null
        _tab.value = tab.environment
        player.start(sourceOf(text, playback, tabs, tunes).copy(onlyTab = tab.environment), isTrackMixed = false)
    }

    /** Stops the backing of the song [fileName]; nothing where another plays. */
    fun stop(fileName: String) {
        if (_song.value != fileName) return
        println("Song backing stopped")
        stop()
    }

    /** Hands the playing backing of [fileName] its new [text] or [playback], heard from the next beat; nothing where another plays. */
    fun update(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()) {
        if (_song.value == fileName && player.isPlaying.value) player.update(sourceOf(text, playback, tabs, tunes).copy(onlyTab = _tab.value))
    }

    /** Stops a song's backing unless it is [fileName]'s: the page turned to another song of the setlist. */
    fun stopUnless(fileName: String?) {
        val playing = _song.value ?: return
        if (playing != fileName) {
            println("Song backing stopped: another song shown")
            stop()
        }
    }

    private fun SongBackingSection.named() = when {
        tab != null -> "tab $tab"
        sung != null -> "sung section $sung"
        else -> "grid ${environments.firstOrNull()}"
    }

    /** How many of a tab's bars as written its columns read and how many they do not: never what it plays. */
    private fun PlayableTab.barCounts() = writtenBars.count { it.isReadable }.let { readable -> "$readable readable bars, ${writtenBars.size - readable} unreadable" }

    private fun stop() {
        _song.value = null
        _pending.value = null
        _tab.value = null
        player.stop()
    }

    /** Lets go of the song and the section pressed however the player stops. */
    private fun startFollowingPlayer(scope: CoroutineScope) = scope.launch {
        player.isPlaying.collect { isPlaying ->
            if (!isPlaying) {
                _song.value = null
                _pending.value = null
                _tab.value = null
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
         * file's own, its later tempos keeping their ratio to the file's opening one, as the click's do; its tabs read for
         * [tabs] (null for none), its ABC tunes as [tunes] heard them.
         */
        fun sourceOf(text: String, playback: SongPlayback, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()) = BackingSource(
            text = text,
            pitch = backingPitchOf(playback),
            tempo = playback.tempo.takeUnless { it.isDefault }?.bpm,
            tabs = tabs,
            tunes = tunes,
        )
    }
}
