/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import com.pandulapeter.campfire.abc.api.AbcMeter
import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcPerformedTune
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** abc2svg's playback generator in the real engine of each platform the tests run on, as [AbcRendererImplTest]. */
class AbcPerformanceTest {

    private val renderer = AbcRendererImpl()

    private suspend fun performed(tune: String, transposition: Int = 0) =
        assertIs<AbcPerformance.Tunes>(renderer.perform(tune, transposition)).tunes.single()

    @Test
    fun `amazing grace is heard with its pickup and its tie into a short last bar`() = runTest {
        val tune = performed(AMAZING_GRACE)
        assertEquals(setOf<AbcMeter?>(AbcMeter(beats = 3, beatUnit = 4)), tune.bars.map { it.meter }.toSet())
        assertEquals(setOf<Float?>(90f), tune.bars.map { it.tempo }.toSet())
        assertEquals(listOf(BEAT) + List(7) { BAR } + listOf(2 * BEAT), tune.bars.map { it.length })
        assertEquals(listOf(62, 67, 71, 67, 71, 69, 67, 64, 62, 62, 67, 71, 67, 71, 69, 74), tune.notes.map { it.midiNote })
        val last = tune.notes.last()
        assertEquals(tune.bars[tune.bars.size - 2].start, last.start)
        assertEquals(5 * BEAT, last.length)
        assertEquals(listOf("G", "C", "G", "D", "G"), tune.chords.map { it.name })
        assertEquals(AMAZING_GRACE.indexOf("G2 B"), tune.chords.first().offset)
    }

    @Test
    fun `a repeat with two endings is heard in the order played`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/4\nK:C\n|: C D |1 E F :|2 G A |]")
        assertEquals(listOf(60, 62, 64, 65, 60, 62, 67, 69), tune.notes.map { it.midiNote })
        assertEquals(List(4) { 2 * BEAT }, tune.bars.map { it.length })
        assertEquals(tune.bars.map { it.start }, tune.notes.filterIndexed { index, _ -> index % 2 == 0 }.map { it.start })
    }

    @Test
    fun `parts are heard in the order the header names them`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/2\nP:ABA\nK:C\nP:A\nC|\nP:B\nD|]")
        assertEquals(listOf(60, 62, 60), tune.notes.map { it.midiNote })
    }

    @Test
    fun `a triplet and a change of unit length keep their lengths`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/8\nK:C\n(3CDE C2 | [L:1/4] C D |")
        assertEquals(listOf(BEAT / 3, BEAT / 3, BEAT / 3, BEAT, BEAT, BEAT), tune.notes.map { it.length })
        assertEquals(listOf(0 to 2 * BEAT, 2 * BEAT to 2 * BEAT), tune.bars.map { it.start to it.length })
    }

    @Test
    fun `a tempo change inside the tune moves nothing heard`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/4\nQ:1/4=60\nK:C\nC D | [Q:1/4=200] E F |")
        assertEquals(listOf(0, BEAT, 2 * BEAT, 3 * BEAT), tune.notes.map { it.start })
        assertEquals(listOf<Float?>(60f, 200f), tune.bars.map { it.tempo })
    }

    @Test
    fun `a bar heard again is heard at the tempo and in the meter it is written in`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/4\nQ:1/4=60\nK:C\n|: C D | [M:3/4][Q:1/8=240] E F G :| A B c |")
        assertEquals(listOf(2, 3, 2, 3, 3), tune.bars.map { it.meter?.beats })
        assertEquals(listOf(2, 3, 2, 3, 3), tune.bars.map { it.length / BEAT })
        assertEquals(listOf<Float?>(60f, 120f, 60f, 120f, 120f), tune.bars.map { it.tempo })
    }

    @Test
    fun `a bar changing its tempo inside is heard at the one it lasts as long at`() = runTest {
        // One beat of 30 and three of 90 last four seconds, as four beats of 60 do; what is written after it is as written.
        val tune = performed("X:1\nM:4/4\nL:1/4\nQ:1/4=90\nK:C\nC4 | [Q:1/4=30] C [Q:1/4=90] D E F | C4 |")
        assertEquals(listOf<Float?>(90f, 60f, 90f), tune.bars.map { it.tempo })
        assertEquals(90f, tune.tempo)
        assertEquals(listOf(null, null, 90f), performed("X:1\nM:2/4\nL:1/4\nK:C\nC D | E [Q:1/4=90] F | G A |").bars.map { it.tempo })
        assertEquals(listOf<Float?>(null), performed("X:1\nM:2/4\nL:1/4\nQ:1/4=${"9".repeat(40)}\nK:C\nC D |").bars.map { it.tempo })
    }

    @Test
    fun `a change of meter between two voices’ lines is everyone’s`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/4\nK:C\nV:1\nV:2\n[V:1] c d |\n[V:2] C D |\nM:3/8\n[V:1] c/d/e/ |\n[V:2] C/D/E/ |")
        assertEquals(listOf<AbcMeter?>(AbcMeter(2, 4), AbcMeter(3, 8)), tune.bars.map { it.meter })
    }

    @Test
    fun `a grace note is heard before its note`() = runTest {
        val notes = performed("X:1\nM:2/4\nL:1/4\nK:C\nC {D}E |").notes
        assertEquals(listOf(60, 62, 64), notes.map { it.midiNote })
        assertTrue(notes[1].start < notes[2].start)
    }

    @Test
    fun `the transposition asked for and the tune’s own both move the notes`() = runTest {
        assertEquals(62, performed("X:1\nL:1/4\nK:C\nC|", transposition = 2).notes.single().midiNote)
        assertEquals(65, performed("X:1\nL:1/4\n%%transpose 3\nK:C\nC|", transposition = 2).notes.single().midiNote)
    }

    @Test
    fun `every voice is heard and a percussion voice is not`() = runTest {
        val tune = performed("X:1\nM:2/4\nL:1/2\nK:C\nV:1\nc|\nV:2\nC|\nV:3 perc\nF|")
        assertEquals(setOf(60, 72), tune.notes.map { it.midiNote }.toSet())
        assertEquals(setOf(0, 1), tune.notes.map { it.voice }.toSet())
    }

    @Test
    fun `several tunes are heard one after the other`() = runTest {
        val performance = assertIs<AbcPerformance.Tunes>(renderer.perform("X:1\nL:1/4\nK:C\nC|\n\nX:2\nM:6/8\nL:1/8\nK:C\nD3 E3|", 0))
        assertEquals(AbcMeter(beats = 6, beatUnit = 8), performance.tunes.last().bars.first().meter)
        assertEquals(2, performance.tunes.size)
    }

    @Test
    fun `a tune without a meter has none`() = runTest {
        assertNull(performed("X:1\nM:none\nL:1/4\nK:C\nC D E|").bars.first().meter)
        assertEquals(AbcMeter(beats = 4, beatUnit = 4), performed("X:1\nM:C\nL:1/4\nK:C\nC D E F|").bars.first().meter)
    }

    @Test
    fun `a script block is ignored and a tune refused for its length is not heard`() = runTest {
        assertEquals(1, performed("X:1\nL:1/4\nK:C\n%%beginjs\nthrow 1\n%%endjs\nC|").notes.size)
        assertIs<AbcPerformance.Failed>(renderer.perform("X:1\nK:C\n" + "C".repeat(AbcRendererImpl.MAX_TUNE_LENGTH), 0))
        assertIs<AbcPerformance.Failed>(renderer.perform("X:1\nL:1/4\nK:C\nC/0 D|", 0))
    }

    private companion object {
        const val BEAT = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / 4
        const val BAR = 3 * BEAT
        val AMAZING_GRACE = """
            X:1
            T:Amazing Grace
            M:3/4
            L:1/4
            Q:1/4=90
            K:G
            D | "G"G2 B/G/ | B2 A | "C"G2 E | "G"D2 D | G2 B/G/ | B2 A | "D"d3- | "G"d2 |]
        """.trimIndent()
    }
}
