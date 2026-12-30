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
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.SessionRequest
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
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
 * While it is held, and through its resume's count-in, the page holds its light at the bar it comes in at ([held]). A
 * call, another app's audio, or the output going away pauses a song the same way, where its screen holds a pause
 * (`holdsPause`), and so does a resume the platform refuses while the call is still on, which keeps the pause it resumed.
 * Where it stands is told to [metronome] ([Metronome.setPauseState]), so that the platform's media session stays up as
 * paused while a pause is held and as playing from a start's press on, and its presses ([Metronome.sessionRequests]) reach
 * the screen ([answerSessionRequests]).
 *
 * Every text is handed with the reader its tabs are read for (`TabReading.player`, the page's) and its tunes as heard
 * (`rememberPlayableTunes`), which the page's own reading of the plays (`songBackingPlaysOf`) is given too, so that the
 * loop's bars are the page's.
 */
class SongBackingPlayback(
    scope: CoroutineScope,
    private val player: BackingPlayer,
    private val metronome: Metronome,
    private val isSongDrawnOn: StateFlow<Boolean>,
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

    /** Where this holder stands, as the media session reads it ([Metronome.pauseState]). */
    val pauseState: StateFlow<HeldPauseState> = metronome.pauseState

    /** The text of the song whose backing plays, which a pause keeps ([SongBackingPause.text]). */
    private var playedText: String? = null

    /**
     * Whether the screen playing the song holds a pause (song details), which an interruption then leaves; one that does
     * not (the song editor's Visual pane) could neither show, resume, nor forget it.
     */
    private var holdsPause = false

    private val _tab = MutableStateFlow<Int?>(null)

    /** The tab (its `PlayableTab.environment`) looping alone ([playTab]), null while the song plays or nothing does. */
    val tab: StateFlow<Int?> = _tab.asStateFlow()

    /**
     * Plays the backing of the song [fileName] from [section]'s first bar, the song's text and playback being [text] and
     * [playback]: from silence where it does not play (another song's stopped first), else by moving the playing loop.
     * [tab] is the first tab the section is, which the breadcrumbs count the bars of. Where [holdsPause], an interruption pauses
     * the song rather than ending it.
     */
    fun play(
        fileName: String,
        text: String,
        playback: SongPlayback,
        tabs: TabPlayer?,
        section: SongBackingSection,
        tab: PlayableTab? = null,
        tunes: Map<Int, PlayableTune> = emptyMap(),
        holdsPause: Boolean = false,
    ) = play(fileName, text, playback, tabs, section, tab, tunes, holdsPause, resumed = null)

    /** Plays as the public [play] does, holding the light of the pause [resumed] from before the player starts. */
    private fun play(
        fileName: String,
        text: String,
        playback: SongPlayback,
        tabs: TabPlayer?,
        section: SongBackingSection,
        tab: PlayableTab?,
        tunes: Map<Int, PlayableTune>,
        holdsPause: Boolean,
        resumed: SongBackingPause?,
    ) {
        told {
            forgetHeldPause()
            playedText = text
            this.holdsPause = holdsPause
            if (_song.value == fileName && player.isPlaying.value && _tab.value == null) {
                println("Song backing moved to ${section.named()}, bar ${section.firstBar}")
                tab?.let { println("Song backing moved to a tab in the song: ${it.barCounts()}") }
                _pending.value = PendingSection(section, isMove = true)
                player.moveTo(section.firstBar)
                return
            }
            // Another song's would otherwise be updated to this one's text rather than started over.
            stopForAnother()
            println("Song backing played from ${section.named()}, bar ${section.firstBar}")
            tab?.let { println("Song backing started with a tab in the song: ${it.barCounts()}") }
            setSong(fileName)
            _pending.value = PendingSection(section, isMove = false)
            setTab(null)
            if (tunes.isNotEmpty()) println("Song backing started with ${tunes.size} tunes, ${tunes.values.sumOf { it.notes.size }} notes")
            // Held through the count-in, and before the player starts, so that a start the platform refuses at once finds it.
            setHeld(resumed)
            player.start(sourceOf(text, playback, tabs, tunes), startBar = section.firstBar, isPlayedOnce = true, isTrackMixed = false)
        }
    }

    /**
     * Loops the tab [tab] of the song [fileName] alone, from its first bar, in its own style (none where it names
     * none) after the count-in, round and round until stopped: a learner's loop of a picking pattern or a riff the song
     * does not play at its place. Whatever played is stopped first.
     */
    fun playTab(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer, tab: PlayableTab, tunes: Map<Int, PlayableTune> = emptyMap()) {
        told {
            forgetHeldPause()
            playedText = text
            holdsPause = false
            stopForAnother()
            println("Song backing played a tab alone: ${tab.barCounts()}")
            setSong(fileName)
            _pending.value = null
            setTab(tab.environment)
            player.start(sourceOf(text, playback, tabs, tunes).copy(onlyTab = tab.environment), isTrackMixed = false)
        }
    }

    /**
     * Plays the song [fileName] as [play] does, from where it was paused ([paused]) where it was, else from [section]: what
     * the backing button and Space start, [holdsPause] as [play] has it.
     */
    fun playOrResume(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer?, section: SongBackingSection, tunes: Map<Int, PlayableTune> = emptyMap(), holdsPause: Boolean = false) {
        val pause = _paused.value?.takeIf { it.fileName == fileName }
        if (pause != null) println("Song backing resumed")
        val from = pause?.let { SongBackingSection(environments = emptyList(), firstBar = it.bar) } ?: section
        play(fileName, text, playback, tabs, from, tab = null, tunes = tunes, holdsPause = holdsPause, resumed = pause)
    }

    /**
     * Pauses the song [fileName] where its backing plays: stopped, remembering the bar heard ([paused]), the bar it was
     * moved to while that is still to come (a section pressed and not yet reached), or during the count-in the bar it was
     * started at. A tab looping alone, which has no place in the song to come back to, stops instead; nothing where another
     * song plays.
     */
    fun pause(fileName: String) {
        told {
            if (_song.value != fileName) return
            val bar = resumeBar(player.heardBeat.value?.accompanimentBar)
            if (_tab.value != null || bar == null || playedText == null) return stop(fileName)
            println("Song backing paused at bar $bar")
            // Held before the player stops, so that the page never sees the backing stopped with nothing held.
            holdPause(fileName, bar)
            stop()
        }
    }

    /**
     * The bar a pause plays again from, [heardBar] being the loop's bar heard: the bar a section pressed moved the backing
     * to while that is still to come, else the bar heard, else during the count-in the bar it was started at.
     */
    private fun resumeBar(heardBar: Int?): Int? {
        val pending = _pending.value
        return pending?.takeIf { it.isMove }?.section?.firstBar ?: heardBar ?: pending?.section?.firstBar
    }

    private fun holdPause(fileName: String, bar: Int) {
        val pause = SongBackingPause(fileName = fileName, bar = bar, text = playedText ?: return)
        setPaused(pause)
        setHeld(pause)
    }

    /**
     * Pauses the song whose backing the engine stopped on its own, as [pause] would have: a call, another app, or the
     * output going away, or a resume refused while the light of its pause is still held (the call still on). A song
     * whose screen holds no pause, a tab looping alone, and a first start refused end with no pause.
     */
    private fun pauseInterrupted(interruption: BackingInterruption) {
        val fileName = _song.value ?: return
        if (!holdsPause || _tab.value != null) return
        val isResumeRefused = interruption.reason == MetronomeStopReason.AUDIO_REFUSED && _held.value != null
        if (interruption.reason !in PAUSING_REASONS && !isResumeRefused) return
        val bar = resumeBar(interruption.bar) ?: return
        println("Song backing paused at bar $bar: ${interruption.reason}")
        holdPause(fileName, bar)
    }

    /**
     * Whether the export screen or the tuner sheet is up over the screen (`SoundLifetime`), which stopped the sound and
     * leaves no way to stop it again: a pause it kept is offered to nothing outside the app meanwhile (the media session
     * ends), and again once it is gone, if still held. The song drawn on ([isSongDrawnOn]), whose controls rest, is the same.
     */
    private var isCovered = false

    fun setCovered(isCovered: Boolean) = told {
        this.isCovered = isCovered
    }

    /**
     * Forgets a pause and the light the page holds for it, and that the song's screen holds one at all: the screen is
     * left, so an interruption ending the backing in the frames before the screen's stop reaches the engine pauses
     * nothing that screen could show, resume, or forget.
     */
    fun forgetPause() {
        told {
            holdsPause = false
            forgetHeldPause()
        }
    }

    /** Forgets a pause and the light the page holds for it, its screen still holding the next one. */
    private fun forgetHeldPause() {
        setPaused(null)
        setHeld(null)
    }

    private fun setPaused(pause: SongBackingPause?) {
        _paused.value = pause
        tellEngine()
    }

    private fun setHeld(pause: SongBackingPause?) {
        _held.value = pause
        tellEngine()
    }

    private fun setSong(fileName: String?) {
        _song.value = fileName
        tellEngine()
    }

    private fun setTab(environment: Int?) {
        _tab.value = environment
        tellEngine()
    }

    /**
     * Says where this holder stands ([HeldPauseState]) at once with every change, so that the media session knows of a
     * pause before the engine's stop that makes it can be seen, and of a start from the press on, whatever its loop takes
     * to arrange: a held pause; a start (a resume, or a loop in the place of another, whose stop then ends no session),
     * until its first bar is heard or it ends unheard; a song playing on a screen that turns an interruption into a pause;
     * else nothing.
     */
    private fun tellEngine() {
        if (changes == 0) metronome.setPauseState(pauseStateNow())
    }

    private fun pauseStateNow() = when {
            isCovered || isSongDrawnOn.value -> HeldPauseState.NONE
            _paused.value != null -> HeldPauseState.PAUSED
            _held.value != null || isStarting() -> HeldPauseState.STARTING
            _song.value != null && holdsPause && _tab.value == null -> HeldPauseState.KEPT
            else -> HeldPauseState.NONE
        }

    /** Stops what plays for the loop about to start in its place, told before the engine's stop can be seen, as a pause is. */
    private fun stopForAnother() {
        if (!player.isPlaying.value) return
        metronome.setPauseState(HeldPauseState.STARTING)
        player.stop()
    }

    /** Whether a backing pressed is yet to be heard, the one it was pressed in the place of already stopped. */
    private fun isStarting() = _song.value != null && player.isPlaying.value && player.heardBeat.value?.accompanimentBar == null

    /** How many changes are under way ([told]), which tell the engine once, when the outermost one ends. */
    private var changes = 0

    /**
     * Makes the changes of [block] as one, telling the engine where this holder stands only once they are made, so that
     * the media session never sees a state passed through on the way (a resume forgetting its pause before holding its
     * light): it follows on the main thread, which an immediate dispatch would let it see one.
     */
    private inline fun <T> told(block: () -> T): T {
        changes++
        try {
            return block()
        } finally {
            changes--
            tellEngine()
        }
    }

    /**
     * Answers the media session's presses for as long as the screen holding pauses calls it: Play plays the held pause
     * again with [resume] (the screen's own play, by the paused song's file name), Pause pauses a backing still starting
     * (a first start or a resume), which the engine has nothing yet to pause for, and Stop forgets the pause as the
     * screen's own Stop does ([stop]), ending a backing still starting. A press with nothing to act on does nothing.
     */
    suspend fun answerSessionRequests(resume: (fileName: String) -> Unit): Nothing = metronome.sessionRequests.collect { request ->
        when (request) {
            SessionRequest.PLAY -> {
                if (isCovered || isSongDrawnOn.value) return@collect println("Song backing: the media session's Play came under the export screen, the tuner, or a drawing")
                val pause = _paused.value ?: return@collect println("Song backing: the media session's Play found no pause")
                println("Song backing resumed from the media session")
                resume(pause.fileName)
            }
            SessionRequest.PAUSE -> {
                if (_paused.value != null) return@collect
                val fileName = _song.value ?: return@collect
                println("Song backing: the media session paused a backing still starting")
                // As the screen's own Pause, but where the screen keeps no pause, as a media Pause of one playing does.
                if (holdsPause) pause(fileName) else stop(fileName)
            }
            SessionRequest.STOP -> {
                // The engine is stopped by the session itself; what is left is the pause, and a backing still starting.
                val fileName = _held.value?.fileName ?: _song.value ?: return@collect
                println("Song backing: the media session stopped it")
                stop(fileName)
            }
        }
    }

    /**
     * Stops the backing of the song [fileName], forgetting its pause and the light held for it; nothing where another
     * plays. A paused song is stopped too (song details' stop button), its next play starting from its first bar.
     */
    fun stop(fileName: String) {
        told {
            if (_held.value?.fileName == fileName) {
                if (_song.value != fileName) println("Song backing stopped while paused")
                forgetHeldPause()
            }
            if (_song.value != fileName) return
            println("Song backing stopped")
            stop()
        }
    }

    /**
     * Hands the playing backing of [fileName] its new [text] or [playback], heard from the next beat; nothing where another
     * plays. A new text forgets the song's pause, whose bar may no longer be where it was; a new playback keeps it.
     */
    fun update(fileName: String, text: String, playback: SongPlayback, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()) {
        told {
            if (_held.value?.let { it.fileName == fileName && it.text != text } == true) forgetHeldPause()
            if (_song.value != fileName || !player.isPlaying.value) return
            playedText = text
            player.update(sourceOf(text, playback, tabs, tunes).copy(onlyTab = _tab.value))
        }
    }

    /** Stops a song's backing, and forgets its pause, unless it is [fileName]'s: the page turned to another song of the setlist. */
    fun stopUnless(fileName: String?) {
        told {
            if (_held.value?.fileName.let { it != null && it != fileName }) forgetHeldPause()
            val playing = _song.value ?: return
            if (playing != fileName) {
                println("Song backing stopped: another song shown")
                stop()
            }
        }
    }

    private fun SongBackingSection.named() = when {
        tabs.isNotEmpty() -> "tab ${tabs.first()}"
        sung != null -> "sung section $sung"
        else -> "grid ${environments.firstOrNull()}"
    }

    /** How many of a tab's bars as written its columns read and how many they do not: never what it plays. */
    private fun PlayableTab.barCounts() = writtenBars.count { it.isReadable }.let { readable -> "$readable readable bars, ${writtenBars.size - readable} unreadable" }

    private fun stop() {
        told {
            setSong(null)
            _pending.value = null
            setTab(null)
            player.stop()
        }
    }

    /**
     * Lets go of the song and the section pressed however the player stops, and of the light held through a resume's
     * count-in that the player ended (a pause keeps its own, being set before the player stops).
     */
    private fun startFollowingPlayer(scope: CoroutineScope) = scope.launch {
        player.isPlaying.collect { isPlaying ->
            if (!isPlaying) told {
                // Read in the same step that sees the end, before the song is let go of.
                player.interruption?.let(::pauseInterrupted)
                setSong(null)
                _pending.value = null
                setTab(null)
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
            told { setHeld(null) }
            val bars = player.loop.value?.accompaniment?.bars ?: return@collect
            if (_pending.value?.section?.firstBar?.mod(bars) == bar) _pending.value = null
        }
    }

    init {
        startFollowingPlayer(scope)
        startFollowingBars(scope)
        scope.launch { isSongDrawnOn.collect { tellEngine() } }
        // A pause goes with its view model, and with it the media session that offers to play it again.
        scope.launch {
            try {
                awaitCancellation()
            } finally {
                metronome.setPauseState(HeldPauseState.NONE)
            }
        }
    }

    companion object {

        /**
         * The engine's stops that pause a song rather than end it: nothing broke, and the place is worth keeping, a Pause
         * pressed on headphones, the lock screen, or the notification included.
         */
        private val PAUSING_REASONS = setOf(MetronomeStopReason.AUDIO_INTERRUPTED, MetronomeStopReason.OUTPUT_DISCONNECTED, MetronomeStopReason.PAUSED_REMOTELY)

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
