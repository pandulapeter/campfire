/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.phrase

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.scales.SCALE_NOTE_LEAD_MILLIS
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhrasePlayerTest {

    private val metronome = PhraseMetronome()

    @Test
    fun `a scale is played with its circle’s lead and shows its first degree at once`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleScale(listOf(60, 62, 64))
        assertEquals(listOf(60, 62, 64), metronome.played.single().map { it.hit.notes.single() })
        assertEquals(SCALE_NOTE_LEAD_MILLIS, metronome.cueLeads.single())
        assertEquals(0, player.playingScaleNote.value)
        assertEquals(440, metronome.referencePitches.single())
    }

    @Test
    fun `the circle follows the note cued and the scale ends once it has rung out`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleScale(listOf(60, 62, 64))
        metronome.phrase.value = PhrasePlayback.Playing(cuedHit = 2)
        assertEquals(2, player.playingScaleNote.value)
        metronome.phrase.value = PhrasePlayback.Stopped()
        assertNull(player.playingScaleNote.value)
    }

    @Test
    fun `a second press stops what plays`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleChord(listOf(48, 52, 55))
        assertTrue(player.isChordPlaying.value)
        player.toggleChord(listOf(48, 52, 55))
        assertFalse(player.isChordPlaying.value)
        assertEquals(1, metronome.stops)
    }

    @Test
    fun `a chord started over a scale takes its place`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleScale(listOf(60, 62, 64))
        player.toggleChord(listOf(48, 52, 55))
        assertNull(player.playingScaleNote.value)
        assertTrue(player.isChordPlaying.value)
        assertEquals(2, metronome.played.size)
    }

    @Test
    fun `a refused phrase puts the button back`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleChord(listOf(48, 52, 55))
        metronome.phrase.value = PhrasePlayback.Stopped(MetronomeStopReason.AUDIO_REFUSED)
        assertFalse(player.isChordPlaying.value)
    }

    @Test
    fun `the end of the phrase before is not taken for the end of the one asked for`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleChord(listOf(48, 52, 55))
        metronome.phrase.value = PhrasePlayback.Stopped()
        assertTrue(player.isChordPlaying.value)
        metronome.phrase.value = PhrasePlayback.Playing()
        metronome.phrase.value = PhrasePlayback.Stopped()
        assertFalse(player.isChordPlaying.value)
    }

    @Test
    fun `the tuner’s reference pitch is the phrase’s`() = runTest(UnconfinedTestDispatcher()) {
        val preferences = testPreferences()
        val player = player(preferences.copy(tunerSettings = preferences.tunerSettings.copy(referencePitch = 432)))
        player.toggleChord(listOf(48))
        assertEquals(432, metronome.referencePitches.single())
    }

    private fun TestScope.player(preferences: UserPreferences? = null) = PhrasePlayer(
        scope = backgroundScope,
        metronome = metronome,
        userPreferences = MutableStateFlow(preferences),
    )

    /** Records what is played and stopped; the test sets the phrase's state as the engine would. */
    private class PhraseMetronome : Metronome {
        val played = mutableListOf<List<PhraseHit>>()
        val cueLeads = mutableListOf<Int>()
        val referencePitches = mutableListOf<Int>()
        var stops = 0
        override val phrase = MutableStateFlow<PhrasePlayback>(PhrasePlayback.Stopped())
        override val playback = MutableStateFlow<MetronomePlayback>(MetronomePlayback.Stopped())
        override val beats = MutableSharedFlow<MetronomeBeat>()
        override fun play(hits: List<PhraseHit>, referencePitch: Int, cueLeadMillis: Int) {
            played += hits
            cueLeads += cueLeadMillis
            referencePitches += referencePitch
        }
        override fun stopPhrase() {
            stops++
        }
        override fun start(pattern: MetronomePattern) = Unit
        override fun update(pattern: MetronomePattern, fromNextBar: Boolean) = Unit
        override fun preview(sound: MetronomeSound, level: BeatLevel) = Unit
        override fun stop() = Unit
        override fun setStartable(isStartable: Boolean) = Unit
    }
}
