/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.scales

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class SongKeysTest {

    private fun song(key: String?, capo: Int?, chords: String = "D G A Bm D G A D") = ChordProParser.parse(
        listOfNotNull(key?.let { "{key: $it}" }, capo?.let { "{capo: $it}" }).joinToString("\n") +
            "\n" + chords.split(" ").joinToString(" ") { "[$it]la" },
    )

    @Test
    fun `a capo chart keyed by the sounding key is read in the key of its shapes`() {
        assertEquals("D", SongKeys.capoChartKeyOf(song(key = "G", capo = 5)))
        assertEquals("D", SongKeys.ofChords(song(key = "G", capo = 5)))
    }

    @Test
    fun `a capo chart keyed by the sounding key is read in its shapes’ key though the two keys share chords`() {
        assertEquals("G", SongKeys.capoChartKeyOf(song(key = "A", capo = 2, chords = "G C D G")))
        assertEquals("Em", SongKeys.capoChartKeyOf(song(key = "Am", capo = 5, chords = "Em Am D Em")))
        assertEquals("Em", SongKeys.capoChartKeyOf(song(key = "F#m", capo = 2, chords = "Em C G D")))
        assertEquals("Em", SongKeys.ofChords(song(key = "F#m", capo = 2, chords = "Em C G D")))
        val sounding = ChordProTransposer.transpose(song(key = "Am", capo = 5, chords = "Em Am D Em"), semitones = 3)
        assertEquals("Gm", SongKeys.capoChartKeyOf(sounding))
    }

    @Test
    fun `a capo chart keyed by the sounding key is read in its shapes’ key where it opens on the relative chord`() {
        assertEquals("Em", SongKeys.ofChords(song(key = "F#m", capo = 2, chords = "G D Em C")))
        assertEquals("G", SongKeys.ofChords(song(key = "A", capo = 2, chords = "Em C G D")))
        assertEquals("C", SongKeys.ofChords(song(key = "D", capo = 2, chords = "Am F C G")))
    }

    @Test
    fun `a capo chart keyed by its shapes’ key or fitting both keys alike or keeps its written key`() {
        assertNull(SongKeys.capoChartKeyOf(song(key = "D", capo = 2)))
        assertEquals("D", SongKeys.ofChords(song(key = "D", capo = 2)))
        assertNull(SongKeys.capoChartKeyOf(song(key = "A", capo = 2, chords = "G A G A")))
        assertEquals("A", SongKeys.ofChords(song(key = "A", capo = 2, chords = "G A G A")))
        assertEquals("F#m", SongKeys.ofChords(song(key = "F#m", capo = 3, chords = "F#m C#7 D Bm Ebmaj7 Abm Db Gb E# Cb B#dim")))
        assertEquals("C", SongKeys.ofChords(song(key = "C", capo = 5, chords = "C Am D7 G")))
    }

    @Test
    fun `a written key that holds the chords is their own`() {
        assertNull(SongKeys.capoChartKeyOf(song(key = "D", capo = 5)))
        assertNull(SongKeys.capoChartKeyOf(song(key = "G", capo = null)))
        assertNull(SongKeys.capoChartKeyOf(song(key = null, capo = 5)))
        assertEquals("D", SongKeys.ofChords(song(key = "D", capo = 5)))
    }

    @Test
    fun `the reading is the same in any transposition`() {
        val sounding = ChordProTransposer.transpose(song(key = "G", capo = 5), semitones = 5)
        assertEquals("G", SongKeys.capoChartKeyOf(sounding))
    }

    @Test
    fun `a capo chart’s key and its key changes are renamed to the key of its chords before it moves`() {
        val parsed = song(key = "G", capo = 5, chords = "D G A D").let { it.copy(blocks = it.blocks + ChordProBlock.Transpose(2, "G")) }
        val read = SongKeys.withKeyOfChords(parsed)
        assertEquals("D", read.metadata.key)
        assertEquals("D", (read.blocks.last() as ChordProBlock.Transpose).key)
        val unchanged = song(key = "D", capo = 2)
        assertSame(unchanged, SongKeys.withKeyOfChords(unchanged))
    }

    @Test
    fun `a key is named by its note and mode and without what is said about it`() {
        listOf(
            "F#m" to "F#m",
            " G " to "G",
            "F# (capo 2, E shapes)" to "F#",
            "G - capo 2" to "G",
            "G capo 2" to "G",
            "F#m play in E shapes" to "F#m",
            "F# minor" to "F# minor",
            "F# minor (original)" to "F# minor",
            "Bb-Dur, Kapo 1" to "Bb-Dur",
            "a-moll" to "a-moll",
            "D dorian" to "D dorian",
            "D Dór" to "D Dór",
            "E phrygian dominant - capo 3" to "E phrygian dominant",
            "Sol mayor (cejilla 2)" to "Sol mayor",
            "Ля мінор" to "Ля мінор",
            "A мінор (капо 2)" to "A мінор",
            "B flat major (horns)" to "B flat major",
            "B-flat" to "B-flat",
            "F #m" to "F #m",
            "G blues (slow)" to "G blues",
            "B b" to "B b",
            "unknown (see notes)" to "unknown (see notes)",
            "" to "",
        ).forEach { (written, name) -> assertEquals(name, SongKeys.nameOf(written), written) }
    }

    @Test
    fun `a key saying more than its name is moved by its name with its key changes`() {
        val parsed = ChordProParser.parse("{key: E (original F#)}\n[E]one [A]two [B]three [E]four\n{transpose: 2}\n[E]five")
        val moved = ChordProTransposer.transpose(SongKeys.withKeyOfChords(parsed), semitones = 1)
        assertEquals("F", moved.metadata.key)
        assertEquals("G", moved.blocks.filterIsInstance<ChordProBlock.Transpose>().single().key)
    }

    @Test
    fun `a key saying more is moved once whether its file or its page is transposed`() {
        val text = "{key: D dorian (x)}\n[Dm]one [G]two"
        val moved = ChordProTransposer.transposeText(text, 2)
        assertEquals("{key: E dorian (x)}\n[Em]one [A]two", moved)
        assertEquals("F# dorian", ChordProTransposer.transpose(SongKeys.withKeyOfChords(ChordProParser.parse(moved)), 2).metadata.key)
    }

    @Test
    fun `a chord first played after a key change is counted from the key it moved to`() {
        val verse = "{start_of_verse}\n[F]la [Bb]la [Bbm]la [C]la [F]la\n{end_of_verse}"
        val written = ChordProParser.parse("{key: F}\n$verse\n${verse.replace("[F]", "[Ab]").replace("[Bb]", "[Db]").replace("[Bbm]", "[Dbm]").replace("[C]", "[Eb]")}")
        assertEquals(mapOf("Ab" to "Ab", "Db" to "Ab", "Dbm" to "Ab", "Eb" to "Ab"), SongKeys.keysOfChords(written, home = null, homeKey = "F"))
        assertEquals(mapOf("F" to "F", "Bb" to "F", "Bbm" to "F", "C" to "F"), SongKeys.keysOfChords(written, home = written.blocks.last(), homeKey = "Ab"))
        val directed = ChordProTransposer.transpose(ChordProParser.parse("{key: F}\n$verse\n{transpose: 2}\n$verse"), 0)
        assertEquals(mapOf("G" to "G", "Cm" to "G", "D" to "G"), SongKeys.keysOfChords(directed, home = null, homeKey = "F"))
        val minor = ChordProTransposer.transpose(ChordProParser.parse("{key: Bm}\n[Bm]la [Em]la\n{transpose: 2}\n[Bm]la [Em]la"), 0)
        assertEquals(mapOf("C#m" to "C#m", "F#m" to "C#m"), SongKeys.keysOfChords(minor, home = null, homeKey = "Bm"))
    }
}
