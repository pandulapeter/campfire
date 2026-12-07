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

import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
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

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
