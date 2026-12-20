/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MediaSessionStateTest {

    private val playing = MetronomePlayback.Playing(MetronomePattern(bpm = 100))
    private val paused = MetronomePlayback.Stopped(MetronomeStopReason.PAUSED_REMOTELY)
    private val stopped = MetronomePlayback.Stopped()

    @Test
    fun `a click heard is playing whatever the holder says`() {
        HeldPauseState.entries.forEach { assertEquals(MediaSessionState.PLAYING, mediaSessionStateOf(playing, it)) }
    }

    @Test
    fun `a resume is playing from the press before the engine plays it`() {
        assertEquals(MediaSessionState.PLAYING, mediaSessionStateOf(paused, HeldPauseState.RESUMING))
    }

    @Test
    fun `a held pause is paused`() {
        assertEquals(MediaSessionState.PAUSED, mediaSessionStateOf(paused, HeldPauseState.PAUSED))
        assertEquals(MediaSessionState.PAUSED, mediaSessionStateOf(stopped, HeldPauseState.PAUSED))
    }

    @Test
    fun `a stop of a backing that keeps its pause is waited on whatever its reason`() {
        assertEquals(MediaSessionState.WAITING, mediaSessionStateOf(paused, HeldPauseState.KEPT))
        assertEquals(MediaSessionState.WAITING, mediaSessionStateOf(stopped, HeldPauseState.KEPT))
    }

    @Test
    fun `a stop with no pause held ends the session at once even for a plain click paused`() {
        assertEquals(MediaSessionState.ENDED, mediaSessionStateOf(paused, HeldPauseState.NONE))
        assertEquals(MediaSessionState.ENDED, mediaSessionStateOf(stopped, HeldPauseState.NONE))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the session follows changes of what it shows and every end but not a mix changed while playing`() = runTest(UnconfinedTestDispatcher()) {
        val playback = MutableStateFlow<MetronomePlayback>(stopped)
        val pause = MutableStateFlow(HeldPauseState.NONE)
        val states = mutableListOf<MediaSessionState>()
        val job = launch { mediaSessionStates(playback, pause).collect(states::add) }
        playback.value = playing
        // A fader dragged: the engine hands over a new playing state for every step.
        playback.value = MetronomePlayback.Playing(MetronomePattern(bpm = 101))
        playback.value = MetronomePlayback.Playing(MetronomePattern(bpm = 102))
        pause.value = HeldPauseState.PAUSED
        playback.value = paused
        pause.value = HeldPauseState.NONE
        playback.value = stopped
        job.cancel()
        assertEquals(
            listOf(
                MediaSessionState.ENDED,
                MediaSessionState.PLAYING,
                MediaSessionState.PAUSED,
                MediaSessionState.ENDED,
                MediaSessionState.ENDED,
            ),
            states,
        )
    }
}
