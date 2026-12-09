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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetronomeSequencerPlayedOnceTest {

    private val renderer = AccompanimentRenderer(SAMPLE_RATE)

    /** A bar of 4/4 at 120. */
    private val barFrames = SAMPLE_RATE * 2L

    private fun sequencer(pattern: MetronomePattern) = MetronomeSequencer(SAMPLE_RATE, pattern, renderer.loopOf(pattern))

    private fun MetronomeSequencer.change(pattern: MetronomePattern, barChangeId: Int?) = update(pattern, barChangeId, renderer.loopOf(pattern))

    private fun List<MetronomeSequencer.Tick>.hitFrames() = flatMap { tick -> tick.hits.map { it.frame } }

    private fun once(accompaniment: Accompaniment, isClickSounding: Boolean = true) =
        MetronomePattern(bpm = 120, accompaniment = accompaniment.copy(isPlayedOnce = true), isClickSounding = isClickSounding)

    @Test
    fun `a loop played once ends at its last bar line with no hit of bar zero after it`() {
        val sequencer = sequencer(once(hiHats(0, 4 * 480, 8 * 480, bars = 3)))
        // Pulled in pieces that cut through beats and bars, as an output's chunks do.
        val ticks = (1..40).flatMap { sequencer.ticksUntil(it * 9_600L) }
        assertEquals(listOf(0L, barFrames, 2 * barFrames), ticks.hitFrames())
        assertEquals(listOf(3 * barFrames), ticks.filter { it.endsPlayedOnce }.map { it.frame })
        assertTrue(ticks.filter { it.frame >= 3 * barFrames }.all { it.accompanimentBar == null && it.hits.isEmpty() && it.voice != null })
    }

    @Test
    fun `a loop played once from a later bar ends at its last bar line without going round to the bars before it`() {
        val sequencer = sequencer(once(hiHats(0, 4 * 480, 8 * 480, bars = 3).copy(startBar = 1)))
        val ticks = sequencer.ticksUntil(5 * barFrames)
        assertEquals(listOf(0L, barFrames), ticks.hitFrames())
        assertEquals(listOf(1, 2), ticks.mapNotNull { it.accompanimentBar }.distinct())
        assertEquals(listOf(2 * barFrames), ticks.filter { it.endsPlayedOnce }.map { it.frame })
    }

    @Test
    fun `a loop played once ends at the end of a short last bar and then counts whole bars`() {
        val sequencer = sequencer(once(hiHats(0, 4 * 480, bars = 2).copy(shortBars = mapOf(1 to 2))))
        val ticks = sequencer.ticksUntil(3 * barFrames)
        val end = barFrames + barFrames / 2
        assertEquals(listOf(end), ticks.filter { it.endsPlayedOnce }.map { it.frame })
        assertEquals(listOf(0L, barFrames), ticks.hitFrames())
        assertEquals(listOf(end, end + barFrames), ticks.filter { it.frame >= end && it.beatIndex == 0 }.map { it.frame })
    }

    @Test
    fun `a loop played once counts its bars in before it and ends after its own`() {
        val ticks = sequencer(once(hiHats(0, bars = 1, countInBars = 1))).ticksUntil(3 * barFrames)
        assertEquals(listOf(barFrames), ticks.hitFrames())
        assertEquals(listOf(2 * barFrames), ticks.filter { it.endsPlayedOnce }.map { it.frame })
    }

    @Test
    fun `an update from the next beat keeps a loop played once ending and one that has ended ended`() {
        val pattern = once(hiHats(0, 4 * 480, bars = 2))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(barFrames + 1)
        sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(referencePitch = 432)), barChangeId = null)
        val beforeEnd = sequencer.ticksUntil(2 * barFrames + 1)
        sequencer.change(pattern.copy(bpm = 60, accompaniment = pattern.accompaniment!!.copy(referencePitch = 442)), barChangeId = null)
        val afterEnd = sequencer.ticksUntil(6 * barFrames)
        assertEquals(listOf(2 * barFrames), beforeEnd.filter { it.endsPlayedOnce }.map { it.frame })
        assertEquals(emptyList(), afterEnd.hitFrames())
        assertTrue(afterEnd.none { it.endsPlayedOnce || it.accompanimentBar != null })
    }

    @Test
    fun `an update from the next bar plays a loop that has ended again from its start bar`() {
        val pattern = once(hiHats(0, 4 * 480, bars = 2))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(2 * barFrames + 1)
        sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(startBar = 1)), barChangeId = 1)
        val ticks = sequencer.ticksUntil(5 * barFrames)
        assertEquals(listOf(3 * barFrames), ticks.hitFrames())
        assertEquals(listOf(4 * barFrames), ticks.filter { it.endsPlayedOnce }.map { it.frame })
    }

    @Test
    fun `an update from the next bar made after the last beat of a loop played once plays it again from that bar line`() {
        val pattern = once(hiHats(0, 4 * 480, bars = 2))
        val sequencer = sequencer(pattern)
        // The last beat of the last bar is handed out, and the bar line after it not yet: a section pressed then.
        sequencer.ticksUntil(2 * barFrames - 1)
        sequencer.change(pattern.copy(accompaniment = pattern.accompaniment!!.copy(startBar = 1)), barChangeId = 1)
        val ticks = sequencer.ticksUntil(4 * barFrames)
        assertEquals(listOf(2 * barFrames), ticks.hitFrames())
        assertEquals(listOf(3 * barFrames), ticks.filter { it.endsPlayedOnce }.map { it.frame })
    }

    @Test
    fun `a loop played once updated from the next beat to fewer bars than the bar heard ends at that beat`() {
        val pattern = once(hiHats(0, 4 * 480, 8 * 480, bars = 3))
        val sequencer = sequencer(pattern)
        sequencer.ticksUntil(2 * barFrames + 1)
        sequencer.change(once(hiHats(0, 4 * 480, bars = 2)), barChangeId = null)
        val ticks = sequencer.ticksUntil(5 * barFrames)
        val nextBeat = 2 * barFrames + barFrames / 4
        assertEquals(listOf(nextBeat), ticks.filter { it.endsPlayedOnce }.map { it.frame })
        assertEquals(emptyList(), ticks.hitFrames())
        assertTrue(ticks.none { it.accompanimentBar != null })
    }

    @Test
    fun `a loop not played once still goes round`() {
        val ticks = sequencer(MetronomePattern(bpm = 120, accompaniment = hiHats(0, bars = 2))).ticksUntil(5 * barFrames)
        assertEquals(listOf(0L, 2 * barFrames, 4 * barFrames), ticks.hitFrames())
        assertTrue(ticks.none { it.endsPlayedOnce })
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
