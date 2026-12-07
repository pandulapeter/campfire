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

    private fun pluck(note: Int) = PluckSynthesizer.render(listOf(note), referencePitch = 440, durationMillis = 400, voice = PluckVoice.GUITAR, sampleRate = SAMPLE_RATE)

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
