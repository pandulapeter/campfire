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
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

class ClickMixerTest {

    @Test
    fun `a click crossing a chunk boundary is the same as unchunked`() {
        val whole = ShortArray(4_800)
        ClickMixer(SAMPLE_RATE).apply {
            add(frame = 1_000, sound = MetronomeSound.COWBELL, voice = ClickVoice.ACCENT, gain = 1f)
            render(whole, whole.size)
        }
        val chunked = ShortArray(4_800)
        val chunk = ShortArray(960)
        ClickMixer(SAMPLE_RATE).apply {
            add(frame = 1_000, sound = MetronomeSound.COWBELL, voice = ClickVoice.ACCENT, gain = 1f)
            for (start in 0 until chunked.size step chunk.size) {
                render(chunk, chunk.size)
                chunk.copyInto(chunked, start)
            }
        }
        assertContentEquals(whole, chunked)
        assertTrue(whole.any { it != 0.toShort() })
    }

    @Test
    fun `a stream is the same however it is chunked`() {
        fun render(chunkSize: Int): ShortArray {
            val stream = ClickStream(SAMPLE_RATE, MetronomePattern(bpm = 300, sound = MetronomeSound.WOODBLOCK))
            val output = ShortArray(SAMPLE_RATE)
            val chunk = ShortArray(chunkSize)
            for (start in 0 until output.size step chunkSize) {
                stream.renderPcm(chunk, chunkSize)
                chunk.copyInto(output, start, 0, minOf(chunkSize, output.size - start))
            }
            return output
        }
        assertContentEquals(render(960), render(1_000))
    }

    @Test
    fun `hits crossing chunk boundaries are the same as unchunked`() {
        fun render(chunkSize: Int): ShortArray {
            val mixer = ClickMixer(SAMPLE_RATE)
            mixer.addHit(frame = 0, samples = pluck(48), gain = 1f)
            mixer.addHit(frame = 4_000, samples = pluck(55), gain = 0.5f)
            val output = ShortArray(SAMPLE_RATE / 2)
            val chunk = ShortArray(chunkSize)
            for (start in 0 until output.size step chunkSize) {
                mixer.render(chunk, chunkSize)
                chunk.copyInto(output, start, 0, minOf(chunkSize, output.size - start))
            }
            return output
        }
        assertContentEquals(render(960), render(1_000))
    }

    @Test
    fun `a faded hit keeps what was rendered and ramps to silence from the next frame`() {
        val unfaded = ShortArray(14_400).also { output ->
            ClickMixer(SAMPLE_RATE).apply {
                addHit(frame = 0, samples = pluck(52), gain = 1f)
                render(output, output.size)
            }
        }
        val faded = ShortArray(14_400)
        val mixer = ClickMixer(SAMPLE_RATE)
        mixer.addHit(frame = 0, samples = pluck(52), gain = 1f)
        mixer.addHit(frame = 6_000, samples = pluck(59), gain = 1f)
        val chunk = ShortArray(4_800)
        mixer.render(chunk, chunk.size)
        chunk.copyInto(faded)
        mixer.fadeOutHits()
        for (start in chunk.size until faded.size step chunk.size) {
            mixer.render(chunk, chunk.size)
            chunk.copyInto(faded, start)
        }
        val fadeFrames = (ClickMixer.HIT_FADE_SECONDS * SAMPLE_RATE).toInt()
        assertContentEquals(unfaded.copyOfRange(0, 4_800), faded.copyOfRange(0, 4_800))
        // Each step of the ramp is no larger than the string's own steps, so the fade never clicks.
        val largestStep = (4_801 until 4_800 + fadeFrames).maxOf { abs(faded[it] - faded[it - 1]) }
        assertTrue(largestStep <= (1 until 4_800).maxOf { abs(unfaded[it] - unfaded[it - 1]) })
        assertTrue((4_800 + fadeFrames until faded.size).all { faded[it] == 0.toShort() }, "the hit not yet struck stays silent")
    }

    @Test
    fun `a backing is the same however it is chunked`() {
        val accompaniment = Accompaniment(
            tracks = listOf(
                AccompanimentTrack(EIGHTHS.map { AccompanimentHit(it, InstrumentHit(listOf(42), 100, voice = InstrumentVoice.DRUMS)) }),
                AccompanimentTrack(listOf(AccompanimentHit(0, InstrumentHit(listOf(48, 55, 60), 1_000, voice = InstrumentVoice.PAD)))),
                AccompanimentTrack(listOf(AccompanimentHit(240, InstrumentHit(listOf(36), 300, voice = InstrumentVoice.BASS))), level = 0.5f),
            ),
            bars = 1,
        )
        fun render(chunkSize: Int): ShortArray {
            val stream = ClickStream(SAMPLE_RATE, MetronomePattern(bpm = 200, accompaniment = accompaniment, isClickSounding = false))
            val output = ShortArray(SAMPLE_RATE * 2)
            val chunk = ShortArray(chunkSize)
            for (start in 0 until output.size step chunkSize) {
                stream.renderPcm(chunk, chunkSize)
                chunk.copyInto(output, start, 0, minOf(chunkSize, output.size - start))
            }
            return output
        }
        val whole = render(960)
        assertContentEquals(whole, render(1_000))
        assertTrue(whole.any { it != 0.toShort() })
    }

    @Test
    fun `a closed hi-hat cuts an open one short`() {
        fun render(withClosed: Boolean) = ShortArray(SAMPLE_RATE).also { output ->
            ClickMixer(SAMPLE_RATE).apply {
                addAccompaniment(frame = 0, sound = drum(46), gain = 1f)
                if (withClosed) addAccompaniment(frame = 4_800, sound = drum(42), gain = 1f)
                render(output, output.size)
            }
        }
        val open = render(withClosed = false)
        val cut = render(withClosed = true)
        assertContentEquals(open.copyOfRange(0, 4_800), cut.copyOfRange(0, 4_800))
        val closedEnds = 4_800 + drum(42).samples.size
        assertTrue((closedEnds until 20_000).all { cut[it] == 0.toShort() })
        assertTrue((closedEnds until 20_000).any { open[it] != 0.toShort() })
    }

    @Test
    fun `a backing ending at a later frame plays on until it and drops what starts after it`() {
        val openHat = drum(46)
        fun render(fadeAt: Long?) = ShortArray(SAMPLE_RATE / 2).also { output ->
            ClickMixer(SAMPLE_RATE).apply {
                addAccompaniment(frame = 0, sound = openHat, gain = 1f)
                addAccompaniment(frame = 12_000, sound = openHat, gain = 1f)
                fadeAt?.let(::fadeOutAccompaniment)
                render(output, output.size)
            }
        }
        val faded = render(fadeAt = 6_000)
        val fadeFrames = (ClickMixer.HIT_FADE_SECONDS * SAMPLE_RATE).toInt()
        assertContentEquals(render(fadeAt = null).copyOfRange(0, 6_000), faded.copyOfRange(0, 6_000))
        assertTrue((6_000 + fadeFrames until faded.size).all { faded[it] == 0.toShort() })
    }

    private fun drum(key: Int) = RenderedSound(
        id = key,
        samples = DrumSynthesizer.render(listOf(key), SAMPLE_RATE),
        cutsOpenHat = key == DrumSynthesizer.CLOSED_HI_HAT,
        isOpenHat = key == DrumSynthesizer.OPEN_HI_HAT,
    )

    private fun pluck(note: Int) = PluckSynthesizer.render(listOf(note), referencePitch = 440, durationMillis = 400, voice = PluckVoice.GUITAR, sampleRate = SAMPLE_RATE)

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
