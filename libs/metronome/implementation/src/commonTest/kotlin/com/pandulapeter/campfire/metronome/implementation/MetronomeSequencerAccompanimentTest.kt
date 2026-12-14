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
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.Subdivision
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MetronomeSequencerAccompanimentTest {

    private val renderer = AccompanimentRenderer(SAMPLE_RATE)

    private fun sequencer(pattern: MetronomePattern) = MetronomeSequencer(SAMPLE_RATE, pattern, renderer.loopOf(pattern))

    /** An update as the stream makes it, with the pattern's accompaniment rendered. */
    private fun MetronomeSequencer.change(pattern: MetronomePattern, barChangeId: Int?) = update(pattern, barChangeId, renderer.loopOf(pattern))

    private fun List<MetronomeSequencer.Tick>.hitFrames() = flatMap { tick -> tick.hits.map { it.frame } }

    @Test
    fun `an accompaniment’s hits are placed in their beat’s tempo`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, 240, 3 * 480 + 240))
        val ticks = sequencer(pattern).ticksUntil(SAMPLE_RATE * 2L)
        assertEquals(listOf(0L, 12_000L, 84_000L), ticks.hitFrames())
    }

    @Test
    fun `a loop wraps without a gap or a doubled hit`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(*EIGHTHS, bars = 1))
        val sequencer = sequencer(pattern)
        // Pulled in pieces that cut through beats and bars, as an output's chunks do.
        val frames = (1..30).flatMap { sequencer.ticksUntil(it * 9_600L).hitFrames() }
        assertEquals((0 until 24).map { it * 12_000L }, frames)
    }

    @Test
    fun `a tick outside the loop wraps into it`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(-240, 4 * 480 + 480))
        assertEquals(listOf(24_000L, 84_000L), sequencer(pattern).ticksUntil(SAMPLE_RATE * 2L).hitFrames().sorted())
    }

    @Test
    fun `a count-in sounds its clicks with the clicks off and no hit until the loop starts`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 2, countInBars = 1), isClickSounding = false)
        val ticks = sequencer(pattern).ticksUntil(SAMPLE_RATE * 6L)
        assertTrue(ticks.take(4).all { it.voice != null && it.hits.isEmpty() && it.accompanimentBar == null })
        assertTrue(ticks.drop(4).all { it.voice == null })
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1, 1), ticks.drop(4).map { it.accompanimentBar })
        assertEquals(listOf(2L * SAMPLE_RATE), ticks.hitFrames())
    }

    @Test
    fun `a count-in plays the signature’s accents on the beats alone and is heard at a volume of zero`() {
        val pattern = MetronomePattern(
            bpm = 120,
            beatLevels = List(4) { BeatLevel.MUTED },
            subdivision = Subdivision.EIGHTHS,
            volume = 0f,
            accompaniment = hiHats(0, countInBars = 1),
        )
        val countIn = sequencer(pattern).ticksUntil(SAMPLE_RATE * 2L)
        assertEquals(listOf(ClickVoice.ACCENT, null, ClickVoice.NORMAL, null, ClickVoice.NORMAL, null, ClickVoice.NORMAL, null), countIn.map { it.voice })
        assertTrue(countIn.all { it.volume == 1f })
        assertEquals(listOf(0.5f), sequencer(pattern.copy(volume = 0.5f)).ticksUntil(1L).map { it.volume })
    }

    @Test
    fun `a tempo change reaches the clicks and the hits from the next beat`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(*EIGHTHS))
        val sequencer = sequencer(pattern)
        val before = sequencer.ticksUntil(1L)
        sequencer.change(pattern.copy(bpm = 60), barChangeId = null)
        val after = sequencer.ticksUntil(SAMPLE_RATE * 2L)
        assertEquals(listOf(0L, 12_000L), before.hitFrames())
        assertEquals(listOf(24_000L, 72_000L), after.map { it.frame })
        assertEquals(listOf(24_000L, 48_000L, 72_000L, 96_000L), after.hitFrames())
    }

    @Test
    fun `an accompaniment taken away from the next beat ends at once`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(*EIGHTHS))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(1L)
        assertTrue(sequencer.change(pattern.copy(accompaniment = null), barChangeId = null))
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 2L)
        assertEquals(emptyList(), ticks.hitFrames())
        assertEquals(3, ticks.count { it.voice != null })
    }

    @Test
    fun `an accompaniment taken away from the next bar plays to the bar line and ends there`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(*EIGHTHS))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(1L)
        assertFalse(sequencer.change(pattern.copy(accompaniment = null), barChangeId = 1))
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 3L)
        assertEquals((2 until 8).map { it * 12_000L }, ticks.hitFrames())
        assertEquals(listOf(96_000L), ticks.filter { it.endsAccompaniment }.map { it.frame })
    }

    @Test
    fun `a change from the next beat keeps the loop’s place`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, 4 * 480, bars = 2))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(1L)
        sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(referencePitch = 432)), barChangeId = null)
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 4L)
        assertEquals(listOf(96_000L), ticks.hitFrames())
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 1), ticks.map { it.accompanimentBar })
    }

    @Test
    fun `a change from the next beat keeps the loop’s place whatever count-in it asks for`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 2, countInBars = 1))
        val expected = sequencer(pattern).ticksUntil(SAMPLE_RATE * 6L).map { it.accompanimentBar }
        listOf(0, 1).forEach { countInBars ->
            val sequencer = sequencer(pattern)
            // In the count-in and in the loop, so neither is restarted by the update.
            listOf(SAMPLE_RATE / 4L, SAMPLE_RATE * 5L / 2).forEach { frame ->
                val before = sequencer.ticksUntil(frame)
                sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(countInBars = countInBars)), barChangeId = null)
                assertTrue(before.isNotEmpty())
            }
            val ticks = sequencer.ticksUntil(SAMPLE_RATE * 6L)
            assertEquals(expected.takeLast(ticks.size), ticks.map { it.accompanimentBar }, "a count-in of $countInBars")
        }
    }

    @Test
    fun `a loop made longer or shorter from the next beat carries on from its bar`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 4))
        fun barsAfterChangeTo(bars: Int): List<Int?> {
            val sequencer = sequencer(pattern)
            // Into the loop's last bar, beat two.
            sequencer.ticksUntil(SAMPLE_RATE * 13L / 2)
            sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(bars = bars)), barChangeId = null)
            return sequencer.ticksUntil(SAMPLE_RATE * 14L).filter { it.beatIndex == 0 }.map { it.accompanimentBar }
        }
        assertEquals(listOf(4, 0, 1), barsAfterChangeTo(5))
        assertEquals(listOf(0, 1, 0), barsAfterChangeTo(2))
    }

    @Test
    fun `a stream of changes from the next beat never restarts the loop early`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 8))
        val sequencer = sequencer(pattern)
        val bars = (1..40).flatMap { beat ->
            val ticks = sequencer.ticksUntil(beat * SAMPLE_RATE / 2L)
            sequencer.change(pattern.copy(bpm = 120, accompaniment = pattern.accompaniment!!.copy(referencePitch = 430 + beat % 20)), barChangeId = null)
            ticks.filter { it.beatIndex == 0 }.map { it.accompanimentBar }
        }
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 0, 1), bars)
    }

    @Test
    fun `the clicks switched with a change from the next bar keep sounding until the bar line`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(*EIGHTHS))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(1L)
        sequencer.change(pattern.copy(isClickSounding = false), barChangeId = 1)
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 4L)
        assertEquals(listOf(true, true, true, false, false, false, false), ticks.map { it.voice != null })
    }

    @Test
    fun `an accompaniment taken away from the next beat while a change from the next bar waits waits with it`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(*EIGHTHS))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(1L)
        sequencer.change(pattern.copy(bpm = 100), barChangeId = 1)
        assertFalse(sequencer.change(pattern.copy(bpm = 100, accompaniment = null), barChangeId = null))
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 3L)
        assertEquals((2 until 8).map { it * 12_000L }, ticks.hitFrames())
        assertEquals(listOf(96_000L), ticks.filter { it.endsAccompaniment }.map { it.frame })
    }

    @Test
    fun `a loop starts at its start bar after its count-in and wraps to bar zero`() {
        val accompaniment = hiHats(0, bars = 3, countInBars = 1).copy(startBar = 2)
        val ticks = sequencer(MetronomePattern(bpm = 120, accompaniment = accompaniment)).ticksUntil(SAMPLE_RATE * 8L)
        assertEquals(listOf(null, 2, 0, 1), ticks.filter { it.beatIndex == 0 }.map { it.accompanimentBar })
    }

    @Test
    fun `a change from the next bar moves a playing loop to its start bar at the bar line`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 6))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(SAMPLE_RATE * 5L / 2)
        sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(startBar = 4)), barChangeId = 1)
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 9L)
        assertEquals(listOf(4, 5, 0), ticks.filter { it.beatIndex == 0 }.map { it.accompanimentBar })
        assertEquals(listOf(1, 1, 1), ticks.take(3).map { it.accompanimentBar })
    }

    @Test
    fun `a change from the next beat leaves a playing loop’s place whatever start bar it names`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 6))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(SAMPLE_RATE * 5L / 2)
        sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(startBar = 4)), barChangeId = null)
        assertEquals(listOf(2, 3), sequencer.ticksUntil(SAMPLE_RATE * 7L).filter { it.beatIndex == 0 }.map { it.accompanimentBar })
    }

    @Test
    fun `a start bar past the loop’s end is taken round it`() {
        val accompaniment = hiHats(0, bars = 3).copy(startBar = 7)
        val ticks = sequencer(MetronomePattern(bpm = 120, accompaniment = accompaniment)).ticksUntil(SAMPLE_RATE * 4L)
        assertEquals(listOf(1, 2), ticks.filter { it.beatIndex == 0 }.map { it.accompanimentBar })
    }

    @Test
    fun `a short bar of the loop ends after its beats and the click’s bar line comes with it`() {
        val accompaniment = hiHats(0, 4 * 480, bars = 2).copy(shortBars = mapOf(0 to 2))
        val ticks = sequencer(MetronomePattern(bpm = 120, accompaniment = accompaniment)).ticksUntil(SAMPLE_RATE * 4L)
        assertEquals(listOf(0, 0, 1, 1, 1, 1, 0, 0), ticks.map { it.accompanimentBar })
        assertEquals(listOf(0, 1, 0, 1, 2, 3, 0, 1), ticks.map { it.beatIndex })
        assertEquals(listOf(ClickVoice.ACCENT, ClickVoice.ACCENT, ClickVoice.ACCENT), ticks.filter { it.beatIndex == 0 }.map { it.voice })
        assertEquals(listOf(0L, 48_000L, 144_000L), ticks.hitFrames())
    }

    @Test
    fun `a count-in counts whole bars before a loop that starts on a short one`() {
        val accompaniment = hiHats(0, bars = 1, countInBars = 1).copy(shortBars = mapOf(0 to 2))
        val ticks = sequencer(MetronomePattern(bpm = 120, accompaniment = accompaniment)).ticksUntil(SAMPLE_RATE * 4L)
        assertEquals(listOf(null, null, null, null, 0, 0, 0, 0), ticks.map { it.accompanimentBar })
        assertEquals(listOf(96_000L, 144_000L), ticks.hitFrames())
    }

    @Test
    fun `a pickup is clicked as the signature’s last beats after a count-in shortened by them`() {
        val waltz = MetronomePattern(bpm = 120, timeSignature = TimeSignature(beats = 3, unit = 4))
        val accompaniment = hiHats(0, 3 * 480, bars = 2, countInBars = 1).copy(shortBars = mapOf(0 to 1), pickupBars = setOf(0))
        val ticks = sequencer(waltz.copy(accompaniment = accompaniment)).ticksUntil(SAMPLE_RATE * 3L)
        assertEquals(listOf(0, 1, 2, 0, 1, 2), ticks.map { it.beatIndex })
        assertEquals(listOf(null, null, 0, 1, 1, 1), ticks.map { it.accompanimentBar })
        assertEquals(BeatLevel.NORMAL, ticks[2].level)
        assertEquals(listOf(48_000L, 72_000L), ticks.hitFrames())
    }

    @Test
    fun `a short last bar and the pickup after it are clicked as one bar`() {
        val waltz = MetronomePattern(bpm = 120, timeSignature = TimeSignature(beats = 3, unit = 4))
        val loop = hiHats(bars = 2).copy(shortBars = mapOf(0 to 1, 1 to 2), pickupBars = setOf(0))
        val ticks = sequencer(waltz.copy(accompaniment = loop)).ticksUntil(SAMPLE_RATE * 3L)
        assertEquals(listOf(2, 0, 1, 2, 0, 1), ticks.map { it.beatIndex })
        assertEquals(listOf(0, 1, 1, 0, 1, 1), ticks.map { it.accompanimentBar })
    }

    @Test
    fun `a loop taking over mid-bar whose bar is a pickup stays silent until the pickup’s own beats`() {
        val pattern = MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 2))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(SAMPLE_RATE / 2L)
        sequencer.change(pattern.copy(accompaniment = hiHats(0, bars = 2).copy(shortBars = mapOf(0 to 1), pickupBars = setOf(0))), barChangeId = null)
        val ticks = sequencer.ticksUntil(SAMPLE_RATE * 2L + SAMPLE_RATE / 2L)
        assertEquals(listOf(1, 2, 3, 0), ticks.map { it.beatIndex })
        assertEquals(listOf(0, 0, 0, 1), ticks.map { it.accompanimentBar })
        assertEquals(listOf(72_000L), ticks.hitFrames())
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
