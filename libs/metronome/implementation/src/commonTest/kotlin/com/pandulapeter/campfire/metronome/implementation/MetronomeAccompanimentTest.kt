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
import com.pandulapeter.campfire.metronome.api.model.AccompanimentSpan
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

class MetronomeAccompanimentTest {

    private val output = FakeAudioOutput()
    private val click = MetronomePattern(bpm = 120)
    private val backing = click.copy(accompaniment = hiHats(*EIGHTHS))

    /** In the background scope, since the loop that releases what is heard never idles: time is advanced by amounts. */
    private fun TestScope.engine(
        createRenderer: (sampleRate: Int) -> AccompanimentRenderer = { AccompanimentRenderer(it, testScheduler.timeSource) },
    ) = MetronomeEngine(
        output = output,
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        createSilentOutput = { FakeAudioOutput() },
        createRenderer = createRenderer,
    )

    @Test
    fun `a backing started while the click plays comes in on beat one of the next bar`() = runTest {
        val engine = engine()
        engine.start(click)
        runCurrent()
        val first = output.pull(fromBeat = 0, toBeat = 2)
        engine.update(backing, fromNextBar = true)
        runCurrent()
        val rest = output.pull(fromBeat = 2, toBeat = 8)
        assertEquals(emptyList(), first.hits)
        assertEquals((0 until 8).map { 4 * BEAT_FRAMES + it * BEAT_FRAMES / 2 }, rest.hits)
        assertEquals((0 until 8).map { it * BEAT_FRAMES }, first.clicks + rest.clicks)
    }

    @Test
    fun `each layer turns on and off without the other noticing`() = runTest {
        val engine = engine()
        engine.start(backing)
        runCurrent()
        val both = output.pull(fromBeat = 0, toBeat = 4)
        engine.update(backing.copy(isClickSounding = false), fromNextBar = false)
        runCurrent()
        val backingAlone = output.pull(fromBeat = 4, toBeat = 8)
        engine.update(backing, fromNextBar = false)
        runCurrent()
        val clicksBack = output.pull(fromBeat = 8, toBeat = 12)
        engine.update(click, fromNextBar = false)
        runCurrent()
        val clickAlone = output.pull(fromBeat = 12, toBeat = 16)
        assertEquals((0 until 4).map { it * BEAT_FRAMES }, both.clicks)
        assertEquals((0 until 8).map { it * BEAT_FRAMES / 2 }, both.hits)
        assertEquals(emptyList(), backingAlone.clicks)
        assertEquals((8 until 16).map { it * BEAT_FRAMES / 2 }, backingAlone.hits)
        assertEquals((8 until 12).map { it * BEAT_FRAMES }, clicksBack.clicks)
        assertEquals((16 until 24).map { it * BEAT_FRAMES / 2 }, clicksBack.hits)
        assertEquals(listOf(12 * BEAT_FRAMES), clickAlone.fades)
        assertEquals((12 until 16).map { it * BEAT_FRAMES }, clickAlone.clicks)
        assertEquals(emptyList(), clickAlone.hits)
    }

    @Test
    fun `a tempo change reaches the clicks and the backing from the next beat`() = runTest {
        val engine = engine()
        engine.start(backing)
        runCurrent()
        val before = output.pull(fromBeat = 0, toBeat = 1)
        engine.update(backing.copy(bpm = 60), fromNextBar = false)
        runCurrent()
        val after = output.stream!!.pull(nowFrame = BEAT_FRAMES, untilFrame = 5 * BEAT_FRAMES)
        assertEquals(listOf(0L, BEAT_FRAMES / 2), before.hits)
        assertEquals(listOf(BEAT_FRAMES, 3 * BEAT_FRAMES), after.clicks)
        assertEquals((0 until 4).map { BEAT_FRAMES + it * BEAT_FRAMES }, after.hits)
    }

    @Test
    fun `the beats carry the bar of the loop and none in its count-in and sound only in it with the clicks off`() = runTest {
        val engine = engine()
        val beats = mutableListOf<MetronomeBeat>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.toList(beats) }
        engine.start(click.copy(accompaniment = hiHats(0, bars = 2, countInBars = 1), isClickSounding = false))
        runCurrent()
        val pulled = output.pull(fromBeat = 0, toBeat = 16)
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(List(4) { null } + List(4) { 0 } + List(4) { 1 } + List(4) { 0 }, beats.map { it.accompanimentBar })
        assertEquals(List(4) { true } + List(12) { false }, beats.map { it.isClickSounding })
        assertEquals((0 until 4).map { it * BEAT_FRAMES }, pulled.clicks)
        assertEquals(listOf(4 * BEAT_FRAMES, 12 * BEAT_FRAMES), pulled.hits)
    }

    @Test
    fun `the beats carry the signature and the tempo of their bar’s span`() = runTest {
        val engine = engine()
        val beats = mutableListOf<MetronomeBeat>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.toList(beats) }
        val waltz = TimeSignature(3, 4)
        val spans = listOf(AccompanimentSpan(firstBar = 0, timeSignature = TimeSignature.COMMON_TIME, bpm = 120), AccompanimentSpan(firstBar = 1, timeSignature = waltz, bpm = 90))
        engine.start(click.copy(accompaniment = hiHats(0, bars = 2).copy(spans = spans)))
        runCurrent()
        output.pull(fromBeat = 0, toBeat = 12)
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2, 0), beats.take(8).map { it.beatIndex })
        assertEquals(List(4) { TimeSignature.COMMON_TIME } + List(3) { waltz } + TimeSignature.COMMON_TIME, beats.take(8).map { it.timeSignature })
        assertEquals(List(4) { 120 } + List(3) { 90 } + 120, beats.take(8).map { it.bpm })
    }

    @Test
    fun `stopping the click under a phrase fades its backing too`() = runTest {
        val engine = engine()
        engine.start(backing)
        runCurrent()
        output.pull(fromBeat = 0, toBeat = 1)
        engine.play(emptyList(), referencePitch = 440)
        runCurrent()
        engine.stop()
        runCurrent()
        val after = output.pull(fromBeat = 1, toBeat = 4)
        assertEquals(listOf(BEAT_FRAMES), after.fades)
        assertEquals(emptyList(), after.hits)
    }

    @Test
    fun `a backing played again after a stop renders its sounds once`() = runTest {
        val engine = engine()
        val first = soundsOfSession(engine, backing)
        val second = soundsOfSession(engine, backing)
        assertTrue(first.isNotEmpty())
        assertTrue(first.zip(second).all { (earlier, later) -> earlier === later }, "The backing was rendered again.")
    }

    @Test
    fun `an update queued before a stop renders nothing once the stream is closed`() = runTest {
        val engine = engine()
        engine.start(backing)
        runCurrent()
        val first = soundsOf(output.stream!!)
        // Rendered, the update's loop (its hats at another reference pitch) would have trimmed the kept sounds to its own.
        engine.update(backing.copy(accompaniment = hiHats(*EIGHTHS).copy(referencePitch = 442)), fromNextBar = false)
        engine.stop()
        runCurrent()
        output.playOut()
        advanceTimeBy(RELEASE_STEP_MILLIS)
        val second = soundsOfSession(engine, backing)
        assertTrue(first.zip(second).all { (earlier, later) -> earlier === later }, "The update was rendered after the stop.")
    }

    @Test
    fun `the rendered sounds are let go a minute after the output closes`() = runTest {
        val engine = engine()
        val first = soundsOfSession(engine, backing)
        advanceTimeBy(60_000)
        runCurrent()
        val second = soundsOfSession(engine, backing)
        assertTrue(first.zip(second).none { (earlier, later) -> earlier === later }, "The sounds were kept past a minute.")
    }

    @Test
    fun `the rendered sounds are let go a minute after a start the output refused`() = runTest {
        val engine = engine()
        val first = soundsOfSession(engine, backing)
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        engine.start(backing)
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()
        output.result = AudioOutputStart.Started()
        val second = soundsOfSession(engine, backing)
        assertTrue(first.zip(second).none { (earlier, later) -> earlier === later }, "The sounds were kept past a minute.")
    }

    /** Starts [pattern], answers the sounds its stream starts with, and stops it until its output has closed. */
    private fun TestScope.soundsOfSession(engine: MetronomeEngine, pattern: MetronomePattern): List<RenderedSound> {
        engine.start(pattern)
        runCurrent()
        val sounds = soundsOf(output.stream!!)
        engine.stop()
        runCurrent()
        output.playOut()
        advanceTimeBy(RELEASE_STEP_MILLIS)
        return sounds
    }

    @Test
    fun `a stop made while a change renders ends the session at once and hands the change to nobody`() = runTest {
        val engine = engine(createRenderer = ::SlowRenderer)
        engine.start(backing)
        runCurrent()
        val stream = output.stream!!
        output.pull(fromBeat = 0, toBeat = 1)
        engine.update(click.copy(accompaniment = everyDrum()), fromNextBar = false)
        runCurrent()
        advanceTimeBy(SLOW_RENDER_MILLIS / 4)
        engine.stop()
        runCurrent()
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        advanceTimeBy(SLOW_RENDER_MILLIS)
        // The change was abandoned before it was whole: its sounds never reach the output.
        assertEquals(0, soundsHandedOverBy(stream))
    }

    @Test
    fun `beats are released between two sounds of a change rendering`() = runTest {
        val engine = engine(createRenderer = ::SlowRenderer)
        val beats = mutableListOf<MetronomeBeat>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.toList(beats) }
        engine.start(backing)
        runCurrent()
        output.pull(fromBeat = 0, toBeat = 4)
        engine.update(click.copy(accompaniment = everyDrum()), fromNextBar = false)
        runCurrent()
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(RELEASE_STEP_MILLIS)
        assertEquals(4, beats.size)
        assertTrue(output.stream!!.hasQueuedUpdate, "The change rendered before the beats were released.")
        advanceTimeBy(SLOW_RENDER_MILLIS)
        assertEquals(1, soundsHandedOverBy(output.stream!!))
    }

    /** A hit of each of [SLOW_RENDER_MILLIS] drum keys, every one a sound of its own. */
    private fun everyDrum() = Accompaniment(
        tracks = listOf(
            AccompanimentTrack(
                hits = (0 until SLOW_RENDER_MILLIS.toInt()).map {
                    AccompanimentHit(tick = 0, hit = InstrumentHit(notes = listOf(35 + it), durationMillis = 100, voice = InstrumentVoice.DRUMS))
                },
            ),
        ),
        bars = 1,
    )

    /** How many times [stream], pulled before, hands an output the sounds of a change in one pull. */
    private fun soundsHandedOverBy(stream: ClickStream): Int {
        var preparations = 0
        stream.schedule(nowFrame = 0, untilFrame = 0, sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) = Unit

            override fun prepare(sounds: Collection<RenderedSound>) {
                preparations++
            }
        })
        return preparations
    }

    /** A renderer whose every sound takes past a render's slice, so that each one rendered while playing lasts 1 ms. */
    private class SlowRenderer(sampleRate: Int) : AccompanimentRenderer(sampleRate, timeSource = PastSlice) {

        private object PastSlice : TimeSource {
            override fun markNow() = object : TimeMark {
                override fun elapsedNow() = Duration.INFINITE
            }
        }
    }

    private fun soundsOf(stream: ClickStream) = mutableListOf<RenderedSound>().also { prepared ->
        stream.prepare(object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) = Unit

            override fun prepare(sounds: Collection<RenderedSound>) {
                prepared += sounds
            }
        })
    }

    /** What the stream handed an output in one pull: the frames of its clicks, its hits, and its fades of the backing. */
    private class Pulled(
        val clicks: List<Long>,
        val hits: List<Long>,
        val fades: List<Long>,
    )

    private fun FakeAudioOutput.pull(fromBeat: Int, toBeat: Int) = stream!!.pull(nowFrame = fromBeat * BEAT_FRAMES, untilFrame = toBeat * BEAT_FRAMES)

    private fun ClickStream.pull(nowFrame: Long, untilFrame: Long): Pulled {
        val clicks = mutableListOf<Long>()
        val hits = mutableListOf<Long>()
        val fades = mutableListOf<Long>()
        schedule(nowFrame = nowFrame, untilFrame = untilFrame, sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
                clicks += frame
            }

            override fun accompaniment(frame: Long, sound: RenderedSound, gain: Float, dampFrames: Int?) {
                hits += frame
            }

            override fun ringOutAccompaniment(frame: Long) {
                fades += frame
            }
        })
        return Pulled(clicks, hits, fades)
    }

    private companion object {
        const val BEAT_FRAMES = FakeAudioOutput.SAMPLE_RATE / 2L
        const val RELEASE_STEP_MILLIS = 21L
        const val SLOW_RENDER_MILLIS = 30L
    }
}
