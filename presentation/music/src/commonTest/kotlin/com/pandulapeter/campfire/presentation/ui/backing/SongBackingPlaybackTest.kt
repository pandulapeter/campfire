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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.SessionRequest
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStates
import com.pandulapeter.campfire.metronome.api.pauseFromSession
import com.pandulapeter.campfire.metronome.api.playFromSession
import com.pandulapeter.campfire.metronome.api.stopFromSession
import com.pandulapeter.campfire.presentation.ui.metronome.ClickDecisions
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class SongBackingPlaybackTest {

    private val metronome = RecordingMetronome()
    private val isSongDrawnOn = MutableStateFlow(false)
    private val playback = SongPlayback(
        transposition = 0,
        capo = EffectiveCapo(fret = 0, songFret = 0),
        tempo = EffectiveTempo(bpm = 90, source = EffectiveTempo.Source.DEFAULT, songBpm = 90),
    )
    private val text = listOf(
        "{title: Invented}",
        "{x_campfire_style: Test}",
        "{x_campfire_start_of_style: label=\"Test\" time=\"4/4\"}",
        "{x_campfire_track: bass: R . 5 .}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: Verse}",
        "| C . . . | G . . . |",
        "{end_of_grid}",
        "{start_of_grid: Chorus}",
        "| F . . . | C . . . |",
        "{end_of_grid}",
    ).joinToString("\n")
    private val verse = SongBackingSection(environments = listOf(0), firstBar = 0)
    private val chorus = SongBackingSection(environments = listOf(1), firstBar = 2)

    @Test
    fun `a section played from silence starts the song’s backing at its first bar`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        assertEquals("song.cho", songBacking.song.value)
        assertEquals(2, metronome.starts.single().accompaniment?.startBar)
        assertEquals(chorus, songBacking.pending.value?.section)
    }

    @Test
    fun `a section played while the song plays moves it there at the next bar line`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        val (moved, fromNextBar) = metronome.updates.last()
        assertTrue(fromNextBar)
        assertEquals(2, moved.accompaniment?.startBar)
        assertEquals(1, metronome.starts.size)
    }

    @Test
    fun `the section pressed is pending until its first bar is heard`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.beats.emit(beat(bar = null))
        assertEquals(chorus, songBacking.pending.value?.section)
        metronome.beats.emit(beat(bar = 2))
        assertNull(songBacking.pending.value)
    }

    @Test
    fun `stopping lets go of the song and the section pressed`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        songBacking.stop("other.cho")
        assertEquals("song.cho", songBacking.song.value)
        songBacking.stop("song.cho")
        assertNull(songBacking.song.value)
        assertNull(songBacking.pending.value)
        assertEquals(1, metronome.stops)
    }

    @Test
    fun `a sung section plays from its first bar and is pending until it is heard`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val sung = SongBackingSection(environments = emptyList(), firstBar = 4, sung = 0)
        songBacking.play("song.cho", "$text\n\n{x_campfire_over: Verse}\n[C]Words", playback, tabs = null, sung)
        assertEquals(4, metronome.starts.single().accompaniment?.startBar)
        assertEquals(6, metronome.starts.single().accompaniment?.bars)
        metronome.beats.emit(beat(bar = 4))
        assertNull(songBacking.pending.value)
    }

    @Test
    fun `a song’s backing is played once and its end lets go of the song and the section pressed`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        assertEquals(true, metronome.starts.single().accompaniment?.isPlayedOnce)
        metronome.endAccompaniment(isClickSounding = false)
        assertNull(songBacking.song.value)
        assertNull(songBacking.pending.value)
        assertEquals(0, metronome.stops)
        // Ended, a section pressed starts the song again from silence rather than moving a loop that no longer plays.
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        assertEquals(2, metronome.starts.size)
    }

    @Test
    fun `a song’s backing ending under clicks of its own leaves them at the song’s own click`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        metronome.start(MetronomePattern(bpm = 100))
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.endAccompaniment(isClickSounding = true)
        assertNull(songBacking.song.value)
        assertEquals(MetronomePattern(bpm = 100), metronome.pattern)
        assertEquals(0, metronome.stops)
    }

    @Test
    fun `a song’s backing plays every track whatever the groovebox muted in its style`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.updateTrackMix { with("Test") { withTrack(0) { copy(isMuted = true) } } }
        songBacking(player).play("song.cho", text, playback, tabs = null, chorus)
        assertTrue(metronome.starts.single().accompaniment!!.tracks.all { it.level > 0f })
    }

    @Test
    fun `a pause stops the song and plays it again from the start of the bar heard after the count-in`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        metronome.beats.emit(beat(bar = 0))
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        assertNull(songBacking.song.value)
        assertEquals(SongBackingPause(fileName = "song.cho", bar = 3, text = text), songBacking.paused.value)
        assertEquals(1, metronome.stops)
        songBacking.playOrResume("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        val (first, resumed) = metronome.starts
        assertEquals(3, resumed.accompaniment?.startBar)
        assertEquals(first.accompaniment?.countInBars, resumed.accompaniment?.countInBars)
        assertNull(songBacking.paused.value)
    }

    @Test
    fun `a pause during the count-in plays again from the bar it was started at`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.beats.emit(beat(bar = null))
        songBacking.pause("song.cho")
        assertEquals(2, songBacking.paused.value?.bar)
    }

    @Test
    fun `a pause with no section pressed while playing resumes at the bar heard whatever bar the start named`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        metronome.beats.emit(beat(bar = 2))
        songBacking.pause("song.cho")
        assertEquals(2, songBacking.paused.value?.bar)
    }

    @Test
    fun `a pause right after a section is pressed plays again from that section rather than the bar still heard`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        metronome.beats.emit(beat(bar = 1))
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        songBacking.pause("song.cho")
        assertEquals(2, songBacking.paused.value?.bar)
    }

    @Test
    fun `nothing is paused where another song plays and nothing resumes without a pause`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        songBacking.pause("other.cho")
        assertEquals("song.cho", songBacking.song.value)
        assertNull(songBacking.paused.value)
        songBacking.stop("song.cho")
        songBacking.playOrResume("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        assertEquals(0, metronome.starts.last().accompaniment?.startBar)
    }

    @Test
    fun `a pause is forgotten by another song shown or a stop or a section played or a new text or the screen left`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val forgets = listOf<() -> Unit>(
            { songBacking.stopUnless("other.cho") },
            { songBacking.stop("song.cho") },
            { songBacking.play("song.cho", text, playback, tabs = null, chorus) },
            { songBacking.update("song.cho", "$text\n", playback, tabs = null) },
            { songBacking.forgetPause() },
        )
        forgets.forEach { forget ->
            songBacking.play("song.cho", text, playback, tabs = null, chorus)
            metronome.beats.emit(beat(bar = 2))
            songBacking.pause("song.cho")
            forget()
            assertNull(songBacking.paused.value)
            songBacking.stop("song.cho")
        }
    }

    @Test
    fun `a pause outlives the same song shown and a new tempo or key`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.beats.emit(beat(bar = 2))
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.stopUnless("song.cho")
        songBacking.update("song.cho", text, playback.copy(transposition = 2), tabs = null)
        assertEquals(3, songBacking.paused.value?.bar)
    }

    @Test
    fun `a pause holds the page’s light at the bar it comes in at until that bar is heard again`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        metronome.beats.emit(beat(bar = 0))
        metronome.beats.emit(beat(bar = 3))
        assertNull(songBacking.held.value)
        songBacking.pause("song.cho")
        val pause = SongBackingPause(fileName = "song.cho", bar = 3, text = text)
        assertEquals(pause, songBacking.held.value)
        songBacking.playOrResume("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        metronome.beats.emit(beat(bar = null))
        assertEquals(pause, songBacking.held.value, "The light was not held through the resume’s count-in.")
        metronome.beats.emit(beat(bar = 3))
        assertNull(songBacking.held.value)
    }

    @Test
    fun `a stop of a paused song forgets the pause and its light and plays from the start next`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.stop("song.cho")
        assertNull(songBacking.paused.value)
        assertNull(songBacking.held.value)
        songBacking.playOrResume("song.cho", text, playback, tabs = null, SongBackingSection(environments = listOf(0), firstBar = 0))
        assertEquals(0, metronome.starts.last().accompaniment?.startBar)
    }

    @Test
    fun `a stop during a resume’s count-in forgets the light held`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.playOrResume("song.cho", text, playback, tabs = null, chorus)
        songBacking.stop("song.cho")
        assertNull(songBacking.held.value)
        assertNull(songBacking.song.value)
    }

    @Test
    fun `every way of forgetting a pause forgets the light held for it`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val forgets = listOf<() -> Unit>(
            { songBacking.stopUnless("other.cho") },
            { songBacking.stop("song.cho") },
            { songBacking.play("song.cho", text, playback, tabs = null, chorus) },
            { songBacking.update("song.cho", "$text\n", playback, tabs = null) },
            { songBacking.forgetPause() },
        )
        forgets.forEach { forget ->
            songBacking.play("song.cho", text, playback, tabs = null, chorus)
            metronome.beats.emit(beat(bar = 2))
            songBacking.pause("song.cho")
            forget()
            assertNull(songBacking.held.value)
            songBacking.stop("song.cho")
        }
    }

    @Test
    fun `the light held outlives the same song shown and a new tempo or key`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.beats.emit(beat(bar = 2))
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.stopUnless("song.cho")
        songBacking.update("song.cho", text, playback.copy(transposition = 2), tabs = null)
        assertEquals(3, songBacking.held.value?.bar)
    }

    @Test
    fun `a call stopping the engine pauses the song at the bar heard`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 0))
        metronome.beats.emit(beat(bar = 3))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        val pause = SongBackingPause(fileName = "song.cho", bar = 3, text = text)
        assertNull(songBacking.song.value)
        assertEquals(pause, songBacking.paused.value)
        assertEquals(pause, songBacking.held.value)
        assertEquals(1, metronome.starts.size, "Something started again by itself.")
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        assertEquals(3, metronome.starts.last().accompaniment?.startBar)
    }

    @Test
    fun `an interruption ending the song after its screen is left holds no pause`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        songBacking.forgetPause()
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertNull(songBacking.paused.value)
        assertNull(songBacking.held.value)
    }

    @Test
    fun `a new text during a resume’s count-in still lets a call pause the song`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        songBacking.update("song.cho", "$text\n", playback, tabs = null)
        metronome.beats.emit(beat(bar = 4))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertEquals(4, songBacking.paused.value?.bar)
    }

    @Test
    fun `the output going away pauses the song as a call does`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 0))
        metronome.beats.emit(beat(bar = 3))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.OUTPUT_DISCONNECTED)
        assertEquals(SongBackingPause(fileName = "song.cho", bar = 3, text = text), songBacking.paused.value)
        assertEquals(1, metronome.starts.size, "Something started again by itself.")
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        assertEquals(3, metronome.starts.last().accompaniment?.startBar)
    }

    @Test
    fun `an interruption during the count-in pauses at the bar the song was started at`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, chorus, holdsPause = true)
        metronome.beats.emit(beat(bar = null))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertEquals(2, songBacking.paused.value?.bar)
    }

    @Test
    fun `an interruption during a section’s move pauses at that section`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 0))
        songBacking.play("song.cho", text, playback, tabs = null, chorus, holdsPause = true)
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertEquals(chorus.firstBar, songBacking.paused.value?.bar)
        assertEquals(1, metronome.starts.size, "Something started again by itself.")
    }

    @Test
    fun `a pause from the media session pauses the song at the bar heard`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        metronome.pause()
        assertNull(songBacking.song.value)
        assertEquals(SongBackingPause(fileName = "song.cho", bar = 3, text = text), songBacking.paused.value)
        assertEquals(1, metronome.starts.size, "Something started again by itself.")
    }

    @Test
    fun `a failed output or an asked stop ends the song with no pause`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.OUTPUT_FAILED)
        assertNull(songBacking.song.value)
        assertNull(songBacking.paused.value)
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        metronome.stop()
        assertNull(songBacking.song.value)
        assertNull(songBacking.paused.value)
    }

    @Test
    fun `an interruption of a tab looping alone stops it with no pause`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val tabSong = "$text\n\n$TAB"
        songBacking.playTab("song.cho", tabSong, playback, guitar, ChordProTabPlayback.tabsOf(ChordProParser.parse(tabSong), guitar).single())
        assertEquals(1, metronome.starts.size)
        metronome.beats.emit(beat(bar = 0))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertNull(songBacking.paused.value)
        assertNull(songBacking.tab.value)
    }

    @Test
    fun `an interruption of a song played where no pause is held ends it with none`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = false)
        metronome.beats.emit(beat(bar = 3))
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertNull(songBacking.song.value)
        assertNull(songBacking.paused.value)
        assertNull(songBacking.held.value)
    }

    @Test
    fun `a resume refused keeps the pause it was resuming`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        metronome.refusal = MetronomeStopReason.AUDIO_REFUSED
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        assertEquals(2, metronome.starts.size)
        assertEquals(3, songBacking.paused.value?.bar)
        assertEquals(3, songBacking.held.value?.bar)
        metronome.refusal = null
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        assertEquals(3, metronome.starts.last().accompaniment?.startBar)
    }

    @Test
    fun `a first play refused keeps no pause`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        metronome.refusal = MetronomeStopReason.AUDIO_REFUSED
        songBacking.play("song.cho", text, playback, tabs = null, chorus, holdsPause = true)
        assertEquals(1, metronome.starts.size)
        assertNull(songBacking.song.value)
        assertNull(songBacking.paused.value)
    }

    @Test
    fun `a pause is offered to the media session until it is forgotten`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        suspend fun pauseAtBar3() {
            songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
            metronome.beats.emit(beat(bar = 3))
            songBacking.pause("song.cho")
        }
        assertEquals(HeldPauseState.NONE, pauseState)
        pauseAtBar3()
        assertEquals(HeldPauseState.PAUSED, pauseState)
        songBacking.stop("song.cho")
        assertEquals(HeldPauseState.NONE, pauseState, "A stop leaves the pause offered.")
        pauseAtBar3()
        songBacking.forgetPause()
        assertEquals(HeldPauseState.NONE, pauseState, "The screen left leaves the pause offered.")
        pauseAtBar3()
        songBacking.stopUnless("other.cho")
        assertEquals(HeldPauseState.NONE, pauseState, "Another song shown leaves the pause offered.")
    }

    @Test
    fun `a backing playing where its screen keeps a pause says so for a stop of the engine to be waited on`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse)
        metronome.beats.emit(beat(bar = 0))
        assertEquals(HeldPauseState.NONE, pauseState, "The editor's backing keeps no pause.")
        songBacking.stop("song.cho")
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        assertEquals(HeldPauseState.KEPT, pauseState)
        metronome.stop()
        assertEquals(HeldPauseState.NONE, pauseState, "A stop that pauses nothing leaves it waited on.")
    }

    @Test
    fun `a pause stays offered through its resume until the bar it comes in at is heard`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        arranging.scheduler.runCurrent()
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        // The resume arranges its loop for as long as it takes, the engine still stopped all the while.
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        assertEquals(HeldPauseState.STARTING, pauseState, "A resume still arranging leaves the session to end.")
        arranging.scheduler.runCurrent()
        assertEquals(HeldPauseState.STARTING, pauseState, "A resume counting in leaves the session to end.")
        metronome.beats.emit(beat(bar = 3))
        assertEquals(HeldPauseState.KEPT, pauseState)
    }

    @Test
    fun `a loop played in the place of another never ends the media session`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        val withTab = "$text\n$TAB"
        val tab = ChordProTabPlayback.tabsOf(ChordProParser.parse(withTab), guitar).single()
        val states = mutableListOf<MediaSessionState>()
        backgroundScope.launch { mediaSessionStates(metronome.playback, metronome.pauseState).collect { states += it } }
        states.clear()
        songBacking.play("song.cho", withTab, playback, tabs = guitar, verse, holdsPause = true)
        // A tab over the song, the tab over itself, and the song over the tab, each heard before the next is pressed.
        listOf<() -> Unit>(
            { songBacking.playTab("song.cho", withTab, playback, guitar, tab) },
            { songBacking.playTab("song.cho", withTab, playback, guitar, tab) },
            { songBacking.play("song.cho", withTab, playback, tabs = guitar, verse, holdsPause = true) },
        ).forEach { press ->
            arranging.scheduler.runCurrent()
            metronome.beats.emit(beat(bar = 0))
            press()
        }
        arranging.scheduler.runCurrent()
        assertEquals(4, metronome.starts.size)
        assertEquals(listOf(MediaSessionState.PLAYING), states)
        songBacking.stop("song.cho")
        assertEquals(MediaSessionState.ENDED, states.last())
    }

    @Test
    fun `a resume that ends unheard offers nothing`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        arranging.scheduler.runCurrent()
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.playOrResume("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        songBacking.stop("song.cho")
        assertEquals(HeldPauseState.NONE, pauseState)
    }

    @Test
    fun `a pause from the media session is offered before anything else can see the engine stopped`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        metronome.pause()
        assertEquals(HeldPauseState.PAUSED, pauseState)
        assertEquals(3, songBacking.paused.value?.bar)
    }

    @Test
    fun `the media session’s Play resumes the held pause through the screen and nothing without one`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val resumed = mutableListOf<String>()
        backgroundScope.launch { songBacking.answerSessionRequests { resumed += it } }
        metronome.request(SessionRequest.PLAY)
        assertEquals(emptyList(), resumed)
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        metronome.pause()
        metronome.request(SessionRequest.PLAY)
        assertEquals(listOf("song.cho"), resumed)
    }

    @Test
    fun `a Pause from the media session while a resume is still starting holds its pause again`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        backgroundScope.launch {
            songBacking.answerSessionRequests { songBacking.playOrResume(it, text, playback, tabs = null, verse, holdsPause = true) }
        }
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        arranging.scheduler.runCurrent()
        metronome.beats.emit(beat(bar = 3))
        metronome.pauseFromSession()
        metronome.playFromSession()
        assertEquals(HeldPauseState.STARTING, pauseState)
        metronome.pauseFromSession()
        assertEquals(HeldPauseState.PAUSED, pauseState)
        assertEquals(3, songBacking.paused.value?.bar)
        arranging.scheduler.runCurrent()
        assertEquals(1, metronome.starts.size, "The resume paused started anyway.")
    }

    @Test
    fun `a pause is offered to nothing outside while the sound is covered and again once it is not`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val resumed = mutableListOf<String>()
        backgroundScope.launch { songBacking.answerSessionRequests { resumed += it } }
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        songBacking.setCovered(true)
        assertEquals(HeldPauseState.NONE, pauseState)
        metronome.request(SessionRequest.PLAY)
        assertEquals(emptyList(), resumed, "The media session played the backing under the export screen or the tuner.")
        songBacking.setCovered(false)
        assertEquals(HeldPauseState.PAUSED, pauseState)
        assertEquals(3, songBacking.paused.value?.bar)
    }

    @Test
    fun `a pause is offered to nothing outside while the song is drawn on and again once it is not`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        val resumed = mutableListOf<String>()
        backgroundScope.launch { songBacking.answerSessionRequests { resumed += it } }
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        isSongDrawnOn.value = true
        songBacking.pause("song.cho")
        assertEquals(HeldPauseState.NONE, pauseState)
        metronome.request(SessionRequest.PLAY)
        assertEquals(emptyList(), resumed, "The media session played the backing under a drawing.")
        isSongDrawnOn.value = false
        assertEquals(HeldPauseState.PAUSED, pauseState)
        metronome.request(SessionRequest.PLAY)
        assertEquals(listOf("song.cho"), resumed)
    }

    @Test
    fun `a Stop from the media session forgets the pause as the app stop does`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        backgroundScope.launch { songBacking.answerSessionRequests {} }
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        metronome.pause()
        metronome.stopFromSession()
        assertNull(songBacking.paused.value)
        assertNull(songBacking.held.value)
        assertEquals(HeldPauseState.NONE, pauseState)
    }

    @Test
    fun `a Stop from the media session ends a resume still starting`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        backgroundScope.launch {
            songBacking.answerSessionRequests { songBacking.playOrResume(it, text, playback, tabs = null, verse, holdsPause = true) }
        }
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        arranging.scheduler.runCurrent()
        metronome.beats.emit(beat(bar = 3))
        metronome.pause()
        metronome.request(SessionRequest.PLAY)
        metronome.request(SessionRequest.STOP)
        arranging.scheduler.runCurrent()
        assertEquals(1, metronome.starts.size, "The resume stopped started anyway.")
        assertNull(songBacking.song.value)
        assertEquals(HeldPauseState.NONE, pauseState)
    }

    @Test
    fun `a Stop from the media session ends a first start still being arranged`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        backgroundScope.launch { songBacking.answerSessionRequests {} }
        songBacking.play("song.cho", text, playback, tabs = null, chorus, holdsPause = true)
        metronome.request(SessionRequest.STOP)
        arranging.scheduler.runCurrent()
        assertEquals(0, metronome.starts.size, "The backing stopped from the media session started anyway.")
        assertNull(songBacking.song.value)
        assertEquals(HeldPauseState.NONE, pauseState)
    }

    @Test
    fun `a Pause from the media session holds a first start still being arranged at its first bar`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        backgroundScope.launch { songBacking.answerSessionRequests {} }
        songBacking.play("song.cho", text, playback, tabs = null, chorus, holdsPause = true)
        metronome.request(SessionRequest.PAUSE)
        arranging.scheduler.runCurrent()
        assertEquals(0, metronome.starts.size, "The backing paused from the media session started anyway.")
        assertEquals(chorus.firstBar, songBacking.paused.value?.bar)
        assertEquals(HeldPauseState.PAUSED, pauseState)
    }

    @Test
    fun `a Pause from the media session stops a first start still being arranged where no pause is kept`() = runTest(UnconfinedTestDispatcher()) {
        val arranging = StandardTestDispatcher(testScheduler)
        val songBacking = songBacking(player(arrangingDispatcher = arranging))
        backgroundScope.launch { songBacking.answerSessionRequests {} }
        songBacking.play("song.cho", text, playback, tabs = null, chorus)
        metronome.request(SessionRequest.PAUSE)
        arranging.scheduler.runCurrent()
        assertEquals(0, metronome.starts.size)
        assertNull(songBacking.song.value)
        assertNull(songBacking.paused.value)
    }

    @Test
    fun `a pause held goes with its view model`() = runTest(UnconfinedTestDispatcher()) {
        val viewModelScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        val songBacking = SongBackingPlayback(scope = viewModelScope, player = player(), metronome = metronome, isSongDrawnOn = isSongDrawnOn)
        songBacking.play("song.cho", text, playback, tabs = null, verse, holdsPause = true)
        metronome.beats.emit(beat(bar = 3))
        songBacking.pause("song.cho")
        assertEquals(HeldPauseState.PAUSED, pauseState)
        viewModelScope.cancel()
        runCurrent()
        assertEquals(HeldPauseState.NONE, pauseState)
    }

    private val pauseState get() = metronome.pauseState.value

    private val guitar = TabPlayer(
        selectors = listOf("guitar"),
        tuning = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)),
        hidesTabs = false,
        assumedTuning = { _, _ -> null },
        stringName = { it.toString() },
        notation = ChordNotation.STANDARD,
    )

    private fun beat(bar: Int?) = MetronomeBeat(beatIndex = 0, barIndex = 0, level = BeatLevel.ACCENT, isSubdivision = false, accompanimentBar = bar)

    private fun TestScope.songBacking(player: BackingPlayer = player()) = SongBackingPlayback(scope = backgroundScope, player = player, metronome = metronome, isSongDrawnOn = isSongDrawnOn)

    private fun TestScope.player(arrangingDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler)) = BackingPlayer(
        scope = backgroundScope,
        metronome = metronome,
        clickDecisions = ClickDecisions(backgroundScope, metronome),
        userPreferences = MutableStateFlow(testPreferences()),
        mixer = MutableStateFlow(BackingMixer()),
        clickPattern = { MetronomePattern(bpm = 100) },
        isClickOfItsOwn = { true },
        beatLevelsOf = { it.defaultBeatLevels() },
        arrangingDispatcher = arrangingDispatcher,
        arrange = ::backingLoopOf,
        onNothingToPlay = {},
    )

    private companion object {
        /** A tab its file leaves out of the song's order, so that its chip loops it alone, its chord named over its staff. */
        val TAB = (
            listOf("{start_of_tab: Riff}", "{x_campfire_tab: play=\"false\"}", "  C", "e|-0-0-0-0-0-0-0-0-|") +
                listOf("B", "G", "D", "A", "E").map { "$it|-----------------|" } +
                "{end_of_tab}"
            ).joinToString("\n")
    }
}
