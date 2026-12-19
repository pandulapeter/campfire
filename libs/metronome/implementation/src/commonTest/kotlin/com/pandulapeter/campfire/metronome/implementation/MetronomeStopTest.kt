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
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.math.atanh
import kotlin.math.withSign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Every stop ends the sound without a step, ringing out where it has the time and in a fade where it has none: each test
 * plays the same thing on two engines, stops one, and compares what both render from there, sample by sample, the way
 * the outputs fed PCM pull it.
 */
class MetronomeStopTest {

    private val output = FakeAudioOutput()
    private val reference = FakeAudioOutput()
    private val clicks = MetronomePattern(bpm = 120)
    private val backing = MetronomePattern(
        bpm = 120,
        isClickSounding = false,
        accompaniment = Accompaniment(
            tracks = listOf(
                AccompanimentTrack(hits = listOf(AccompanimentHit(tick = 0, hit = InstrumentHit(notes = listOf(48, 55, 64), durationMillis = 1_500, voice = InstrumentVoice.PAD)))),
                AccompanimentTrack(hits = EIGHTHS.map { AccompanimentHit(tick = it, hit = InstrumentHit(notes = listOf(36, 42), durationMillis = 100, voice = InstrumentVoice.DRUMS)) }),
            ),
            bars = 1,
        ),
    )
    private val phrase = listOf(
        PhraseHit(atMillis = 0, hit = InstrumentHit(notes = listOf(40, 47, 52, 55, 59, 64), durationMillis = 2_000)),
    )

    /** In the background scope, since the loop that releases what is heard never idles: time is advanced by amounts. */
    private fun TestScope.engineOn(output: FakeAudioOutput) = MetronomeEngine(
        output = output,
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        createSilentOutput = { FakeAudioOutput() },
        createRenderer = { AccompanimentRenderer(it, testScheduler.timeSource) },
    )

    @Test
    fun `a stop in the middle of a click lets it sound its length before the output closes`() = runTest {
        assertRingsOut(playedFrames = FRAMES_PER_SECOND / 100, pattern = clicks, isRinging = false)
    }

    @Test
    fun `a stop under a backing lets its pad and drums ring out before the output closes`() = runTest {
        assertRingsOut(playedFrames = FRAMES_PER_SECOND * 3 / 10, pattern = backing)
    }

    @Test
    fun `a stop while a released pad’s room still rings lets the room ring out too`() = runTest {
        assertRingsOut(playedFrames = FRAMES_PER_SECOND * 17 / 10, pattern = backing)
    }

    @Test
    fun `a pause from the media session rings out as a stop does and leaves why it stopped`() = runTest {
        val engine = assertRingsOut(playedFrames = FRAMES_PER_SECOND * 3 / 10, pattern = backing, stop = { pause() })
        assertEquals(MetronomeStopReason.PAUSED_REMOTELY, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        val stopped = engineOn(FakeAudioOutput())
        stopped.pause()
        runCurrent()
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(stopped.playback.value).reason, "A stopped engine paused said why it stopped.")
    }

    @Test
    fun `a start under a stop’s ringing out fades it at once and plays once the output has closed`() = runTest {
        val engine = engineOn(output)
        val referenceEngine = engineOn(reference)
        engine.start(backing)
        referenceEngine.start(backing)
        runCurrent()
        val playedFrames = FRAMES_PER_SECOND * 3 / 10
        output.render(playedFrames)
        reference.render(playedFrames)
        engine.stop()
        runCurrent()
        val rungFrames = FRAMES_PER_SECOND / 10
        val rung = output.render(rungFrames)
        reference.render(rungFrames)
        assertTrue(rung.takeLast(rungFrames / 10).maxOf { abs(it.toInt()) } > RINGING, "Nothing rang when the start came.")
        engine.start(clicks)
        runCurrent()
        val faded = output.render(TAIL_FRAMES)
        val played = reference.render(TAIL_FRAMES)
        val fadeFrames = (ClickMixer.FADE_SECONDS * FRAMES_PER_SECOND).toInt()
        assertTrue((fadeFrames until TAIL_FRAMES).all { faded[it] == 0.toShort() }, "The ringing out went on under the start.")
        assertTrue(abs(faded[0] - rung.last()) <= largestStepOf(played) + Short.MAX_VALUE / fadeFrames + 2, "The fade took over with a step.")
        assertTrue(largestStepOf(faded) <= largestStepOf(played) + Short.MAX_VALUE / fadeFrames + 2, "The fade stepped by ${largestStepOf(faded)}.")
        assertEquals(listOf(false), output.starts)
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(10)
        assertEquals(1, output.stopCount)
        assertEquals(listOf(false, false), output.starts)
        assertEquals(MetronomePlayback.Playing(clicks), engine.playback.value)
    }

    @Test
    fun `a stopped phrase fades out and its session closes on silence`() = runTest {
        assertStopsGracefully(
            playedFrames = FRAMES_PER_SECOND / 4,
            start = { it.play(phrase, referencePitch = 440) },
            stop = { it.stopPhrase() },
            isClosed = false,
        )
    }

    @Test
    fun `a session lost to another app while a phrase rings fades out before it closes`() = runTest {
        assertStopsGracefully(
            playedFrames = FRAMES_PER_SECOND / 4,
            start = { it.play(phrase, referencePitch = 440) },
            stop = { output.listener!!.onLost(MetronomeStopReason.AUDIO_INTERRUPTED) },
        )
    }

    @Test
    fun `a click and its backing stopped by a lost audio focus fade out before the output closes`() = runTest {
        assertStopsGracefully(
            playedFrames = FRAMES_PER_SECOND / 3,
            start = { it.start(backing.copy(isClickSounding = true)) },
            stop = { output.listener!!.onLost(MetronomeStopReason.AUDIO_INTERRUPTED) },
        )
    }

    @Test
    fun `a failed output is closed at once since nothing can be played on it`() = runTest {
        val engine = engineOn(output)
        engine.start(backing)
        runCurrent()
        output.listener!!.onLost(MetronomeStopReason.OUTPUT_FAILED)
        runCurrent()
        assertEquals(1, output.stopCount)
        assertEquals(MetronomeStopReason.OUTPUT_FAILED, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
    }

    @Test
    fun `an output whose position stops moving is still closed after a moment`() = runTest {
        val engine = engineOn(output)
        engine.start(clicks)
        runCurrent()
        engine.stop()
        advanceTimeBy(1_400)
        assertEquals(0, output.stopCount)
        advanceTimeBy(200)
        assertEquals(1, output.stopCount)
    }

    @Test
    fun `a stop is final and the click shows stopped at once while its fade plays`() = runTest {
        val engine = engineOn(output)
        engine.start(clicks)
        runCurrent()
        engine.stop()
        runCurrent()
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        output.render(FRAMES_PER_SECOND / 10)
        assertTrue(output.render(FRAMES_PER_SECOND * 2).all { it == 0.toShort() }, "Something sounded after the stop.")
    }

    @Test
    fun `a start during a stop’s fade plays the latest pattern once the output has closed`() = runTest {
        val engine = engineOn(output)
        engine.start(clicks)
        runCurrent()
        engine.stop()
        engine.start(clicks.copy(bpm = 90))
        engine.update(clicks.copy(bpm = 100), fromNextBar = false)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(clicks.copy(bpm = 100)), engine.playback.value)
        assertEquals(listOf(false), output.starts)
        output.playOut()
        advanceTimeBy(10)
        assertEquals(1, output.stopCount)
        assertEquals(listOf(false, false), output.starts)
        assertEquals(MetronomePlayback.Playing(clicks.copy(bpm = 100)), engine.playback.value)
    }

    @Test
    fun `a backing started during a stop’s fade and changed before it opens still counts in`() = runTest {
        val engine = engineOn(output)
        val counted = backing.copy(accompaniment = backing.accompaniment!!.copy(countInBars = 1))
        val mixed = backing.copy(accompaniment = backing.accompaniment!!.copy(tracks = backing.accompaniment!!.tracks.take(1)))
        engine.start(clicks)
        runCurrent()
        engine.stop()
        engine.start(counted)
        engine.update(mixed, fromNextBar = false)
        runCurrent()
        output.playOut()
        advanceTimeBy(10)
        assertEquals(MetronomePlayback.Playing(mixed), engine.playback.value)
        output.render(FRAMES_PER_SECOND * 4)
        val ticks = generateSequence { output.stream!!.renderedTicks.tryReceive().getOrNull() }.toList()
        // A bar of 120 bpm is two seconds: one counted in with the clicks, though they are off, then one of the backing.
        assertEquals(List(4) { null } + List(4) { 0 }, ticks.map { it.accompanimentBar })
        assertEquals(List(4) { true } + List(4) { false }, ticks.map { it.isSounding })
    }

    @Test
    fun `a start replacing one that waits for a fade is the one played from its first beat`() = runTest {
        val engine = engineOn(output)
        engine.start(clicks)
        runCurrent()
        engine.stop()
        engine.start(clicks.copy(bpm = 60))
        engine.start(clicks.copy(bpm = 240))
        runCurrent()
        output.playOut()
        advanceTimeBy(10)
        assertEquals(MetronomePlayback.Playing(clicks.copy(bpm = 240)), engine.playback.value)
        output.render(FRAMES_PER_SECOND)
        assertEquals(List(4) { 240 }, generateSequence { output.stream!!.renderedTicks.tryReceive().getOrNull() }.map { it.bpm }.toList())
    }

    @Test
    fun `a stop during a start that waits for a fade starts nothing`() = runTest {
        val engine = engineOn(output)
        engine.start(clicks)
        runCurrent()
        engine.stop()
        engine.start(clicks)
        engine.stop()
        runCurrent()
        output.playOut()
        advanceTimeBy(10)
        assertEquals(listOf(false), output.starts)
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
    }

    @Test
    fun `a phrase asked for during a stop’s fade plays once the output has closed`() = runTest {
        val engine = engineOn(output)
        engine.start(clicks)
        runCurrent()
        engine.stop()
        engine.play(phrase, referencePitch = 440)
        runCurrent()
        assertEquals(listOf(false), output.starts)
        output.playOut()
        advanceTimeBy(10)
        assertEquals(listOf(false, true), output.starts)
        assertEquals(PhrasePlayback.Playing(), engine.phrase.value)
    }

    /**
     * Plays [start] on both engines for [playedFrames], has [stop] stop one of them, and checks what it renders from
     * there against the other: the same sound under a ramp to silence over [ClickMixer.FADE_SECONDS], no step larger
     * than the music's own plus what the ramp's slope adds, then nothing; and the output closed (where [isClosed]) only
     * once that silence has been heard.
     */
    private fun TestScope.assertStopsGracefully(
        playedFrames: Int,
        start: (MetronomeEngine) -> Unit,
        stop: (MetronomeEngine) -> Unit,
        isClosed: Boolean = true,
    ) {
        val engine = engineOn(output)
        val referenceEngine = engineOn(reference)
        start(engine)
        start(referenceEngine)
        runCurrent()
        assertTrue(output.render(playedFrames).contentEquals(reference.render(playedFrames)), "The two engines played apart.")
        stop(engine)
        runCurrent()
        val faded = output.render(TAIL_FRAMES)
        val played = reference.render(TAIL_FRAMES)
        val fadeFrames = (ClickMixer.FADE_SECONDS * FRAMES_PER_SECOND).toInt()
        assertTrue((0 until fadeFrames / 4).maxOf { abs(played[it].toInt()) } > SOUNDING, "Nothing sounded when it was stopped.")
        for (index in 0 until TAIL_FRAMES) {
            val level = (1f - index.toFloat() / fadeFrames).coerceAtLeast(0f)
            // The fade is applied before the mix's soft knee, so the ramp is through it: the loudest mix the played
            // sample can have come from (a sample truncates), faded, then shaped.
            val mix = unshaped(((abs(played[index].toInt()) + 1f) / Short.MAX_VALUE).coerceAtMost(MAX_SHAPED))
            val ramp = SoftClip.of(mix * level) * Short.MAX_VALUE
            assertTrue(abs(faded[index].toInt()) <= ramp + 1, "Frame $index of the fade is louder than its ramp: ${faded[index]} of ${played[index]}.")
        }
        val largestStep = { samples: ShortArray -> (1 until TAIL_FRAMES).maxOf { abs(samples[it] - samples[it - 1]) } }
        val slopeStep = Short.MAX_VALUE / fadeFrames + 2
        assertTrue(largestStep(faded) <= largestStep(played) + slopeStep, "The fade stepped by ${largestStep(faded)}.")
        assertEquals(0, output.stopCount, "The output closed before its fade was heard.")
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(10)
        if (isClosed) assertEquals(1, output.stopCount)
    }

    /**
     * Plays [pattern] on both engines for [playedFrames], stops one of them, and checks what it renders from there: it rings
     * on past a fade's length (where [isRinging]), with no step larger than the music's own plus a fade's slope, is silent
     * within the time a stop may ring, and has its output closed only once that silence and a moment more of it has been
     * heard.
     */
    private fun TestScope.assertRingsOut(playedFrames: Int, pattern: MetronomePattern, isRinging: Boolean = true, stop: MetronomeEngine.() -> Unit = { stop() }): MetronomeEngine {
        val engine = engineOn(output)
        val referenceEngine = engineOn(reference)
        engine.start(pattern)
        referenceEngine.start(pattern)
        runCurrent()
        assertTrue(output.render(playedFrames).contentEquals(reference.render(playedFrames)), "The two engines played apart.")
        stop(engine)
        runCurrent()
        val limitFrames = (OutputClose.STOP_RING_OUT_SECONDS * FRAMES_PER_SECOND).toInt()
        val rung = output.render(limitFrames + TAIL_FRAMES)
        val played = reference.render(limitFrames + TAIL_FRAMES)
        val fadeFrames = (ClickMixer.FADE_SECONDS * FRAMES_PER_SECOND).toInt()
        assertTrue((0 until fadeFrames / 4).maxOf { abs(played[it].toInt()) } > SOUNDING, "Nothing sounded when it was stopped.")
        if (isRinging) assertTrue((fadeFrames * 2 until fadeFrames * 4).maxOf { abs(rung[it].toInt()) } > RINGING, "It was cut rather than rung out.")
        assertTrue(largestStepOf(rung) <= largestStepOf(played) + Short.MAX_VALUE / fadeFrames + 2, "The ringing out stepped by ${largestStepOf(rung)}.")
        assertTrue((limitFrames until rung.size).all { rung[it] == 0.toShort() }, "Something sounded past the time a stop may ring.")
        val silentFrame = playedFrames + rung.indexOfLast { it != 0.toShort() } + 1L
        output.heardFrame = silentFrame
        advanceTimeBy(10)
        assertEquals(0, output.stopCount, "The output closed on the last sample of its ringing out.")
        output.heardFrame = silentFrame + FRAMES_PER_SECOND / 10
        advanceTimeBy(10)
        assertEquals(0, output.stopCount, "The output closed a tenth of a second into the silence, which a device may still be playing.")
        output.heardFrame = playedFrames + limitFrames + FRAMES_PER_SECOND / 2L
        advanceTimeBy(10)
        assertEquals(1, output.stopCount)
        return engine
    }

    private fun largestStepOf(samples: ShortArray) = (1 until samples.size).maxOf { abs(samples[it] - samples[it - 1]) }

    /** The sample [SoftClip.of] shapes into [shaped], which is below 1 in magnitude. */
    private fun unshaped(shaped: Float): Float {
        val magnitude = abs(shaped)
        if (magnitude <= SoftClip.KNEE) return shaped
        return (SoftClip.KNEE + (1 - SoftClip.KNEE) * atanh((magnitude - SoftClip.KNEE) / (1 - SoftClip.KNEE))).withSign(shaped)
    }

    private companion object {
        const val FRAMES_PER_SECOND = FakeAudioOutput.SAMPLE_RATE
        const val TAIL_FRAMES = FRAMES_PER_SECOND / 10
        const val SOUNDING = 300
        const val RINGING = 100

        /** Just under full scale, which the soft knee never reaches and whose inverse is infinite. */
        const val MAX_SHAPED = 0.99999f
    }
}
