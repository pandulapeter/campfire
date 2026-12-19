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
import kotlin.test.assertEquals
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
        val fadeFrames = (ClickMixer.FADE_SECONDS * SAMPLE_RATE).toInt()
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
    fun `a backing ending at a later frame drops what starts after it and lets a drum that sounds ring its own length`() {
        val openHat = drum(46)
        fun render(hasSecond: Boolean, endAt: Long?) = ShortArray(SAMPLE_RATE / 2).also { output ->
            ClickMixer(SAMPLE_RATE).apply {
                addAccompaniment(frame = 0, sound = openHat, gain = 1f)
                if (hasSecond) addAccompaniment(frame = 12_000, sound = openHat, gain = 1f)
                endAt?.let(::ringOutAccompaniment)
                render(output, output.size)
            }
        }
        val alone = render(hasSecond = false, endAt = null)
        assertContentEquals(alone, render(hasSecond = true, endAt = 6_000))
        assertTrue((6_000 until alone.size).any { alone[it] != 0.toShort() }, "The drum was over before the backing ended.")
    }

    private fun drum(key: Int) = RenderedSound(
        id = key,
        samples = DrumSynthesizer.render(listOf(key), SAMPLE_RATE).toSoundSamples(),
        cutsOpenHat = key == DrumSynthesizer.CLOSED_HI_HAT,
        isOpenHat = key == DrumSynthesizer.OPEN_HI_HAT,
    )

    private fun pluck(note: Int) = PluckSynthesizer.render(listOf(note), referencePitch = 440, durationMillis = 400, voice = PluckVoice.GUITAR, sampleRate = SAMPLE_RATE)

    @Test
    fun `a dense backing under an accented click never reaches full scale`() {
        val stream = ClickStream(SAMPLE_RATE, MetronomePattern(bpm = 120, accompaniment = denseRock()))
        val output = ShortArray(4 * 2 * SAMPLE_RATE)
        val chunk = ShortArray(960)
        for (start in output.indices step chunk.size) {
            stream.renderPcm(chunk, chunk.size)
            chunk.copyInto(output, start)
        }
        val peak = output.maxOf { abs(it.toInt()) }
        assertTrue(peak > SoftClip.KNEE * Short.MAX_VALUE, "The backing peaks at $peak, too quiet to test the knee.")
        assertTrue(peak < Short.MAX_VALUE, "The backing reaches full scale.")
    }

    @Test
    fun `a mix below the knee passes unchanged`() {
        (-800..800).map { it / 1_000f }.forEach { sample -> assertEquals(sample, SoftClip.of(sample)) }
    }

    @Test
    fun `the web’s shaping curve is the mixer’s soft clip`() {
        val curve = SoftClip.webCurve()
        curve.forEachIndexed { index, point ->
            val sample = -SoftClip.WEB_CURVE_SPAN + 2 * SoftClip.WEB_CURVE_SPAN * index / (curve.size - 1)
            assertEquals(SoftClip.of(sample), point)
        }
        assertEquals(0f, curve[curve.size / 2])
        assertTrue(curve.all { abs(it) < 1f })
    }

    /**
     * Four beats of a rock backing, hand-modelled on the arranger's: kick on one and three, an accented snare on two and
     * four, eighth hats and bass, strums of six strings on one and three and five on the others, and a pad held a bar.
     */
    private fun denseRock(): Accompaniment {
        val beat = Accompaniment.TICKS_PER_BEAT
        fun track(vararg hits: Pair<Int, InstrumentHit>) = AccompanimentTrack(hits = hits.map { (tick, hit) -> AccompanimentHit(tick, hit) })
        fun drum(key: Int, level: Float = 1f) = InstrumentHit(notes = listOf(key), durationMillis = 100, level = level, voice = InstrumentVoice.DRUMS)
        val eighths = (0 until 8).map { it * beat / 2 }
        return Accompaniment(
            tracks = listOf(
                track(0 to drum(36, level = 0.8f), 2 * beat to drum(36, level = 0.8f)),
                track(beat to drum(38), 3 * beat to drum(38)),
                track(*eighths.map { it to drum(42) }.toTypedArray()),
                track(*eighths.map { it to InstrumentHit(notes = listOf(40), durationMillis = 230, voice = InstrumentVoice.BASS) }.toTypedArray()),
                track(
                    *(0 until 4).map { index ->
                        val isStrong = index % 2 == 0
                        index * beat to InstrumentHit(
                            notes = if (isStrong) listOf(40, 47, 52, 56, 59, 64) else listOf(47, 52, 56, 59, 64),
                            durationMillis = 450,
                            level = if (isStrong) 1f else 0.8f,
                        )
                    }.toTypedArray(),
                ),
                track(0 to InstrumentHit(notes = listOf(52, 56, 59), durationMillis = 2_000, voice = InstrumentVoice.PAD)),
            ),
            bars = 1,
        )
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
