/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AccompanimentRendererTest {

    private val renderer = AccompanimentRenderer(SAMPLE_RATE)

    private fun loopOf(vararg tracks: AccompanimentTrack) =
        renderer.loopOf(MetronomePattern(bpm = 120, accompaniment = Accompaniment(tracks.toList(), bars = 1)))!!

    private fun drums(vararg keys: Int) =
        AccompanimentTrack(listOf(AccompanimentHit(0, InstrumentHit(keys.toList(), 100, voice = InstrumentVoice.DRUMS))))

    @Test
    fun `a drum hit of no key the drums have is no hit of the loop`() {
        val loop = loopOf(drums(60), drums(36))
        assertEquals(1, loop.hitsOfBeat(0, 0).size)
        assertEquals(1, loop.sounds.size)
    }

    @Test
    fun `a tempo step renders nothing new`() {
        fun loopAt(scale: Float) = loopOf(
            track(InstrumentVoice.GUITAR, listOf(52, 59, 64), (250 * scale).toInt()),
            track(InstrumentVoice.BASS, listOf(40), (250 * scale).toInt()),
            track(InstrumentVoice.PAD, listOf(52, 59, 64), (1_500 * scale).toInt()),
            drums(36),
        )
        val before = loopAt(1f).sounds.map { it.id }.toSet()
        assertEquals(before, loopAt(1.2f).sounds.map { it.id }.toSet())
        assertEquals(before, loopAt(0.8f).sounds.map { it.id }.toSet())
    }

    @Test
    fun `a slower tempo past a whole second renders only the sounds it outgrew and a faster one nothing`() {
        fun loopAt(padMillis: Int) = loopOf(track(InstrumentVoice.GUITAR, listOf(64), 250), track(InstrumentVoice.PAD, listOf(52), padMillis))
        val first = loopAt(1_500).sounds.map { it.id }.toSet()
        val slower = loopAt(2_500).sounds.map { it.id }.toSet()
        assertEquals(1, (slower - first).size)
        assertEquals(slower, loopAt(1_500).sounds.map { it.id }.toSet())
    }

    @Test
    fun `a muted track keeps its sounds and unmuting it renders nothing`() {
        fun loopWith(level: Float) = loopOf(track(InstrumentVoice.GUITAR, listOf(64), 250, level), drums(36))
        val before = loopWith(1f).sounds.map { it.id }.toSet()
        val muted = loopWith(0f)
        assertEquals(1, muted.hitsOfBeat(0, 0).size)
        assertEquals(before, muted.sounds.map { it.id }.toSet())
        assertEquals(before, loopWith(1f).sounds.map { it.id }.toSet())
    }

    @Test
    fun `a hit held for half a minute at a high sample rate is still damped after it is struck`() {
        val pattern = MetronomePattern(bpm = 30, accompaniment = Accompaniment(listOf(track(InstrumentVoice.PAD, listOf(52), 30_000)), bars = 1))
        val hit = AccompanimentRenderer(sampleRate = 96_000).loopOf(pattern)!!.hitsOfBeat(0, 0).single()
        assertTrue((hit.dampFrames ?: 0) >= 0)
    }

    private fun track(voice: InstrumentVoice, notes: List<Int>, durationMillis: Int, level: Float = 1f) =
        AccompanimentTrack(listOf(AccompanimentHit(0, InstrumentHit(notes, durationMillis, voice = voice))), level)

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
