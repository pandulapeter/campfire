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

import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import kotlin.js.Promise
import kotlin.math.abs
import kotlin.math.exp
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The backing's ramps on an `OfflineAudioContext`, which no autoplay policy holds back and which renders the same every
 * time: a buffer of ones played through a hit's gain node renders that gain, so the output is the gain curve itself.
 */
class WebAudioRampsTest {

    @Test
    fun `a backing ending under a held hit damps it over its release from there`() = runTest {
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.0, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = 1.5, dampSeconds = 0.4, dampTimeConstant = -1.0, liftDelay = 0.0)
            ringOutWebBacking(time = 0.5)
        }
        assertFollows(samples, from = 0.0, until = 2.0) { time -> if (time <= 0.5) 1.0 else maxOf(0.0, 1 - (time - 0.5) / 0.4) }
    }

    @Test
    fun `a backing ending halfway through a hit’s release leaves it on its release`() = runTest {
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.0, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = 0.5, dampSeconds = 1.0, dampTimeConstant = -1.0, liftDelay = 0.0)
            ringOutWebBacking(time = 1.0)
        }
        assertFollows(samples, from = 0.0, until = 2.0) { time -> if (time <= 0.5) 1.0 else maxOf(0.0, 1 - (time - 0.5)) }
    }

    @Test
    fun `a backing ending under a room has it die away from its delay on and fade out at its cut`() = runTest {
        val timeConstant = 0.5
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.0, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = -1.0, dampSeconds = 1.0, dampTimeConstant = timeConstant, liftDelay = 0.1, fadeSeconds = 0.25)
            ringOutWebBacking(time = 0.4, fadeSeconds = 0.25)
        }
        val fadeLevel = exp(-(1.25 - 0.5) / timeConstant)
        assertFollows(samples, from = 0.0, until = 2.0) { time ->
            when {
                time <= 0.5 -> 1.0
                time <= 1.25 -> exp(-(time - 0.5) / timeConstant)
                else -> maxOf(0.0, fadeLevel * (1.5 - time) / 0.25)
            }
        }
    }

    @Test
    fun `a backing ending under a drum lets it sound its own length and stops one not yet struck`() = runTest {
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.0, gain = 0.5, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = -1.0, dampSeconds = 0.0, dampTimeConstant = -1.0, liftDelay = -1.0)
            playBacking(key = ONES, time = 1.0, offset = 0.0, gain = 0.5, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = -1.0, dampSeconds = 0.0, dampTimeConstant = -1.0, liftDelay = -1.0)
            ringOutWebBacking(time = 0.5)
        }
        assertFollows(samples, from = 0.0, until = 2.0) { 0.5 }
    }

    @Test
    fun `a closed hat cutting a sound mid-release ramps it down from where the release has reached`() = runTest {
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.0, gain = 1.0, cutsOpenHat = false, isOpenHat = true, cutSeconds = 0.0, dampAt = -1.0, dampSeconds = 0.5, dampTimeConstant = -1.0, liftDelay = 0.0)
            ringOutWebBacking(time = 0.5)
            playBacking(key = ZEROS, time = 0.75, offset = 0.0, gain = 1.0, cutsOpenHat = true, isOpenHat = false, cutSeconds = 0.1, dampAt = -1.0, dampSeconds = 0.0, dampTimeConstant = -1.0, liftDelay = -1.0)
        }
        assertRampedDown(samples, rampAt = 0.75, rampSeconds = 0.1) { time -> if (time <= 0.5) 1.0 else 1 - (time - 0.5) / 0.5 }
    }

    @Test
    fun `a stop’s fade under a ringing out goes on from the level the ringing out has reached`() = runTest {
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.0, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = -1.0, dampSeconds = 0.0, dampTimeConstant = -1.0, liftDelay = -1.0)
            val silentAt = ringOutWebOutput(time = 0.5, limitSeconds = 1.0, fadeSeconds = 0.02)
            assertTrue(abs(silentAt - 1.5) < TOLERANCE, "The ringing out is taken to end at $silentAt")
            fadeOutWebOutput(time = 1.0, fadeSeconds = 0.2)
        }
        assertFollows(samples, from = 0.0, until = 2.0) { time ->
            when {
                time <= 0.5 -> 1.0
                time <= 1.0 -> 1 - (time - 0.5)
                else -> maxOf(0.0, 0.5 * (1 - (time - 1.0) / 0.2))
            }
        }
    }

    @Test
    fun `a late pad enters from silence without a step`() = runTest {
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.5, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = 1.5, dampSeconds = 0.4, dampTimeConstant = -1.0, liftDelay = 0.0)
        }
        assertTrue(samples.take(SAMPLE_RATE / 2).all { it == 0.0 }, "The pad sounds before it is started")
        val largestStep = samples.zipWithNext { previous, next -> next - previous }.max()
        assertTrue(largestStep <= 1.0 / (0.005 * SAMPLE_RATE) + TOLERANCE, "The pad enters with a step of $largestStep")
    }

    @Test
    fun `a hit started late in its release never rises above the release’s line`() = runTest {
        val release = { time: Double -> if (time <= 0.2) 1.0 else 1 - (time - 0.2) }
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.5, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = 0.2, dampSeconds = 1.0, dampTimeConstant = -1.0, liftDelay = 0.0)
        }
        assertFollows(samples, from = 0.505, until = 1.2, curve = release)
        assertTrue(samples.all { it <= 1 - (0.505 - 0.2) + TOLERANCE }, "The hit rises above where its release had reached")
    }

    @Test
    fun `a room started late in its decay follows the room’s curve to its tail fade`() = runTest {
        val timeConstant = 0.5
        val samples = render {
            playBacking(key = ONES, time = 0.0, offset = 0.5, gain = 1.0, cutsOpenHat = false, isOpenHat = false, cutSeconds = 0.0, dampAt = 0.2, dampSeconds = 1.0, dampTimeConstant = timeConstant, liftDelay = 0.1, fadeSeconds = 0.25)
        }
        val fadeLevel = exp(-(0.95 - 0.2) / timeConstant)
        assertFollows(samples, from = 0.505, until = 1.2) { time -> if (time <= 0.95) exp(-(time - 0.2) / timeConstant) else fadeLevel * (1.2 - time) / 0.25 }
    }

    /** Asserts that [samples] are on [curve] from [from] until [until] seconds. */
    private fun assertFollows(samples: List<Double>, from: Double, until: Double, curve: (time: Double) -> Double) {
        ((from * SAMPLE_RATE).toInt() until (until * SAMPLE_RATE).toInt()).forEach { index ->
            val time = index.toDouble() / SAMPLE_RATE
            assertTrue(abs(samples[index] - curve(time)) <= FOLLOWING_TOLERANCE, "The gain is ${samples[index]} at $time s, off its curve's ${curve(time)}")
        }
    }

    /** Renders what [schedule] plays on a fresh offline context of [SECONDS], with a buffer of ones and one of zeros. */
    private suspend fun render(schedule: () -> Unit): List<Double> = withMetronomeFieldsRestored {
        openOfflineContext(SAMPLE_RATE, SECONDS)
        schedule()
        val rendered = renderOffline().await<JsAny>()
        List(SAMPLE_RATE * SECONDS) { renderedSampleAt(rendered, it) }
    }

    /**
     * Asserts that [samples] never rise above the [curve] the gain followed up to [rampAt], nor after it above the line
     * from where that curve had reached down to silence over [rampSeconds].
     */
    private fun assertRampedDown(samples: List<Double>, rampAt: Double, rampSeconds: Double, curve: (time: Double) -> Double) {
        val rampLevel = curve(rampAt)
        samples.forEachIndexed { index, sample ->
            val time = index.toDouble() / SAMPLE_RATE
            val line = if (time <= rampAt) curve(time) else rampLevel * (1 - (time - rampAt) / rampSeconds)
            assertTrue(sample <= maxOf(0.0, line) + TOLERANCE, "The gain is $sample at $time s, above its line's $line")
        }
    }

    private companion object {
        const val SAMPLE_RATE = 8000
        const val SECONDS = 2
        const val TOLERANCE = 0.002
        const val FOLLOWING_TOLERANCE = 0.01
        const val ONES = "ones"
        const val ZEROS = "zeros"
    }
}

private fun openOfflineContext(sampleRate: Int, seconds: Int): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        metronome.context = new OfflineAudioContext(1, sampleRate * seconds, sampleRate);
        metronome.master = metronome.context.createGain();
        metronome.master.connect(metronome.context.destination);
        metronome.backing = [];
        var ones = metronome.context.createBuffer(1, sampleRate * seconds, sampleRate);
        ones.getChannelData(0).fill(1);
        metronome.buffers = { ones: ones, zeros: metronome.context.createBuffer(1, sampleRate * seconds, sampleRate) };
    }"""
)

private fun renderOffline(): Promise<JsAny> = js("window.__campfireMetronome.context.startRendering().then(function (buffer) { return buffer.getChannelData(0); })")

private fun renderedSampleAt(rendered: JsAny, index: Int): Double = js("rendered[index]")
