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

import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongBackingPlaybackTest {

    private val metronome = RecordingMetronome()
    private val playback = SongPlayback(
        transposition = 0,
        capo = EffectiveCapo(fret = 0, songFret = 0),
        tempo = EffectiveTempo(bpm = 90, source = EffectiveTempo.Source.DEFAULT, songBpm = 90),
    )
    private val text = listOf(
        "{title: Invented}",
        "{x_campfire_groove: Test}",
        "{x_campfire_start_of_groove: label=\"Test\" time=\"4/4\"}",
        "{x_campfire_track: bass: R . 5 .}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid: Verse}",
        "| C . . . | G . . . |",
        "{end_of_grid}",
        "{start_of_grid: Chorus}",
        "| F . . . | C . . . |",
        "{end_of_grid}",
    ).joinToString("\n")
    private val chorus = SongBackingSection(environments = listOf(1), firstBar = 2)

    @Test
    fun `a section played from silence starts the song’s backing at its first bar`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, chorus)
        assertEquals("song.cho", songBacking.song.value)
        assertEquals(2, metronome.starts.single().accompaniment?.startBar)
        assertEquals(chorus, songBacking.pending.value)
    }

    @Test
    fun `a section played while the song plays moves it there at the next bar line`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, SongBackingSection(environments = listOf(0), firstBar = 0))
        songBacking.play("song.cho", text, playback, chorus)
        val (moved, fromNextBar) = metronome.updates.last()
        assertTrue(fromNextBar)
        assertEquals(2, moved.accompaniment?.startBar)
        assertEquals(1, metronome.starts.size)
    }

    @Test
    fun `the section pressed is pending until its first bar is heard`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, chorus)
        metronome.beats.emit(beat(bar = null))
        assertEquals(chorus, songBacking.pending.value)
        metronome.beats.emit(beat(bar = 2))
        assertNull(songBacking.pending.value)
    }

    @Test
    fun `stopping lets go of the song and the section pressed`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, chorus)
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
        songBacking.play("song.cho", "$text\n\n{x_campfire_over: Verse}\n[C]Words", playback, sung)
        assertEquals(4, metronome.starts.single().accompaniment?.startBar)
        assertEquals(6, metronome.starts.single().accompaniment?.bars)
        metronome.beats.emit(beat(bar = 4))
        assertNull(songBacking.pending.value)
    }

    @Test
    fun `a song’s backing is played once and its end lets go of the song and the section pressed`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        songBacking.play("song.cho", text, playback, chorus)
        assertEquals(true, metronome.starts.single().accompaniment?.isPlayedOnce)
        metronome.endAccompaniment(isClickSounding = false)
        assertNull(songBacking.song.value)
        assertNull(songBacking.pending.value)
        assertEquals(0, metronome.stops)
        // Ended, a section pressed starts the song again from silence rather than moving a loop that no longer plays.
        songBacking.play("song.cho", text, playback, chorus)
        assertEquals(2, metronome.starts.size)
    }

    @Test
    fun `a song’s backing ending under clicks of its own leaves them at the song’s own click`() = runTest(UnconfinedTestDispatcher()) {
        val songBacking = songBacking()
        metronome.start(MetronomePattern(bpm = 100))
        songBacking.play("song.cho", text, playback, chorus)
        metronome.endAccompaniment(isClickSounding = true)
        assertNull(songBacking.song.value)
        assertEquals(MetronomePattern(bpm = 100), metronome.pattern)
        assertEquals(0, metronome.stops)
    }

    @Test
    fun `a song’s backing plays every track whatever the groovebox muted in its groove`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.updateTrackMix { with("Test") { withTrack(0) { copy(isMuted = true) } } }
        songBacking(player).play("song.cho", text, playback, chorus)
        assertTrue(metronome.starts.single().accompaniment!!.tracks.all { it.level > 0f })
    }

    private fun beat(bar: Int?) = MetronomeBeat(beatIndex = 0, barIndex = 0, level = BeatLevel.ACCENT, isSubdivision = false, accompanimentBar = bar)

    @Test
    fun `handing the song’s backing over lets go of the song and keeps it playing`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        val songBacking = songBacking(player)
        assertFalse(songBacking.handOver("song.cho"))
        songBacking.play("song.cho", text, playback, chorus)
        assertFalse(songBacking.handOver("other.cho"))
        assertEquals("song.cho", songBacking.song.value)
        assertTrue(songBacking.handOver("song.cho"))
        assertNull(songBacking.song.value)
        assertNull(songBacking.pending.value)
        assertTrue(player.isPlaying.value)
        assertEquals(0, metronome.stops)
        assertTrue(metronome.playback.value is MetronomePlayback.Playing)
    }

    @Test
    fun `a song’s backing still being arranged is not handed over`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(arrangingDispatcher = StandardTestDispatcher(testScheduler))
        val songBacking = songBacking(player)
        songBacking.play("song.cho", text, playback, chorus)
        assertFalse(songBacking.handOver("song.cho"))
        assertEquals("song.cho", songBacking.song.value)
    }

    private fun TestScope.songBacking(player: BackingPlayer = player()) = SongBackingPlayback(scope = backgroundScope, player = player)

    private fun TestScope.player(arrangingDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler)) = BackingPlayer(
        scope = backgroundScope,
        metronome = metronome,
        userPreferences = MutableStateFlow(testPreferences()),
        mixer = MutableStateFlow(BackingMixer()),
        clickPattern = { MetronomePattern(bpm = 100) },
        isClickOfItsOwn = { true },
        beatLevelsOf = { it.defaultBeatLevels() },
        arrangingDispatcher = arrangingDispatcher,
        arrange = ::backingLoopOf,
        onNothingToPlay = {},
    )
}
