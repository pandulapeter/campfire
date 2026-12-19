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

import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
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
import kotlin.test.assertNull

class MetronomePlayedOnceTest {

    private val output = FakeAudioOutput()
    private val song = MetronomePattern(bpm = 120, accompaniment = hiHats(0, 4 * 480, bars = 2).copy(isPlayedOnce = true))

    private fun TestScope.engine() = MetronomeEngine(
        output = output,
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        createSilentOutput = { FakeAudioOutput() },
        createRenderer = { AccompanimentRenderer(it, testScheduler.timeSource) },
    )

    /** Has everything pulled so far heard, and lets the engine release it. */
    private fun TestScope.hearAll() {
        output.heardFrame = Long.MAX_VALUE
        advanceTimeBy(RELEASE_STEP_MILLIS)
        runCurrent()
    }

    @Test
    fun `a backing played once with its clicks off stops the click as its last bar line is heard and counts it first`() = runTest {
        val engine = engine()
        val beats = mutableListOf<MetronomeBeat>()
        val endsAtStop = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.toList(beats) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.playback.collect { if (it is MetronomePlayback.Stopped) endsAtStop += engine.accompanimentEnds.value }
        }
        engine.start(song.copy(isClickSounding = false))
        runCurrent()
        val played = output.pull(fromBeat = 0, toBeat = 12)
        hearAll()
        val after = output.pull(fromBeat = 12, toBeat = 16)
        assertEquals(listOf(0L, 4 * BEAT_FRAMES), played.hits)
        assertIs<MetronomePlayback.Stopped>(engine.playback.value)
        assertEquals(1, engine.accompanimentEnds.value)
        assertEquals(listOf(0, 1), endsAtStop)
        // The bar line it ends at is not a beat of anybody's: nothing after the loop's last bar is released.
        assertEquals(List(4) { 0 } + List(4) { 1 }, beats.map { it.accompanimentBar })
        // Ended as a stop ends a session: everything rung out from the next frame rendered, nothing more placed.
        assertEquals(listOf(12 * BEAT_FRAMES), after.fadesOfAll)
        assertEquals(emptyList(), after.clicks + after.hits)
    }

    @Test
    fun `a backing played once with its clicks sounding leaves them playing on without the loop`() = runTest {
        val engine = engine()
        val beats = mutableListOf<MetronomeBeat>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.beats.toList(beats) }
        engine.start(song)
        runCurrent()
        val played = output.pull(fromBeat = 0, toBeat = 10)
        hearAll()
        val after = output.pull(fromBeat = 10, toBeat = 16)
        val playing = assertIs<MetronomePlayback.Playing>(engine.playback.value)
        assertNull(playing.pattern.accompaniment)
        assertEquals(1, engine.accompanimentEnds.value)
        assertEquals(listOf(0L, 4 * BEAT_FRAMES), played.hits)
        assertEquals((0 until 10).map { it * BEAT_FRAMES }, played.clicks)
        assertEquals(List(4) { 0 } + List(4) { 1 } + List(2) { null }, beats.map { it.accompanimentBar })
        // As after a stop of the backing alone: the loop faded from the next frame rendered, the clicks going on.
        assertEquals(listOf(10 * BEAT_FRAMES), after.fades)
        assertEquals((10 until 16).map { it * BEAT_FRAMES }, after.clicks)
        assertEquals(emptyList(), after.hits)
    }

    @Test
    fun `a backing played once keeps ending after an update from the next beat`() = runTest {
        val engine = engine()
        engine.start(song.copy(isClickSounding = false))
        runCurrent()
        val first = output.pull(fromBeat = 0, toBeat = 5)
        engine.update(song.copy(isClickSounding = false, accompaniment = song.accompaniment!!.copy(referencePitch = 432)), fromNextBar = false)
        runCurrent()
        val rest = output.pull(fromBeat = 5, toBeat = 16)
        hearAll()
        assertEquals(listOf(0L, 4 * BEAT_FRAMES), first.hits + rest.hits)
        assertIs<MetronomePlayback.Stopped>(engine.playback.value)
        assertEquals(1, engine.accompanimentEnds.value)
    }

    @Test
    fun `a section pressed once the end of a backing played once is rendered plays it from the bar line after`() = runTest {
        val engine = engine()
        engine.start(song.copy(isClickSounding = false))
        runCurrent()
        // The bar line the loop ends at is rendered, a queue's depth before it is heard, when the press arrives.
        val played = output.pull(fromBeat = 0, toBeat = 9)
        engine.update(song.copy(isClickSounding = false, accompaniment = song.accompaniment!!.copy(startBar = 1)), fromNextBar = true)
        runCurrent()
        hearAll()
        val moved = output.pull(fromBeat = 9, toBeat = 17)
        val stillPlaying = engine.playback.value
        hearAll()
        val after = output.pull(fromBeat = 17, toBeat = 20)
        assertIs<MetronomePlayback.Playing>(stillPlaying)
        assertEquals(listOf(0L, 4 * BEAT_FRAMES), played.hits)
        // A bar with nothing of the loop, then its bar 1 from the bar line after the one rendered, to its own end.
        assertEquals(listOf(12 * BEAT_FRAMES), moved.hits)
        assertEquals(listOf(17 * BEAT_FRAMES), after.fadesOfAll)
        assertEquals(1, engine.accompanimentEnds.value)
        assertIs<MetronomePlayback.Stopped>(engine.playback.value)
    }

    @Test
    fun `a backing played once edited shorter than the bar heard ends at the next beat`() = runTest {
        val engine = engine()
        val longer = song.copy(isClickSounding = false, accompaniment = hiHats(0, 4 * 480, 8 * 480, bars = 3).copy(isPlayedOnce = true))
        engine.start(longer)
        runCurrent()
        val played = output.pull(fromBeat = 0, toBeat = 9)
        engine.update(song.copy(isClickSounding = false), fromNextBar = false)
        runCurrent()
        val edited = output.pull(fromBeat = 9, toBeat = 10)
        hearAll()
        val after = output.pull(fromBeat = 10, toBeat = 16)
        assertEquals(listOf(0L, 4 * BEAT_FRAMES, 8 * BEAT_FRAMES), played.hits)
        assertEquals(emptyList(), edited.hits)
        assertEquals(listOf(10 * BEAT_FRAMES), after.fadesOfAll)
        assertEquals(emptyList(), after.hits)
        assertEquals(1, engine.accompanimentEnds.value)
        assertIs<MetronomePlayback.Stopped>(engine.playback.value)
    }

    @Test
    fun `a backing not played once goes round and is never counted as ended`() = runTest {
        val engine = engine()
        engine.start(song.copy(accompaniment = song.accompaniment!!.copy(isPlayedOnce = false), isClickSounding = false))
        runCurrent()
        val played = output.pull(fromBeat = 0, toBeat = 12)
        hearAll()
        assertEquals(listOf(0L, 4 * BEAT_FRAMES, 8 * BEAT_FRAMES), played.hits)
        assertIs<MetronomePlayback.Playing>(engine.playback.value)
        assertEquals(0, engine.accompanimentEnds.value)
    }

    /** What the stream handed an output in one pull: its clicks, its hits, its fades of the backing, and of everything. */
    private class Pulled(
        val clicks: List<Long>,
        val hits: List<Long>,
        val fades: List<Long>,
        val fadesOfAll: List<Long>,
    )

    private fun FakeAudioOutput.pull(fromBeat: Int, toBeat: Int): Pulled {
        val clicks = mutableListOf<Long>()
        val hits = mutableListOf<Long>()
        val fades = mutableListOf<Long>()
        val fadesOfAll = mutableListOf<Long>()
        stream!!.schedule(nowFrame = fromBeat * BEAT_FRAMES, untilFrame = toBeat * BEAT_FRAMES, sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) {
                clicks += frame
            }

            override fun accompaniment(frame: Long, sound: RenderedSound, gain: Float, dampFrames: Int?) {
                hits += frame
            }

            override fun ringOutAccompaniment(frame: Long) {
                fades += frame
            }

            override fun ringOutAll(frame: Long, limitFrames: Int): Long {
                fadesOfAll += frame
                return frame
            }
        })
        return Pulled(clicks, hits, fades, fadesOfAll)
    }

    private companion object {
        const val BEAT_FRAMES = FakeAudioOutput.SAMPLE_RATE / 2L
        const val RELEASE_STEP_MILLIS = 21L
    }
}
