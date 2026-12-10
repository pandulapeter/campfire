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
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ClickStreamTest {

    private val events = mutableListOf<String>()
    private val sink = object : SoundSink {
        override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) = Unit

        override fun prepare(sounds: Collection<RenderedSound>) {
            events += "prepare ${sounds.map { it.id }.sorted()}"
        }
    }

    /** Pulls the first click out, so that a change from the next bar waits for the bar line. */
    private fun ClickStream.pull() = schedule(clock = { events += "clock"; 1L }, aheadFrames = 0, hitLeadFrames = 0, sink = sink)

    @Test
    fun `an output is handed every sound that may still play before the clock is read`() = runTest {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0))
        val stream = ClickStream(SAMPLE_RATE, pattern)
        stream.prepare(sink)
        stream.pull()
        // A bar change waits: the loop playing and the one coming in may both still place hits.
        stream.update(pattern.copy(accompaniment = hiHats(0).withHat(46)), barChangeId = 1)
        stream.renderUpdate(isLive = { true })
        stream.pull()
        // Another bar change before the bar line replaces the one waiting, whose sounds are let go.
        stream.update(pattern.copy(accompaniment = hiHats(0).withHat(36)), barChangeId = 2)
        stream.renderUpdate(isLive = { true })
        stream.pull()
        stream.pull()
        assertEquals(listOf("prepare [0]", "clock", "prepare [0, 1]", "clock", "prepare [0, 2]", "clock", "clock"), events)
    }

    @Test
    fun `changes queued faster than they render render only the latest and keep the change from the next bar`() = runTest {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0))
        val stream = ClickStream(SAMPLE_RATE, pattern)
        stream.prepare(sink)
        stream.pull()
        stream.update(pattern.copy(accompaniment = hiHats(0).withHat(46)), barChangeId = 1)
        stream.update(pattern.copy(bpm = 100, accompaniment = hiHats(0).withHat(36)), barChangeId = null)
        stream.renderUpdate(isLive = { true })
        stream.renderUpdate(isLive = { true })
        // Only the kick was rendered, and the bar change keeps it waiting for the bar line: the clicks of the first bar
        // keep their tempo.
        val ticks = generateSequence { stream.renderedTicks.tryReceive().getOrNull() }.toList()
        stream.schedule(nowFrame = 1, untilFrame = SAMPLE_RATE * 2L, sink = sink)
        val frames = ticks + generateSequence { stream.renderedTicks.tryReceive().getOrNull() }.toList()
        assertEquals(listOf("prepare [0]", "clock", "prepare [0, 1]"), events)
        assertEquals(listOf(0L, 24_000L, 48_000L, 72_000L), frames.map { it.frame })
        assertEquals(listOf(null, null, null, null), frames.map { it.barChangeId })
    }

    @Test
    fun `a change made while another renders abandons that render and keeps its change from the next bar`() = runTest {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0))
        val stream = ClickStream(SAMPLE_RATE, pattern)
        stream.prepare(sink)
        stream.pull()
        stream.update(pattern.copy(accompaniment = hiHats(0).withHats(46, 36)), barChangeId = 1)
        var checks = 0
        // The second check comes after the first sound: the newer change arrives between the two, as an engine call would.
        stream.renderUpdate(isLive = { true.also { if (++checks == 2) stream.update(pattern.copy(accompaniment = hiHats(0).withHat(38)), barChangeId = null) } })
        stream.pull()
        stream.renderUpdate(isLive = { true })
        val ticks = generateSequence { stream.renderedTicks.tryReceive().getOrNull() }.toList()
        stream.schedule(nowFrame = 1, untilFrame = SAMPLE_RATE * 3L, sink = sink)
        val frames = ticks + generateSequence { stream.renderedTicks.tryReceive().getOrNull() }.toList()
        // Nothing was handed on for the abandoned render; the latest change waits for the bar line the first one named.
        assertEquals(listOf("prepare [0]", "clock", "clock", "prepare [0, 2]"), events)
        assertEquals(1, frames.single { it.frame == 4 * BEAT_FRAMES }.barChangeId)
    }

    private fun Accompaniment.withHats(vararg keys: Int) = copy(
        tracks = keys.map { key -> tracks.single().let { track -> track.copy(hits = track.hits.map { it.copy(hit = it.hit.copy(notes = listOf(key))) }) } },
    )

    private fun Accompaniment.withHat(key: Int) =
        copy(tracks = tracks.map { track -> track.copy(hits = track.hits.map { it.copy(hit = it.hit.copy(notes = listOf(key))) }) })

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val BEAT_FRAMES = SAMPLE_RATE / 2L
    }
}
