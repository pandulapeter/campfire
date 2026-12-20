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
}
