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
import kotlin.test.Test
import kotlin.test.assertTrue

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

    private object IgnoringListener : AudioOutputListener {
        override fun onLost(reason: MetronomeStopReason) = Unit

        override fun onAudioIssueChanged(issue: MetronomeAudioIssue?) = Unit
    }

    private companion object {
        const val BEATS = 2
        const val WAIT_MILLIS = 1500L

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

private fun currentContextTime(): Double = js("window.__campfireMetronome.context.currentTime")

private fun closeCurrentContext(): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        if (metronome.context) metronome.context.close().catch(function () {});
        metronome.context = null;
    }"""
)
