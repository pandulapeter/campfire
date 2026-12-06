/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.chords

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProSargamTest {

    private fun sargam(name: String, key: String = "C") = ChordProSargam.name(name, ChordProNashville.tonicOf(key)!!)

    private fun lyricChords(song: ChordProSong) = song.blocks.filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().flatMap { line -> line.chords.map { it.name } }

    private fun shown(text: String, fallbackKey: String? = null) =
        lyricChords(ChordProNotation.toNotation(ChordProTransposer.transpose(ChordProParser.parse(text), 0), ChordNotation.SARGAM, fallbackKey))

    @Test
    fun `every step of a major key is its swara`() {
        assertEquals(
            listOf("Sa", "re", "Re", "ga", "Ga", "Ma", "Ma#", "Pa", "dha", "Dha", "ni", "Ni"),
            listOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B").map { sargam(it) },
        )
        assertEquals(listOf("Sa", "Ma", "Pa", "Dham"), listOf("Bb", "Eb", "F", "Gm").map { sargam(it, key = "Bb") })
        assertEquals(listOf("Sa", "Ma", "Pa", "Dham", "Ma#"), listOf("E", "A", "B", "C#m", "A#").map { sargam(it, key = "E") })
        // The swaras between are the same whatever the accidentals say.
        assertEquals("Ma#", sargam("Gb"))
        assertEquals("ni", sargam("A#"))
    }

    @Test
    fun `a minor key is counted from its own note`() {
        assertEquals(listOf("Sam", "dha", "ga", "ni", "Pa7"), shown("{key: Am}\n[Am]a [F]b [C]c [G]d [E7]e"))
        assertEquals(listOf("Sam", "Mam", "Pa7"), listOf("F#m", "Bm", "C#7").map { sargam(it, key = "F#m") })
        assertEquals(listOf("Sam", "ga", "ni"), listOf("Ebm", "Gb", "Db").map { sargam(it, key = "Ebm") })
    }

    @Test
    fun `the quality follows the swara as the file writes it`() {
        assertEquals("Rem7", sargam("Dm7"))
        assertEquals("Pa7sus4", sargam("G7sus4"))
        assertEquals("Nim7b5", sargam("Bm7b5"))
        assertEquals("dhamaj7", sargam("Abmaj7"))
        assertEquals("Ma#dim", sargam("F#dim"))
        assertEquals("Sa6/9", sargam("C6/9"))
        assertEquals("(Pa7)", sargam("(G7)"))
    }

    @Test
    fun `a bass note is a swara too whatever case the file writes it in`() {
        assertEquals("Pa/Ni", sargam("G/B"))
        assertEquals("Sa/Ga", sargam("C/E"))
        assertEquals("Re/Ma#", sargam("D/f#"))
        assertEquals("Mam7/dha", sargam("Fm7/Ab"))
        assertEquals("Sa/Ga", sargam("G/B", key = "G"))
    }

    @Test
    fun `chords outside the scale take the swara they stand on`() {
        assertEquals(listOf("Sa", "ni", "dha", "Re7", "Ma#dim7"), shown("{key: C}\n[C]a [Bb]b [Ab]c [D7]d [F#dim7]e"))
    }

    @Test
    fun `a word that is no chord is left as it is`() {
        assertEquals("N.C.", sargam("N.C."))
        assertEquals("Chorus", sargam("Chorus"))
    }

    @Test
    fun `a song with no key is counted from the key its chords suggest or else left in letters`() {
        val noKey = ChordProParser.parse("[G]a [D]b")
        assertSame(noKey, ChordProNotation.toNotation(noKey, ChordNotation.SARGAM))
        assertEquals(listOf("Sa", "Pa"), shown("[G]a [D]b", fallbackKey = "G"))
    }

    @Test
    fun `a modulation counts the stretch after it from the key it moved to`() {
        assertEquals(listOf("Sa", "Pa", "Sa", "Pa"), shown("{key: C}\n[C]a [G]b\n{transpose: 2}\n[C]c [G]d"))
    }

    @Test
    fun `a note with no key around it stays in letters`() {
        assertEquals("F#", ChordProNotation.shownName("F#", ChordNotation.SARGAM))
        assertEquals("Am", ChordProNotation.canonicalName("Am", ChordNotation.SARGAM))
    }

    @Test
    fun `a text given the notation is read as standard`() {
        assertEquals(listOf("Bb"), lyricChords(ChordProParser.parse("[Bb]a", ChordNotation.SARGAM)))
        assertEquals("{key: C}\n[Dm]a", ChordProNotation.convertText("{key: C}\n[Dm]a", ChordNotation.STANDARD, ChordNotation.SARGAM))
    }

    @Test
    fun `a shown swara is recognized and signed`() {
        assertEquals(listOf("Sa", "Ma♯m7♭5", "Pa/Ni", "Re(add9)"), listOf("Sa", "Ma#m7b5", "Pa/Ni", "Re(add9)").map(ChordProNotation::withAccidentalSigns))
        assertTrue(listOf("Sa", "dham", "Ma#dim", "Ma♯", "Pa7/Ni", "(Pa7)", "Sa6/9").all(ChordProSargam::isDegree))
        assertFalse(listOf("Sab", "Pa/E", "Sax", "Chorus", "Mi").any(ChordProSargam::isDegree))
        assertTrue(ChordProChordNames.isDisplayedChordName("dha7", ChordNotation.SARGAM))
        assertEquals(1, ChordProHighlighter.chordsOfShownText("Intro: [Ma#m7]", ChordNotation.SARGAM).size)
        assertEquals(0, ChordProHighlighter.chordsOfShownText("Intro: [Ma#m7]", ChordNotation.NASHVILLE).size)
    }
}
