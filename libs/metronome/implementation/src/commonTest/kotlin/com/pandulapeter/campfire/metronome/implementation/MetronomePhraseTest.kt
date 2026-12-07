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

import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MetronomePhraseTest {

    private val output = FakeAudioOutput()
    private val hits = listOf(
        PhraseHit(atMillis = 0, hit = InstrumentHit(notes = listOf(60), durationMillis = 200)),
        PhraseHit(atMillis = 500, hit = InstrumentHit(notes = listOf(64, 67), durationMillis = 200)),
    )

    /** In the background scope, since the loop that releases what is heard never idles: time is advanced by amounts. */
    private fun TestScope.engine() = MetronomeEngine(
        output = output,
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        createSilentOutput = { FakeAudioOutput() },
    )

    @Test
    fun `a phrase with the click stopped takes the output as a preview does and hands it every hit`() = runTest {
        val engine = engine()
        engine.play(hits, referencePitch = 440)
        runCurrent()
        assertEquals(listOf(true), output.starts)
        assertEquals(PhrasePlayback.Playing(cuedHit = -1), engine.phrase.value)
        assertEquals(listOf(0L, FRAMES_PER_SECOND / 2), scheduledHitFrames())
    }

    @Test
    fun `each hit is cued its lead before it is heard and the phrase ends once all of it has played`() = runTest {
        val engine = engine()
        engine.play(hits, referencePitch = 440, cueLeadMillis = 100)
        runCurrent()
        scheduledHitFrames()
        output.heardFrame = 0
        advanceTimeBy(10)
        assertEquals(PhrasePlayback.Playing(cuedHit = 0), engine.phrase.value)
        output.heardFrame = FRAMES_PER_SECOND * 4 / 10
        advanceTimeBy(30)
        assertEquals(PhrasePlayback.Playing(cuedHit = 1), engine.phrase.value)
        output.heardFrame = FRAMES_PER_SECOND
        advanceTimeBy(30)
        assertEquals(null, (engine.phrase.value as PhrasePlayback.Stopped).reason)
        assertEquals(0, output.stopCount)
        advanceTimeBy(2_000)
        assertEquals(1, output.stopCount)
    }

    @Test
    fun `a stopped phrase fades out and none of its later hits is cued`() = runTest {
        val engine = engine()
        engine.play(hits, referencePitch = 440)
        runCurrent()
        scheduledHitFrames()
        engine.stopPhrase()
        runCurrent()
        var fades = 0
        output.stream!!.schedule(nowFrame = 0, untilFrame = 0, sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) = Unit

            override fun fadeOutHits() {
                fades++
            }
        })
        output.heardFrame = FRAMES_PER_SECOND
        advanceTimeBy(30)
        assertEquals(1, fades)
        assertEquals(null, (engine.phrase.value as PhrasePlayback.Stopped).reason)
    }

    @Test
    fun `a phrase over a playing click shares its output and plays on when the click stops`() = runTest {
        val engine = engine()
        engine.start(MetronomePattern(bpm = 120))
        runCurrent()
        engine.play(hits, referencePitch = 440)
        runCurrent()
        engine.stop()
        runCurrent()
        assertEquals(listOf(false), output.starts)
        assertEquals(0, output.stopCount)
        assertEquals(MetronomePlayback.Stopped(), engine.playback.value)
        assertEquals(PhrasePlayback.Playing(), engine.phrase.value)
    }

    @Test
    fun `a second refusal is told as the first was`() = runTest {
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        val engine = engine()
        val endings = mutableListOf<PhrasePlayback>()
        backgroundScope.launch { engine.phrase.collect { endings += it } }
        runCurrent()
        repeat(2) {
            engine.play(hits, referencePitch = 440)
            runCurrent()
        }
        assertEquals(listOf(null, MetronomeStopReason.AUDIO_REFUSED, MetronomeStopReason.AUDIO_REFUSED), endings.map { (it as PhrasePlayback.Stopped).reason })
    }

    @Test
    fun `a refused output ends the phrase with its reason`() = runTest {
        output.result = AudioOutputStart.Refused(MetronomeStopReason.AUDIO_REFUSED)
        val engine = engine()
        engine.play(hits, referencePitch = 440)
        runCurrent()
        assertEquals(MetronomeStopReason.AUDIO_REFUSED, (engine.phrase.value as PhrasePlayback.Stopped).reason)
    }

    /** Lets the stream hand the phrase over from frame zero, and answers the frames its hits were placed at. */
    private fun scheduledHitFrames() = mutableListOf<Long>().also { frames ->
        output.stream!!.schedule(nowFrame = 0, untilFrame = 0, sink = object : SoundSink {
            override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) = Unit

            override fun hits(frame: Long, hits: List<RenderedHit>) {
                hits.forEach { frames += frame + it.offsetFrames }
            }
        })
    }

    private companion object {
        const val FRAMES_PER_SECOND = FakeAudioOutput.SAMPLE_RATE.toLong()
    }
}
