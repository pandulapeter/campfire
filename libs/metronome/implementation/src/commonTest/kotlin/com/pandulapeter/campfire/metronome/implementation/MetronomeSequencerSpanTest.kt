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
import com.pandulapeter.campfire.metronome.api.model.AccompanimentSpan
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.Subdivision
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetronomeSequencerSpanTest {

    private val renderer = AccompanimentRenderer(SAMPLE_RATE)

    private val waltz = TimeSignature(3, 4)

    /** A bar of 4/4 at 120, then a bar of 3/4 at 60. */
    private val spans = listOf(
        AccompanimentSpan(firstBar = 0, timeSignature = TimeSignature.COMMON_TIME, bpm = 120),
        AccompanimentSpan(firstBar = 1, timeSignature = waltz, bpm = 60),
    )

    /** A hi-hat on beat one of either bar and on the off-beat of the waltz bar's first beat; its bar starts four beats in. */
    private val twoBars = hiHats(0, 4 * 480, 4 * 480 + 240, bars = 2).copy(spans = spans)

    private fun sequencer(pattern: MetronomePattern) = MetronomeSequencer(SAMPLE_RATE, pattern, renderer.loopOf(pattern))

    private fun MetronomeSequencer.change(pattern: MetronomePattern, barChangeId: Int?) = update(pattern, barChangeId, renderer.loopOf(pattern))

    private fun pattern(accompaniment: Accompaniment) = MetronomePattern(bpm = 120, accompaniment = accompaniment)

    private fun List<MetronomeSequencer.Tick>.hitFrames() = flatMap { tick -> tick.hits.map { it.frame } }

    @Test
    fun `a span switches the meter and the tempo at its bar line`() {
        val ticks = sequencer(pattern(twoBars)).ticksUntil(240_000L)
        assertEquals(listOf(0L, 24_000L, 48_000L, 72_000L, 96_000L, 144_000L, 192_000L), ticks.map { it.frame })
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 2), ticks.map { it.beatIndex })
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1), ticks.map { it.accompanimentBar })
        assertEquals(listOf(120, 120, 120, 120, 60, 60, 60), ticks.map { it.bpm })
        assertEquals(List(4) { TimeSignature.COMMON_TIME } + List(3) { waltz }, ticks.map { it.timeSignature })
        assertEquals(listOf(BeatLevel.ACCENT, BeatLevel.NORMAL, BeatLevel.NORMAL), ticks.drop(4).map { it.level })
        assertEquals(listOf(0L, 96_000L, 120_000L), ticks.hitFrames())
    }

    @Test
    fun `the last span wraps to the first at the loop’s end`() {
        val sequencer = sequencer(pattern(twoBars))
        // Pulled in pieces that cut through beats and bars, as an output's chunks do.
        val ticks = (1..40).flatMap { sequencer.ticksUntil(it * 9_600L) }.filter { it.frame >= 192_000L }
        assertEquals(listOf(192_000L, 240_000L, 264_000L, 288_000L, 312_000L, 336_000L), ticks.map { it.frame })
        assertEquals(listOf(1, 0, 0, 0, 0, 1), ticks.map { it.accompanimentBar })
        assertEquals(listOf(240_000L, 336_000L, 360_000L), ticks.hitFrames())
        assertEquals(listOf(waltz, TimeSignature.COMMON_TIME), ticks.take(2).map { it.timeSignature })
    }

    @Test
    fun `the count-in counts in the first span’s meter and tempo`() {
        val accompaniment = hiHats(0, bars = 1, countInBars = 1).copy(spans = listOf(AccompanimentSpan(firstBar = 0, timeSignature = waltz, bpm = 60)))
        val ticks = sequencer(pattern(accompaniment)).ticksUntil(150_000L)
        assertEquals(listOf(0L, 48_000L, 96_000L, 144_000L), ticks.map { it.frame })
        assertEquals(listOf(ClickVoice.ACCENT, ClickVoice.NORMAL, ClickVoice.NORMAL), ticks.take(3).map { it.voice })
        assertEquals(listOf(null, null, null, 0), ticks.map { it.accompanimentBar })
        assertTrue(ticks.all { it.bpm == 60 && it.timeSignature == waltz })
        assertEquals(listOf(144_000L), ticks.hitFrames())
    }

    @Test
    fun `a count-in into a later span counts in that span’s meter and tempo`() {
        val accompaniment = twoBars.copy(countInBars = 1, startBar = 1)
        val ticks = sequencer(pattern(accompaniment)).ticksUntil(150_000L)
        assertEquals(listOf(0L, 48_000L, 96_000L, 144_000L), ticks.map { it.frame })
        assertEquals(listOf(null, null, null, 1), ticks.map { it.accompanimentBar })
    }

    @Test
    fun `an update from the next beat keeps its place across the map`() {
        val sequencer = sequencer(pattern(twoBars))
        sequencer.ticksUntil(100_000L)
        val faster = spans.mapIndexed { index, span -> if (index == 1) span.copy(bpm = 90) else span }
        sequencer.change(pattern(twoBars.copy(spans = faster, referencePitch = 432)), barChangeId = null)
        val ticks = sequencer.ticksUntil(260_000L)
        assertEquals(listOf(144_000L, 176_000L, 208_000L, 232_000L, 256_000L), ticks.map { it.frame })
        assertEquals(listOf(1, 2, 0, 1, 2), ticks.map { it.beatIndex })
        assertEquals(listOf(1, 1, 0, 0, 0), ticks.map { it.accompanimentBar })
        assertEquals(listOf(90, 90, 120, 120, 120), ticks.map { it.bpm })
    }

    @Test
    fun `an update from the next beat into a shorter meter passes the bar line it is already past`() {
        val sequencer = sequencer(pattern(hiHats(0, bars = 2).copy(spans = spans.take(1))))
        // The fourth beat of bar zero is about to be handed out when bar zero becomes a bar of 3/4.
        sequencer.ticksUntil(72_000L)
        sequencer.change(pattern(hiHats(0, bars = 2).copy(spans = listOf(AccompanimentSpan(0, waltz, 120)))), barChangeId = null)
        val next = sequencer.ticksUntil(72_001L).single()
        assertEquals(0, next.beatIndex)
        assertEquals(1, next.accompanimentBar)
    }

    @Test
    fun `a loop played once ends at the end of its last span`() {
        val ticks = sequencer(pattern(twoBars.copy(isPlayedOnce = true))).ticksUntil(300_000L)
        assertEquals(listOf(240_000L), ticks.filter { it.endsPlayedOnce }.map { it.frame })
        val after = ticks.filter { it.frame >= 240_000L }
        assertEquals(listOf(240_000L, 288_000L), after.map { it.frame })
        assertTrue(after.all { it.accompanimentBar == null && it.hits.isEmpty() && it.bpm == 60 && it.timeSignature == waltz })
    }

    @Test
    fun `a loop with no span plays in the pattern’s tempo and meter`() {
        val ticks = sequencer(MetronomePattern(bpm = 60, timeSignature = waltz, accompaniment = hiHats(0))).ticksUntil(150_000L)
        assertEquals(listOf(0L, 48_000L, 96_000L, 144_000L), ticks.map { it.frame })
        assertTrue(ticks.all { it.bpm == 60 && it.timeSignature == waltz })
    }

    @Test
    fun `a span switch keeps the subdivision on each span’s own beats`() {
        val ticks = sequencer(pattern(twoBars).copy(subdivision = Subdivision.EIGHTHS)).ticksUntil(240_000L)
        assertEquals(
            listOf(0L, 12_000L, 24_000L, 36_000L, 48_000L, 60_000L, 72_000L, 84_000L, 96_000L, 120_000L, 144_000L, 168_000L, 192_000L, 216_000L),
            ticks.map { it.frame },
        )
        assertEquals(List(7) { listOf(false, true) }.flatten(), ticks.map { it.isSubdivision })
        assertEquals(List(8) { 120 } + List(6) { 60 }, ticks.map { it.bpm })
    }

    @Test
    fun `a change from the next bar into a later span plays that span’s meter and tempo from the bar line`() {
        val threeBars = hiHats(0, bars = 3).copy(spans = spans)
        val sequencer = sequencer(pattern(threeBars))
        sequencer.ticksUntil(50_000L)
        sequencer.change(pattern(threeBars.copy(startBar = 2)), barChangeId = 1)
        val ticks = sequencer.ticksUntil(260_000L)
        assertEquals(listOf(72_000L, 96_000L, 144_000L, 192_000L, 240_000L), ticks.map { it.frame })
        assertEquals(listOf(0, 2, 2, 2, 0), ticks.map { it.accompanimentBar })
        assertEquals(listOf(120, 60, 60, 60, 120), ticks.map { it.bpm })
        assertEquals(listOf(TimeSignature.COMMON_TIME, waltz, waltz, waltz, TimeSignature.COMMON_TIME), ticks.map { it.timeSignature })
    }

    @Test
    fun `a short bar in a later span ends after its beats at that span’s tempo`() {
        val ticks = sequencer(pattern(twoBars.copy(shortBars = mapOf(1 to 2)))).ticksUntil(200_000L)
        assertEquals(listOf(0L, 24_000L, 48_000L, 72_000L, 96_000L, 144_000L, 192_000L), ticks.map { it.frame })
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 0), ticks.map { it.accompanimentBar })
        assertEquals(listOf(0, 1, 2, 3, 0, 1, 0), ticks.map { it.beatIndex })
        assertEquals(listOf(120, 120, 120, 120, 60, 60, 120), ticks.map { it.bpm })
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
