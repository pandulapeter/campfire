/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordProTabTransposerTest {

    @Test
    fun `a tab of one short chord is moved on every string`() {
        fun moved(vararg lines: String) = ChordProTabTransposer.transpose(lines.toList(), 2) { ChordProTransposer.transposeChord(it, 2, preferFlats = false) }
        assertEquals(listOf("C#", "e|-2-|", "B|-3-|", "G|-2-|", "D|-4-|", "A|-5-|", "E|-x-|"), moved("B", "e|-0-|", "B|-1-|", "G|-0-|", "D|-2-|", "A|-3-|", "E|-x-|"))
        assertEquals(listOf("Eb|-2-|", "B |-3-|"), moved("Eb|-0-|", "B |-1-|"))
        assertEquals(listOf("e|12-|", "B|-10|"), moved("e|10|", "B|-8|"))
    }

    @Test
    fun `a tab of bare frets is moved on every string whether or not its names are padded`() {
        assertEquals(listOf("D |2|", "F#|4|", "A |2|"), ChordProTabTransposer.transpose(listOf("D |0|", "F#|2|", "A |0|"), 2) { it })
    }

    @Test
    fun `a row of chords and bars in a tab is no staff`() {
        listOf(
            "G |-| x2", "A | D |", "A |1 D |2", "E|A|E|-|", "G - D", "A", "Verse 1", "D|", "a|b - the end",
            "D - - - A - - -", "Am - - - | G - - - |", "| C - - - | G - - - |",
            "| Am - - - | G - - - | x2", "D - - - A - - - (4x)", "N.C. - - - G - - - D - - -", "| Am - - - | % - - - |",
        ).forEach { assertFalse(ChordProTokens.isStaffLine(it), it) }
        assertEquals(listOf("A |-| x2"), ChordProTabTransposer.transpose(listOf("G |-| x2"), 2) { ChordProTransposer.transposeChord(it, 2, preferFlats = false) })
    }

    @Test
    fun `a rhythm row in a tab moves with the song`() {
        assertEquals("{sot}\nE - - - B - - -\ne|---4---2---|\n{eot}", ChordProTransposer.transposeText("{sot}\nD - - - A - - -\ne|---2---0---|\n{eot}", 2))
        assertEquals(
            "{sot}\n| Bm - - - | A - - - | x2\ne|---4---2---|\n{eot}",
            ChordProTransposer.transposeText("{sot}\n| Am - - - | G - - - | x2\ne|---2---0---|\n{eot}", 2),
        )
    }

    @Test
    fun `a staff spaced out or named apart stays a staff`() {
        listOf("E ---------", "e - 0 - 2 - 3 -", "e|---0---|", "B - - - - - - -", "E - - -", "F# - - - -", "B | - - - | - - - |", "B - - - - - - - x2", "G - 0 - 2 - 0 - 3 -").forEach {
            assertTrue(ChordProTokens.isStaffLine(it), it)
        }
    }

    @Test
    fun `a spaced out staff keeps its fretless string when the song moves`() {
        val moved = ChordProTransposer.transposeText("{sot}\ne - 0 - 2 - 3 -\nB - - - - - - -\nG - - - 0 - - -\n{eot}", 2)

        assertEquals("B - - - - - - -", moved.lines()[2])
    }

    @Test
    fun `a repeat count written before its x is not a fret`() {
        assertEquals("{sot}\ne|--2--4--| 3x\n{eot}", ChordProTransposer.transposeText("{sot}\ne|--0--2--| 3x\n{eot}", 2))
        assertEquals("{sot}\ne|--2--4--| (3x)\n{eot}", ChordProTransposer.transposeText("{sot}\ne|--0--2--| (3x)\n{eot}", 2))
        assertEquals("{sot}\ne|--5x--|\n{eot}", ChordProTransposer.transposeText("{sot}\ne|--3x--|\n{eot}", 2))
        assertEquals("{sot}\ne|--2--4-- 4x\n{eot}", ChordProTransposer.transposeText("{sot}\ne|--0--2-- 4x\n{eot}", 2))
        assertEquals("{sot}\n|--2--4-- 4x\n{eot}", ChordProTransposer.transposeText("{sot}\n|--0--2-- 4x\n{eot}", 2))
    }

    @Test
    fun `a string named by its number keeps the number when the frets move`() {
        assertEquals(
            "{sot}\n1|--5--7--|\n2|--3--5--|\n{eot}",
            ChordProTransposer.transposeText("{sot}\n1|--3--5--|\n2|--1--3--|\n{eot}", 2),
        )
    }

    @Test
    fun `a tab with an open string moves up by the rest of the octave whenever it is transposed down`() {
        (1..11).forEach { semitones ->
            val transposed = ChordProTabTransposer.transpose(listOf("e|--0--3--|"), -semitones) { it }.single()

            assertEquals(listOf(12 - semitones, 15 - semitones), Regex("\\d+").findAll(transposed).map { it.value.toInt() }.toList())
        }
    }

    @Test
    fun `a chord row with no chord in it is still transposed`() {
        val text = "{sot}\nAm   N.C.  G\ne|--0--3--|\n{eot}"

        assertEquals("{sot}\nBm   N.C.  A\ne|--2--5--|\n{eot}", ChordProTransposer.transposeText(text, 2, preferFlats = false))
    }

    @Test
    fun `a chord row written with non-breaking spaces is transposed with the frets`() {
        val text = "{start_of_tab}\nAm\u00A0   G\ne|--0--2--|\nB|--1--3--|\nG|--2--0--|\n{end_of_tab}"

        assertEquals(
            "{start_of_tab}\nBm\u00A0   A\ne|--2--4--|\nB|--3--5--|\nG|--4--2--|\n{end_of_tab}",
            ChordProTransposer.transposeText(text, 2, preferFlats = false),
        )
    }

    @Test
    fun `a prose line in a tab is still left alone`() {
        val text = "{sot}\nTuning:\u00A0D\u00A0A\u00A0D\u00A0G\u00A0A\u00A0D\ne|--0--|\n{eot}"

        assertEquals("{sot}\nTuning:\u00A0D\u00A0A\u00A0D\u00A0G\u00A0A\u00A0D\ne|--2--|\n{eot}", ChordProTransposer.transposeText(text, 2))
    }

    @Test
    fun `a chord row with the viewer’s markers is transposed`() {
        val rows = listOf("(G D)", "(G  D) x2", "G ||: D :||", "G / / / | D", "G , D", "G ~ D", "G D 2x", "G 4x")
        val text = (listOf("{sot}") + rows + listOf("e|--0--|", "1 & 2 & 3 & 4 &", "Tuning: E A D G B E", "{eot}")).joinToString("\n")
        val transposedRows = listOf("(A E)", "(A  E) x2", "A ||: E :||", "A / / / | E", "A , E", "A ~ E", "A E 2x", "A 4x")

        assertEquals(
            (listOf("{sot}") + transposedRows + listOf("e|--2--|", "1 & 2 & 3 & 4 &", "Tuning: E A D G B E", "{eot}")).joinToString("\n"),
            ChordProTransposer.transposeText(text, 2),
        )
    }

    @Test
    fun `every abbreviation of no chord is a marker`() {
        val lines = listOf("C NC D n.c E N.C", "e|--0--|")

        assertEquals(
            listOf("D NC E n.c F# N.C", "e|--2--|"),
            ChordProTabTransposer.transpose(lines, 2) { name -> ChordProTransposer.transposeChord(name, 2, preferFlats = false) },
        )
    }

    @Test
    fun `a starred chord over a tab is the chord with its star kept after it`() {
        val lines = listOf("G  Am7  G/B*  Am7", "e|--3--0--|")

        assertEquals(
            listOf("A  Bm7 A/C#*  Bm7", "e|--5--2--|"),
            ChordProTabTransposer.transpose(lines, 2) { name -> ChordProTransposer.transposeChord(name, 2, preferFlats = false) },
        )
        assertEquals(listOf("G", "Am7", "G/B", "Am7"), ChordProTabTransposer.chordNames(lines))
        assertEquals(listOf("*Slowly G"), ChordProTabTransposer.rewriteChordNames(listOf("*Slowly G")) { "X" })
    }

    @Test
    fun `a fret that grows a digit widens its column on every string`() {
        assertEquals(
            listOf("e|-15-17-|", "B|-------|"),
            ChordProTabTransposer.transpose(listOf("e|-3-5-|", "B|-----|"), 12) { it },
        )
    }

    @Test
    fun `a fret that loses a digit narrows its column on every string`() {
        assertEquals(
            listOf("e|--9--|", "B|-----|"),
            ChordProTabTransposer.transpose(listOf("e|--10--|", "B|------|"), -1) { it },
        )
    }

    @Test
    fun `a column as wide as its widest fret does not move when a narrower one grows into it`() {
        assertEquals(
            listOf("e|--11--|", "B|--10--|"),
            ChordProTabTransposer.transpose(listOf("e|--10--|", "B|--9---|"), 1) { it },
        )
    }

    @Test
    fun `a string that ends where another one’s fret widens gets no dash after its bar`() {
        val lines = listOf("e|--0--3--|", "B|--1--|")

        val transposed = ChordProTabTransposer.transpose(lines, 9) { it }

        assertEquals(listOf("e|--9---12--|", "B|--10--|"), transposed)
        assertEquals(lines, ChordProTabTransposer.transpose(transposed, -9) { it })
    }

    @Test
    fun `a tab transposed up and back down is the tab it was`() {
        val tab = listOf(
            "  Am       C",
            "e|-5---7h9-----|",
            "B|---9-------8-|",
            "G|-----------9-|",
        )

        (1..5).forEach { semitones ->
            val up = ChordProTabTransposer.transpose(tab, semitones) { it }

            assertEquals(tab, ChordProTabTransposer.transpose(up, -semitones) { it }, "up and down by $semitones")
        }
    }

    @Test
    fun `a chord name stays over the note it is written over when a column before it widens`() {
        assertEquals(
            listOf("      C", "e|-10-1-|", "B|----1-|"),
            ChordProTabTransposer.transpose(listOf("     C", "e|-9-0-|", "B|---0-|"), 1) { it },
        )
    }

    @Test
    fun `a staff of one long line is moved in time that stays in proportion to it`() =
        assertTakesTimeInProportion(wholeSize = 64 * 256, inputOf = { frets -> listOf("e|" + "--9".repeat(frets) + "|", "B|" + "--1".repeat(frets) + "|") }) { lines ->
            ChordProTabTransposer.transpose(lines, 1) { it }
        }

    @Test
    fun `a staff of one long line under a chord row is narrowed in time that stays in proportion to it`() =
        assertTakesTimeInProportion(
            wholeSize = 64 * 256,
            inputOf = { frets -> listOf("  C" + " ".repeat(4 * frets - 2) + "G", "e|" + "-10-".repeat(frets) + "|", "B|" + "-10-".repeat(frets) + "|") },
        ) { lines ->
            ChordProTabTransposer.transpose(lines, -1) { it }
        }
}
