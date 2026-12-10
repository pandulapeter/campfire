/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomeAudioIssue
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * The web output on a real `AudioContext`, which headless Chrome runs only when launched without its autoplay policy
 * (`gradle/karma.config.d/audio.js`). `metronome-timer.js` is not served to the tests: a fake timer stands in for it.
 */
class WebAudioOutputTest {

    @Test
    fun `the web output keeps scheduling beats past a damped guitar hit`() = runTest {
        withMetronomeFieldsRestored {
            installFakeTimer()
            val output = WebAudioOutput()
            var stream: ClickStream? = null
            try {
                output.start(
                    isPreview = false,
                    createStream = { sampleRate -> ClickStream(sampleRate, PATTERN).also { stream = it } },
                    listener = IgnoringListener,
                )
                val startedAt = currentContextTime()
                withContext(Dispatchers.Default) { delay(WAIT_MILLIS) }
                // A browser that never runs the context would leave nothing scheduled past the first moment, and the
                // test would fail on the count below for a reason that has nothing to do with it.
                assertTrue(currentContextTime() > startedAt, "The AudioContext's clock never moved: the browser plays no audio")
                val ticks = generateSequence { stream?.renderedTicks?.tryReceive()?.getOrNull() }.count()
                assertTrue(ticks >= 2 * BEATS, "Only $ticks ticks were scheduled")
            } finally {
                output.stop()
                closeCurrentContext()
            }
        }
    }

    @Test
    fun `the web clock starts at the first schedule however long the page takes to give it a turn`() = runTest {
        withMetronomeFieldsRestored {
            installFakeTimer()
            val output = WebAudioOutput()
            var sampleRate = 0
            try {
                output.start(isPreview = false, createStream = { rate -> ClickStream(rate, PATTERN).also { sampleRate = rate } }, listener = IgnoringListener)
                assertEquals(-1L, output.heardFrame(), "A frame was heard before the first beats were scheduled")
                // The page busy for a long first frame after the start: the context's own time may not move within one
                // task, so the wait is measured by the page's clock.
                holdThePage(millis = 100.0)
                withContext(Dispatchers.Default) { delay(1) }
                val heard = output.heardFrame()
                assertTrue(heard <= sampleRate * HEARD_AFTER_FIRST_SCHEDULE_MILLIS / 1_000, "$heard frames were heard by the first schedule")
            } finally {
                output.stop()
                closeCurrentContext()
            }
        }
    }

    @Test
    fun `a web context suspended under a playing click stops it as interrupted`() = runTest {
        withMetronomeFieldsRestored {
            installFakeTimer()
            val output = WebAudioOutput()
            val listener = RecordingListener()
            try {
                output.start(isPreview = false, createStream = { ClickStream(it, MetronomePattern(bpm = 120)) }, listener = listener)
                awaitClockMoving()
                suspendCurrentContext()
                withContext(Dispatchers.Default) { delay(200) }
                assertEquals(listOf(MetronomeStopReason.AUDIO_INTERRUPTED), listener.lost)
            } finally {
                output.stop()
                closeCurrentContext()
            }
        }
    }

    @Test
    fun `a web session started straight after a stop is not taken as interrupted`() = runTest {
        withMetronomeFieldsRestored {
            installFakeTimer()
            val output = WebAudioOutput()
            val listener = RecordingListener()
            try {
                output.start(isPreview = false, createStream = { ClickStream(it, MetronomePattern(bpm = 120)) }, listener = listener)
                awaitClockMoving()
                output.stop()
                output.start(isPreview = false, createStream = { ClickStream(it, MetronomePattern(bpm = 120)) }, listener = listener)
                withContext(Dispatchers.Default) { delay(300) }
                val time = currentContextTime()
                withContext(Dispatchers.Default) { delay(100) }
                assertEquals(emptyList(), listener.lost)
                assertTrue(currentContextTime() > time, "The second session's clock stands still")
            } finally {
                output.stop()
                closeCurrentContext()
            }
        }
    }

    @Test
    fun `a sound copied into a web buffer reads back within one 16-bit step`() = runTest {
        // Every 16-bit value, the unpaired surrogates among them, and a little past full scale on either side.
        val samples = FloatArray(0x10000 + 2) { (it - 0x8001).toFloat() / Short.MAX_VALUE }
        withMetronomeFieldsRestored {
            openOfflineContext()
            loadVoice(KEY, samples.toSoundSamples())
            samples.forEachIndexed { index, sample ->
                val read = bufferSampleAt(KEY, index)
                assertTrue(abs(read - sample.coerceIn(-1f, 1f)) <= 1.0 / Short.MAX_VALUE, "Sample $index reads back as $read, not $sample")
            }
        }
    }

    @Test
    fun `copying a backing loop of seven million samples into web buffers is timed`() = runTest {
        // A 12-chord loop of six tracks at 120 bpm: what step 2 of the copy (yielding between sounds) is gated on. A
        // measurement, not a bound: the machine sets the time.
        val sound = FloatArray(SOUND_SAMPLES) { (it % 200 - 100) / 100f }.toSoundSamples()
        withMetronomeFieldsRestored {
            openOfflineContext()
            val start = TimeSource.Monotonic.markNow()
            repeat(LOOP_SAMPLES / SOUND_SAMPLES) { loadVoice("$KEY-$it", sound) }
            println("Copied ${LOOP_SAMPLES / SOUND_SAMPLES * SOUND_SAMPLES} samples into web buffers in ${start.elapsedNow()}")
        }
    }

    /** Waits for the context's clock to move, as it does once the context runs, failing after two seconds. */
    private suspend fun awaitClockMoving() {
        val start = TimeSource.Monotonic.markNow()
        while (currentContextTime() <= 0.0) {
            assertTrue(start.elapsedNow().inWholeMilliseconds < 2000, "The AudioContext's clock never moved: the browser plays no audio")
            withContext(Dispatchers.Default) { delay(20) }
        }
    }

    private class RecordingListener : AudioOutputListener {
        val lost = mutableListOf<MetronomeStopReason>()

        override fun onLost(reason: MetronomeStopReason) {
            lost += reason
        }

        override fun onAudioIssueChanged(issue: MetronomeAudioIssue?) = Unit
    }

    private object IgnoringListener : AudioOutputListener {
        override fun onLost(reason: MetronomeStopReason) = Unit

        override fun onAudioIssueChanged(issue: MetronomeAudioIssue?) = Unit
    }

    private companion object {
        const val BEATS = 2
        const val KEY = "test"
        const val SOUND_SAMPLES = 350_000
        const val LOOP_SAMPLES = 7_000_000
        const val WAIT_MILLIS = 1500L
        const val HEARD_AFTER_FIRST_SCHEDULE_MILLIS = 5

        /** Two bars a second, each struck with a guitar chord damped long before the bar ends. */
        val PATTERN = MetronomePattern(
            bpm = 240,
            timeSignature = TimeSignature(BEATS, 4),
            accompaniment = Accompaniment(
                tracks = listOf(
                    AccompanimentTrack(
                        hits = listOf(AccompanimentHit(tick = 0, hit = InstrumentHit(notes = listOf(52, 59, 64), durationMillis = 50, voice = InstrumentVoice.GUITAR))),
                    ),
                ),
                bars = 1,
            ),
        )
    }
}

/** A timer waking the scheduling every 25 ms, as `metronome-timer.js` does from its worker. */
private fun installFakeTimer(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        var interval = 0;
        metronome.timer = {
            postMessage: function (message) {
                clearInterval(interval);
                if (message !== 'start') return;
                interval = setInterval(function () {
                    var waiting = metronome.waiting;
                    metronome.waiting = null;
                    if (waiting) waiting();
                }, 25);
            },
        };
    }"""
)

private fun suspendCurrentContext(): Unit = js("{ window.__campfireMetronome.context.suspend(); }")

private fun holdThePage(millis: Double): Unit = js("{ var end = performance.now() + millis; while (performance.now() < end) {} }")

private fun currentContextTime(): Double = js("window.__campfireMetronome.context.currentTime")

private fun closeCurrentContext(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (metronome.context) metronome.context.close().catch(function () {});
        metronome.context = null;
    }"""
)

/** An offline context to copy into, which no autoplay policy holds back. */
private fun openOfflineContext(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        metronome.context = new OfflineAudioContext(1, 48000, 48000);
        metronome.buffers = {};
    }"""
)

private fun bufferSampleAt(key: String, index: Int): Double = js("window.__campfireMetronome.buffers[key].getChannelData(0)[index]")
