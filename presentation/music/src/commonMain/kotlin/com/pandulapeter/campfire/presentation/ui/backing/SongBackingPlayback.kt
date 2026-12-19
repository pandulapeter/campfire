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
 * A song played can be paused ([pause], [paused]): it stops as any stop does, faded on the engine, and [playOrResume]
 * plays it again from the start of the bar it was heard in, after the count-in, rather than from the sample it stopped
 * on: a player stopped mid-bar comes back in on its beat one, counted in, and the engine needs no state of a stopped
 * session kept. The pause is the screen's to hold: another song shown, a stop, a section played, or a new text forgets it.
 * While it is held, and through its resume's count-in, the page holds its light at the bar it comes in at ([held]).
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

    private val _pending = MutableStateFlow<PendingSection?>(null)

    /** The section a press started the backing from or moved it to, until its first bar is heard; null otherwise. */
    val pending: StateFlow<PendingSection?> = _pending.asStateFlow()

    private val _paused = MutableStateFlow<SongBackingPause?>(null)

    /** Where the song paused ([pause]) plays again from, null while none is paused. */
    val paused: StateFlow<SongBackingPause?> = _paused.asStateFlow()

    private val _held = MutableStateFlow<SongBackingPause?>(null)

    /**
     * Where the page holds the backing's light still: the pause ([paused]) while the song is paused, and on through the
     * count-in of its resume until that bar is heard, so that what was played stays dimmed and the bar it comes in at
     * lit rather than the page clearing for the count-in; null otherwise.
     */
    val held: StateFlow<SongBackingPause?> = _held.asStateFlow()

    /** The text of the song whose backing plays, which a pause keeps ([SongBackingPause.text]). */
    private var playedText: String? = null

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
        forgetPause()
        playedText = text
        if (_song.value == fileName && player.isPlaying.value && _tab.value == null) {
            println("Song backing moved to ${section.named()}, bar ${section.firstBar}")
            tab?.let { println("Song backing moved to a tab in the song: ${it.barCounts()}") }
            _pending.value = PendingSection(section, isMove = true)
            player.moveTo(section.firstBar)
            return
        }
        // Another song's would otherwise be updated to this one's text rather than started over.
        if (player.isPlaying.value) player.stop()
        println("Song backing played from ${section.named()}, bar ${section.firstBar}")
        tab?.let { println("Song backing started with a tab in the song: ${it.barCounts()}") }
        _song.value = fileName
        _pending.value = PendingSection(section, isMove = false)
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
        forgetPause()
        playedText = text
        if (player.isPlaying.value) player.stop()
        println("Song backing played a tab alone: ${tab.barCounts()}")
        _song.value = fileName
        _pending.value = null
        _tab.value = tab.environment
        player.start(sourceOf(text, playback, tabs, tunes).copy(onlyTab = tab.environment), isTrackMixed = false)
    }

    /**
     * Plays the song [fileName] as [play] does, from where it was paused ([paused]) where it was, else from [section]: what
     * the backing button and Space start.
     */
    fun playOrResume(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer?, section: SongBackingSection, tunes: Map<Int, PlayableTune> = emptyMap()) {
        val pause = _paused.value?.takeIf { it.fileName == fileName }
        if (pause != null) println("Song backing resumed")
        play(fileName, text, playback, tabs, pause?.let { SongBackingSection(environments = emptyList(), firstBar = it.bar) } ?: section, tunes = tunes)
        // Held through the count-in, the player having been handed the bar it comes in at before any beat is heard.
        if (pause != null) _held.value = pause
    }

    /**
     * Pauses the song [fileName] where its backing plays: stopped, remembering the bar heard ([paused]), the bar it was
     * moved to while that is still to come (a section pressed and not yet reached), or during the count-in the bar it was
     * started at. A tab looping alone, which has no place in the song to come back to, stops instead; nothing where another
     * song plays.
     */
    fun pause(fileName: String) {
        if (_song.value != fileName) return
        val pending = _pending.value
        val bar = pending?.takeIf { it.isMove }?.section?.firstBar ?: player.heardBeat.value?.accompanimentBar ?: pending?.section?.firstBar
        val text = playedText
        if (_tab.value != null || bar == null || text == null) return stop(fileName)
        println("Song backing paused")
        // Held before the player stops, so that the page never sees the backing stopped with nothing held.
        val pause = SongBackingPause(fileName = fileName, bar = bar, text = text)
        _paused.value = pause
        _held.value = pause
        stop()
    }

    /** Forgets a pause and the light the page holds for it: the screen holding it is left. */
    fun forgetPause() {
        _paused.value = null
        _held.value = null
    }

    /**
     * Stops the backing of the song [fileName], forgetting its pause and the light held for it; nothing where another
     * plays. A paused song is stopped too (song details' stop button), its next play starting from its first bar.
     */
    fun stop(fileName: String) {
        if (_held.value?.fileName == fileName) {
            if (_song.value != fileName) println("Song backing stopped while paused")
            forgetPause()
        }
        if (_song.value != fileName) return
        println("Song backing stopped")
        stop()
    }

    /**
     * Hands the playing backing of [fileName] its new [text] or [playback], heard from the next beat; nothing where another
     * plays. A new text forgets the song's pause, whose bar may no longer be where it was; a new playback keeps it.
     */
    fun update(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()) {
        if (_held.value?.let { it.fileName == fileName && it.text != text } == true) forgetPause()
        if (_song.value != fileName || !player.isPlaying.value) return
        playedText = text
        player.update(sourceOf(text, playback, tabs, tunes).copy(onlyTab = _tab.value))
    }

    /** Stops a song's backing, and forgets its pause, unless it is [fileName]'s: the page turned to another song of the setlist. */
    fun stopUnless(fileName: String?) {
        if (_held.value?.fileName.let { it != null && it != fileName }) forgetPause()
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

    /**
     * Lets go of the song and the section pressed however the player stops, and of the light held through a resume's
     * count-in that the player ended (a pause keeps its own, being set before the player stops).
     */
    private fun startFollowingPlayer(scope: CoroutineScope) = scope.launch {
        player.isPlaying.collect { isPlaying ->
            if (!isPlaying) {
                _song.value = null
                _pending.value = null
                _tab.value = null
                if (_paused.value == null) _held.value = null
            }
        }
    }

    /**
     * Lets go of the section pressed once its first bar is heard, so its chip shows the loop playing there, and of the
     * light held for a resume once the loop is heard.
     */
    private fun startFollowingBars(scope: CoroutineScope) = scope.launch {
        player.heardBeat.collect { beat ->
            val bar = beat?.accompanimentBar ?: return@collect
            _held.value = null
            val bars = player.loop.value?.accompaniment?.bars ?: return@collect
            if (_pending.value?.section?.firstBar?.mod(bars) == bar) _pending.value = null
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
