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

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeAudioIssue
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.delay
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

class MetronomeEngineTest {

    private val pattern = MetronomePattern(bpm = 120)
    private val output = FakeAudioOutput()
    private val silentOutput = FakeAudioOutput()

    /**
     * The engine runs in [TestScope.backgroundScope], which ends with the test: its loop that releases the heard beats
     * never idles, so time is only ever advanced by a given amount.
     */
    private fun TestScope.engine(
        createRenderer: (sampleRate: Int) -> AccompanimentRenderer = { AccompanimentRenderer(it, testScheduler.timeSource) },
    ) = MetronomeEngine(
        output = output,
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        createSilentOutput = { silentOutput },
        createRenderer = createRenderer,
    )

    @Test
    fun `a started click plays the pattern`() = runTest {
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, null), engine.playback.value)
        assertEquals(listOf(false), output.starts)
    }

    @Test
    fun `the playback read once the engine has settled answers for every call made before`() = runTest {
        val engine = engine()
        engine.start(pattern)
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        engine.settled()
        assertEquals(MetronomePlayback.Playing(pattern, null), engine.playback.value)

        engine.stop()
        engine.start(pattern.copy(bpm = 90))
        engine.stop()
        engine.settled()
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
    }

    @Test
    fun `a click is played at the square of its volume`() = runTest {
        val engine = engine()
        engine.start(pattern.copy(volume = 0.5f))
        runCurrent()
        val gains = mutableListOf<Float>()
        output.stream?.schedule(nowFrame = 0, untilFrame = FakeAudioOutput.SAMPLE_RATE * 2L) { _, _, _, gain -> gains += gain }
        assertTrue(gains.isNotEmpty())
        gains.forEach { assertEquals(0.25f, it, 0.0001f) }
    }

    @Test
    fun `an output waiting for a gesture keeps saying so`() = runTest {
        output.result = AudioOutputStart.Started(MetronomeAudioIssue.WAITING_FOR_GESTURE)
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, MetronomeAudioIssue.WAITING_FOR_GESTURE), engine.playback.value)
    }

    @Test
    fun `a refused output stops the click with its reason`() = runTest {
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        assertEquals(MetronomeStopReason.AUDIO_REFUSED, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        assertEquals(emptyList(), silentOutput.starts)
    }

    @Test
    fun `a second refusal is told as the first was`() = runTest {
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        val engine = engine()
        val stops = stopsHeardFrom(engine)
        repeat(2) {
            engine.start(pattern)
            runCurrent()
        }
        assertEquals(listOf(null, MetronomeStopReason.AUDIO_REFUSED, MetronomeStopReason.AUDIO_REFUSED), stops)
    }

    @Test
    fun `stopping an engine stopped already tells nobody`() = runTest {
        val engine = engine()
        val stops = stopsHeardFrom(engine)
        repeat(2) {
            engine.stop()
            runCurrent()
        }
        assertEquals(listOf<MetronomeStopReason?>(null), stops)
    }

    @Test
    fun `stops after a refusal clear its reason once`() = runTest {
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        val engine = engine()
        val stops = stopsHeardFrom(engine)
        engine.start(pattern)
        runCurrent()
        repeat(2) {
            engine.stop()
            runCurrent()
        }
        assertEquals(listOf(null, MetronomeStopReason.AUDIO_REFUSED, null), stops)
    }

    /** The reason of every stop a collector of the playback hears from now on, the one standing first. */
    private fun TestScope.stopsHeardFrom(engine: MetronomeEngine) = mutableListOf<MetronomeStopReason?>().also { stops ->
        backgroundScope.launch { engine.playback.collect { stops += assertIs<MetronomePlayback.Stopped>(it).reason } }
        runCurrent()
    }

    @Test
    fun `no output runs the click silently`() = runTest {
        output.result = AudioOutputStart.Unavailable
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        assertEquals(listOf(false), silentOutput.starts)
        assertEquals(MetronomePlayback.Playing(pattern, MetronomeAudioIssue.UNAVAILABLE), engine.playback.value)
    }

    @Test
    fun `a start while playing changes the pattern from the next bar without opening the output again`() = runTest {
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        val faster = pattern.copy(bpm = 140)
        engine.start(faster)
        runCurrent()
        assertEquals(listOf(false), output.starts)
        assertEquals(MetronomePlayback.Playing(pattern, pendingPattern = faster), engine.playback.value)
    }

    @Test
    fun `an update keeps counting the bar and one from the next bar counts bars again once it has ended`() = runTest {
        val engine = engine()
        val beats = beatsOf(engine)
        engine.start(pattern)
        runCurrent()
        output.heardFrame = Long.MAX_VALUE
        output.scheduleBeats(from = 0, to = 2)
        engine.update(pattern, fromNextBar = false)
        runCurrent()
        output.scheduleBeats(from = 2, to = 7)
        engine.update(pattern, fromNextBar = true)
        runCurrent()
        output.scheduleBeats(from = 7, to = 10)
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2, 3, 0, 1), beats.map { it.beatIndex })
        assertEquals(listOf(0L, 0L, 0L, 0L, 1L, 1L, 1L, 1L, 0L, 0L), beats.map { it.barIndex })
        assertEquals(MetronomePlayback.Playing(pattern, null), engine.playback.value)
    }

    @Test
    fun `a change from the next bar is pending until its first click is heard`() = runTest {
        val engine = engine()
        val beats = beatsOf(engine)
        val next = MetronomePattern(bpm = 90)
        engine.start(pattern)
        runCurrent()
        output.scheduleBeats(from = 0, to = 2)
        engine.update(next, fromNextBar = true)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, pendingPattern = next), engine.playback.value)
        output.scheduleBeats(from = 2, to = 5)
        output.heardFrame = 3 * BEAT_FRAMES
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, pendingPattern = next), engine.playback.value)
        output.heardFrame = 4 * BEAT_FRAMES
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(next), engine.playback.value)
        assertEquals(listOf(0, 1, 2, 3, 0), beats.map { it.beatIndex })
    }

    @Test
    fun `a tempo stepped while a change waits for the next bar replaces what waits`() = runTest {
        val engine = engine()
        val next = MetronomePattern(bpm = 90)
        val stepped = MetronomePattern(bpm = 95)
        engine.start(pattern)
        runCurrent()
        engine.update(next, fromNextBar = true)
        engine.update(stepped, fromNextBar = false)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, pendingPattern = stepped), engine.playback.value)
    }

    @Test
    fun `a change from the next bar made before the one before it is heard is reported in turn`() = runTest {
        val engine = engine()
        val b = MetronomePattern(bpm = 120, timeSignature = TimeSignature(3, 4))
        val c = MetronomePattern(bpm = 90)
        engine.start(pattern)
        runCurrent()
        output.scheduleBeats(from = 0, to = 3)
        engine.update(b, fromNextBar = true)
        runCurrent()
        output.scheduleBeats(from = 3, to = 5)
        engine.update(c, fromNextBar = true)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, pendingPattern = c), engine.playback.value)
        output.heardFrame = 4 * BEAT_FRAMES
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(b, pendingPattern = c), engine.playback.value)
    }

    @Test
    fun `a lost output stops the click - unless it belongs to an earlier session`() = runTest {
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        val earlier = output.listener!!
        engine.stop()
        engine.start(pattern)
        runCurrent()
        output.playOut()
        advanceTimeBy(RELEASE_STEP_MILLIS)
        earlier.onLost(MetronomeStopReason.OUTPUT_DISCONNECTED)
        earlier.onAudioIssueChanged(MetronomeAudioIssue.WAITING_FOR_GESTURE)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, null), engine.playback.value)
        output.listener!!.onAudioIssueChanged(MetronomeAudioIssue.WAITING_FOR_GESTURE)
        runCurrent()
        assertEquals(MetronomePlayback.Playing(pattern, MetronomeAudioIssue.WAITING_FOR_GESTURE), engine.playback.value)
        output.listener!!.onLost(MetronomeStopReason.OUTPUT_DISCONNECTED)
        runCurrent()
        assertEquals(MetronomeStopReason.OUTPUT_DISCONNECTED, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
    }

    @Test
    fun `a beat is released once the output has played it`() = runTest {
        val engine = engine()
        val beats = beatsOf(engine)
        engine.start(pattern)
        runCurrent()
        output.stream!!.schedule(nowFrame = 0, untilFrame = FakeAudioOutput.SAMPLE_RATE.toLong()) { _, _, _, _ -> }
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(emptyList(), beats)
        output.heardFrame = 0
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(listOf(0), beats.map { it.beatIndex })
        output.heardFrame = FakeAudioOutput.SAMPLE_RATE / 2L
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
        assertEquals(listOf(0, 1), beats.map { it.beatIndex })
        assertEquals(BeatLevel.ACCENT, beats.first().level)
    }

    @Test
    fun `a preview holds the output for a moment after the last one`() = runTest {
        val engine = engine()
        engine.preview(MetronomeSound.CLICK, BeatLevel.ACCENT)
        runCurrent()
        assertEquals(listOf(true), output.starts)
        advanceTimeBy(1_000)
        engine.preview(MetronomeSound.BEEP, BeatLevel.NORMAL)
        runCurrent()
        assertEquals(listOf(true), output.starts)
        advanceTimeBy(1_400)
        runCurrent()
        assertEquals(0, output.stopCount)
        advanceTimeBy(200)
        output.playOut()
        advanceTimeBy(RELEASE_STEP_MILLIS)
        assertEquals(1, output.stopCount)
    }

    @Test
    fun `a start right after a preview keeps playing past the preview’s hold`() = runTest {
        val engine = engine()
        engine.preview(MetronomeSound.CLICK, BeatLevel.ACCENT)
        runCurrent()
        engine.start(pattern)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(listOf(true, false), output.starts)
        assertEquals(1, output.stopCount)
        assertEquals(MetronomePlayback.Playing(pattern, null), engine.playback.value)
    }

    @Test
    fun `a preview while playing sounds nothing of its own and leaves the output open`() = runTest {
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        engine.preview(MetronomeSound.BEEP, BeatLevel.NORMAL)
        advanceTimeBy(5_000)
        runCurrent()
        val clicks = mutableListOf<MetronomeSound>()
        output.stream?.schedule(nowFrame = 0, untilFrame = 0) { _, sound, _, _ -> clicks += sound }
        assertEquals(emptyList(), clicks)
        assertEquals(listOf(false), output.starts)
        assertEquals(0, output.stopCount)
        assertEquals(MetronomePlayback.Playing(pattern, null), engine.playback.value)
    }

    @Test
    fun `a refused preview leaves the click stopped and the next one asks again`() = runTest {
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        val engine = engine()
        engine.preview(MetronomeSound.CLICK, BeatLevel.ACCENT)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        assertEquals(0, output.stopCount)
        engine.preview(MetronomeSound.CLICK, BeatLevel.ACCENT)
        runCurrent()
        assertEquals(listOf(true, true), output.starts)
    }

    @Test
    fun `a stop closes the output once its fade has been heard`() = runTest {
        val engine = engine()
        engine.start(pattern)
        runCurrent()
        engine.stop()
        runCurrent()
        assertEquals(0, output.stopCount)
        output.playOut()
        advanceTimeBy(RELEASE_STEP_MILLIS)
        assertEquals(1, output.stopCount)
        assertEquals(null, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
    }

    @Test
    fun `no beat is released after a stop - however far the output’s position runs`() = runTest {
        val engine = engine()
        val beats = beatsOf(engine)
        engine.start(pattern)
        runCurrent()
        output.scheduleBeats(from = 0, to = 4)
        engine.stop()
        runCurrent()
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(emptyList(), beats)
    }

    @Test
    fun `beats are released when heard without polling every few milliseconds`() = runTest {
        val engine = engine()
        val beatTimes = beatTimesOf(engine)
        engine.start(pattern)
        runCurrent()
        output.clock = { testScheduler.currentTime * FakeAudioOutput.SAMPLE_RATE / 1_000 }
        feedOnVirtualTime()
        advanceTimeBy(PLAYED_MILLIS)
        runCurrent()
        assertTrue(beatTimes.size >= (PLAYED_MILLIS / BEAT_MILLIS).toInt())
        beatTimes.forEachIndexed { index, time ->
            val heardAt = index * BEAT_MILLIS
            assertTrue(time in heardAt..heardAt + POLL_MILLIS, "Beat $index heard at $heardAt was released at $time.")
        }
        assertTrue(output.heardFrameCalls < 800, "The position was read ${output.heardFrameCalls} times.")
    }

    @Test
    fun `a position that moves in steps releases a beat within a poll of the step that passes it`() = runTest {
        val engine = engine()
        val beatTimes = beatTimesOf(engine)
        engine.start(pattern)
        runCurrent()
        val steppedFrameAt = { millis: Long -> millis * FakeAudioOutput.SAMPLE_RATE / 1_000 / STEP_FRAMES * STEP_FRAMES }
        output.clock = { steppedFrameAt(testScheduler.currentTime) }
        feedOnVirtualTime()
        advanceTimeBy(PLAYED_MILLIS)
        runCurrent()
        assertTrue(beatTimes.size >= (PLAYED_MILLIS / BEAT_MILLIS).toInt())
        beatTimes.forEachIndexed { index, time ->
            val frame = index * BEAT_FRAMES
            var steppedPastAt = 0L
            while (steppedFrameAt(steppedPastAt) < frame) steppedPastAt++
            assertTrue(time in steppedPastAt..steppedPastAt + POLL_MILLIS, "Beat $index heard at $steppedPastAt was released at $time.")
        }
    }

    private fun TestScope.beatTimesOf(engine: MetronomeEngine) = mutableListOf<Long>().also { times ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.collect { times += testScheduler.currentTime } }
    }

    /** Keeps the output's queue a queue's depth ahead of its position once a chunk, the way [SilentAudioOutput] does. */
    private fun TestScope.feedOnVirtualTime() = backgroundScope.launch {
        while (true) {
            val now = output.clock!!.invoke()
            output.stream!!.schedule(nowFrame = now, untilFrame = now + AudioOutput.queuedFrames(FakeAudioOutput.SAMPLE_RATE)) { _, _, _, _ -> }
            delay((AudioOutput.CHUNK_SECONDS * 1000).toLong())
        }
    }

    private fun TestScope.beatsOf(engine: MetronomeEngine) = mutableListOf<MetronomeBeat>().also { beats ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.toList(beats) }
    }

    /** Has the output take the ticks of beats [from] to [to] (exclusive) of [pattern], the way a pull of its queue would. */
    private fun FakeAudioOutput.scheduleBeats(from: Int, to: Int) =
        stream!!.schedule(nowFrame = from * BEAT_FRAMES, untilFrame = to * BEAT_FRAMES) { _, _, _, _ -> }

    @Test
    fun `a backing that fails to render stops the click with a reason instead of crashing`() = runTest {
        val engine = engine(createRenderer = ::FailingRenderer)
        engine.start(pattern.copy(accompaniment = hiHats(0).copy(referencePitch = FailingRenderer.FAILING_PITCH)))
        runCurrent()
        assertEquals(MetronomeStopReason.OUTPUT_FAILED, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
    }

    @Test
    fun `a failed render mid-play fades and stops the session`() = runTest {
        val engine = engine(createRenderer = ::FailingRenderer)
        engine.start(pattern.copy(accompaniment = hiHats(0)))
        runCurrent()
        engine.update(pattern.copy(accompaniment = hiHats(0).copy(referencePitch = FailingRenderer.FAILING_PITCH)), fromNextBar = false)
        runCurrent()
        assertEquals(MetronomeStopReason.OUTPUT_FAILED, assertIs<MetronomePlayback.Stopped>(engine.playback.value).reason)
        assertEquals(0, output.stopCount, "The output closed before its fade was heard.")
        output.playOut()
        advanceTimeBy(RELEASE_STEP_MILLIS)
        assertEquals(1, output.stopCount)
    }

    /** A renderer that throws for an accompaniment at [FAILING_PITCH], as one running out of memory would. */
    private class FailingRenderer(sampleRate: Int) : AccompanimentRenderer(sampleRate) {
        override fun loopOf(pattern: MetronomePattern) =
            if (pattern.accompaniment?.referencePitch == FAILING_PITCH) throw IllegalStateException("Out of memory") else super.loopOf(pattern)

        override suspend fun loopOfInSteps(pattern: MetronomePattern, isCurrent: () -> Boolean) =
            if (pattern.accompaniment?.referencePitch == FAILING_PITCH) throw IllegalStateException("Out of memory") else super.loopOfInSteps(pattern, isCurrent)

        companion object {
            const val FAILING_PITCH = 441
        }
    }

    private companion object {
        const val RELEASE_STEP_MILLIS = 21L
        const val BEAT_FRAMES = FakeAudioOutput.SAMPLE_RATE / 2L
        const val BEAT_MILLIS = 500L
        const val PLAYED_MILLIS = 10_000L
        const val POLL_MILLIS = 5L
        const val STEP_FRAMES = 1_024L
    }
}
