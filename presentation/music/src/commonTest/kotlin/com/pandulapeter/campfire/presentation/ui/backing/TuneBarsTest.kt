/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.abc.api.AbcHeardBar
import com.pandulapeter.campfire.abc.api.AbcHeardChord
import com.pandulapeter.campfire.abc.api.AbcHeardNote
import com.pandulapeter.campfire.abc.api.AbcMeter
import com.pandulapeter.campfire.abc.api.AbcPerformedTune
import com.pandulapeter.campfire.chordpro.grid.GridBarTiming
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TuneBarsTest {

    @Test
    fun `amazing grace is a pickup then whole bars then a short last bar - its chords held from bar to bar`() {
        val bars = listOf(BEAT) + List(7) { 3 * BEAT } + listOf(2 * BEAT)
        val tune = tune(
            meter = WALTZ,
            bars = bars,
            chords = listOf(chord(BEAT, "G"), chord(7 * BEAT, "C"), chord(10 * BEAT, "G"), chord(22 * BEAT, "D"), chord(25 * BEAT, "G")),
            tempo = 90f,
        )
        val played = assertNotNullTune(tune)
        assertEquals(9, played.bars.size)
        assertEquals(1, played.bars.first().beats)
        assertTrue(played.bars.first().isPickup)
        assertEquals(listOf(GridPlayedChord(null, 1.0)), played.bars.first().chords)
        assertEquals(listOf(GridPlayedChord("G", 3.0)), played.bars[1].chords)
        assertEquals(listOf(GridPlayedChord("G", 3.0)), played.bars[2].chords)
        assertEquals(2, played.bars.last().beats)
        assertEquals(false, played.bars.last().isPickup)
        assertEquals("3/4", played.time)
        assertEquals("90", played.tempo)
    }

    @Test
    fun `a chord changing inside a bar splits its cells`() {
        val played = assertNotNullTune(tune(meter = COMMON, bars = listOf(4 * BEAT), chords = listOf(chord(0, "C"), chord(3 * BEAT, "G7"))))
        assertEquals(listOf(GridPlayedChord("C", 3.0), GridPlayedChord("G7", 1.0)), played.bars.single().chords)
    }

    @Test
    fun `a tune with no chord symbols plays chordless bars and its notes`() {
        val played = assertNotNullTune(tune(meter = COMMON, bars = listOf(4 * BEAT, 4 * BEAT), notes = listOf(note(4 * BEAT + BEAT, 60))))
        assertTrue(played.bars.all { bar -> bar.chords.all { it.name == null } })
        assertEquals(1, played.notes.single().bar)
        assertEquals(1.0, played.notes.single().beat)
    }

    @Test
    fun `a jig keeps its meter of eighths`() {
        val played = assertNotNullTune(tune(meter = AbcMeter(6, 8), bars = listOf(6 * EIGHTH), notes = listOf(note(3 * EIGHTH, 62)), tempo = 120f))
        assertEquals("6/8", played.time)
        assertEquals(6, played.bars.single().cells)
        assertEquals(3.0, played.notes.single().beat)
        assertEquals("240", played.tempo)
    }

    @Test
    fun `a half-beat pickup is heard at the end of its one beat`() {
        val played = assertNotNullTune(tune(meter = COMMON, bars = listOf(BEAT / 2, 4 * BEAT), notes = listOf(note(0, 67), note(BEAT / 2, 72))))
        assertEquals(1, played.bars.first().beats)
        assertEquals(0.5, played.notes.first().beat)
        assertEquals(0.0, played.notes.last().beat)
    }

    @Test
    fun `a bar longer than its meter is cut into bars of it`() {
        val played = assertNotNullTune(tune(meter = WALTZ, bars = listOf(6 * BEAT)))
        assertEquals(listOf(3, 3), played.bars.map { it.cells })
        assertTrue(played.bars.all { it.beats == null })
    }

    @Test
    fun `a tune without a meter or in one the metronome does not count plays nothing`() {
        assertNull(playableTuneOf(0, listOf(tune(meter = null, bars = listOf(4 * BEAT)))))
        assertNull(playableTuneOf(0, listOf(tune(meter = AbcMeter(99, 4), bars = listOf(99 * BEAT)))))
    }

    @Test
    fun `two tunes of one meter play one after the other`() {
        val played = assertNotNullTune(tune(meter = COMMON, bars = listOf(4 * BEAT)), tune(meter = COMMON, bars = listOf(4 * BEAT), notes = listOf(note(0, 64))))
        assertEquals(2, played.bars.size)
        assertEquals(1, played.notes.single().bar)
    }

    @Test
    fun `a bar of fewer beats is a short bar of the opening meter`() {
        val played = assertNotNullTune(changing(COMMON to 100f, AbcMeter(2, 4) to 100f, COMMON to 100f))
        assertEquals(listOf(null, 2, null), played.bars.map { it.beats })
        assertTrue(played.bars.all { it.timing == null })
    }

    @Test
    fun `a bar of another meter names its own and keeps the length of a note`() {
        val played = assertNotNullTune(changing(COMMON to 100f, AbcMeter(6, 8) to 100f, AbcMeter(5, 4) to 100f, COMMON to 100f))
        assertEquals("4/4", played.time)
        assertEquals(listOf(null, GridBarTiming("6/8", 2.0), GridBarTiming("5/4", 1.0), null), played.bars.map { it.timing })
        assertEquals(listOf(4, 6, 5, 4), played.bars.map { it.cells })
        assertTrue(played.bars.all { it.beats == null })
    }

    @Test
    fun `a later tempo is a ratio to the opening one and nothing where the tune names none`() {
        val named = assertNotNullTune(changing(COMMON to 100f, COMMON to 50f, COMMON to 100f))
        assertEquals("100", named.tempo)
        assertEquals(listOf(null, GridBarTiming("4/4", 0.5), null), named.bars.map { it.timing })
        // A song's {tempo} may be this tune's opening one, which it then slows down from and returns to.
        val unnamed = assertNotNullTune(changing(COMMON to null, COMMON to 48f, COMMON to 96f))
        assertTrue(unnamed.bars.all { it.timing == null })
    }

    @Test
    fun `a first bar changing its tempo inside leaves the others at theirs`() {
        // Written at 120, its first bar slows down on the way and lasts as long as at 80.
        val played = assertNotNullTune(changing(COMMON to 80f, COMMON to 60f, COMMON to 120f).copy(tempo = 120f))
        assertEquals("120", played.tempo)
        assertEquals(listOf(80, 60, 120), played.bars.map { bar -> (120 * (bar.timing?.tempoRatio ?: 1.0)).roundToInt() })
    }

    @Test
    fun `a second tune of fewer beats opens with a whole bar and not with a pickup`() {
        val played = assertNotNullTune(tune(meter = COMMON, bars = listOf(4 * BEAT)), tune(meter = WALTZ, bars = listOf(3 * BEAT, 3 * BEAT)))
        assertEquals(listOf(null, 3, 3), played.bars.map { it.beats })
        assertTrue(played.bars.none { it.isPickup })
    }

    /** A tune of one whole bar in each of [bars], a meter and a tempo. */
    private fun changing(vararg bars: Pair<AbcMeter, Float?>) = tune(meter = COMMON, bars = bars.map { it.first.barLength }).let { tune ->
        tune.copy(tempo = bars.firstNotNullOfOrNull { it.second }, bars = tune.bars.zip(bars) { bar, (meter, tempo) -> bar.copy(meter = meter, tempo = tempo) })
    }

    private fun assertNotNullTune(vararg tunes: AbcPerformedTune) = playableTuneOf(environment = 0, tunes = tunes.toList()) ?: error("No tune played")

    private fun tune(meter: AbcMeter?, bars: List<Int>, chords: List<AbcHeardChord> = emptyList(), notes: List<AbcHeardNote> = emptyList(), tempo: Float? = null) =
        AbcPerformedTune(
            tempo = tempo,
            bars = bars.runningFold(0) { start, length -> start + length }.zip(bars) { start, length -> AbcHeardBar(start, length, meter, tempo) },
            chords = chords,
            notes = notes,
        )

    private fun chord(start: Int, name: String) = AbcHeardChord(start = start, name = name, voice = 0, offset = 0)

    private fun note(start: Int, midiNote: Int) = AbcHeardNote(start = start, length = BEAT, midiNote = midiNote, voice = 0, offset = 0)

    private companion object {
        const val BEAT = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / 4
        const val EIGHTH = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / 8
        val COMMON = AbcMeter(4, 4)
        val WALTZ = AbcMeter(3, 4)
    }
}
