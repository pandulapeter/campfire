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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProChordNamesTest {

    @Test
    fun `every usual spelling is a chord name`() {
        listOf("B7(b9)", "B6/9", "B6/9/F#", "Bm(maj7)", "Bmi7", "B-", "B7alt", "BΔ7", "C(add9)", "G7(#9, b13)", "(Bm7/F#)").forEach {
            assertTrue(ChordProChordNames.isChordName(it), it)
        }
    }

    @Test
    fun `the spellings of jazz charts and of the ChordPro reference are chord names`() {
        listOf("ma7", "MA7", "MAJ7", "ma9", "^7", "^9#11", "m9^7", "mma7", "m(MA7)", "h7", "h9", "0", "07", "no3", "7no5", "omit5", "711", "maj911").forEach { suffix ->
            listOf("C", "F#", "Bb", "H").forEach { root -> assertTrue(ChordProChordNames.isChordName(root + suffix), root + suffix) }
            assertTrue(ChordProChordNames.isChordName("D$suffix/F#"), suffix)
        }
    }

    @Test
    fun `a sign behind a degree alters it as one before it does`() {
        listOf("Em7/5-", "Em7(5-)", "B7/9-", "B7(9-)", "A7(13-)", "F7M(11+)", "G7/9-/B", "C#m7(5-)/G").forEach { assertTrue(ChordProChordNames.isChordName(it), it) }
        listOf("Em7/-", "Em7(-)", "Em7/5--", "Em7(5-", "E/5-e").forEach { assertFalse(ChordProChordNames.isChordName(it), it) }
    }

    @Test
    fun `words and labels that start like a chord stay words`() {
        listOf(
            "Ah", "Eh", "Doh", "Bah", "Hah", "Ach", "Bach", "Dach", "Fach", "Each", "Halt", "Galt", "Alt", "Ano", "Eno", "Dano", "Amen", "Ema", "Ama", "Gama", "Dama",
            "Fama", "Hma", "AMA", "EMA", "GAMA", "Ch", "Ch.", "Ch1", "Ch2", "Eno2", "Ano2000", "Bo7", "Go7", "Dno", "Fomit", "C^", "Chor", "Coda",
        ).forEach { word ->
            assertFalse(ChordProChordNames.isChordName(word), word)
            assertNull(ChordProChordNames.lowercaseMinorExpanded(word.lowercase()), word)
        }
    }

    @Test
    fun `prose and incomplete names are not chords`() {
        listOf("Bridge", "Halt", "Calt", "C(", "C()", "C/", "C/E/G", "E-----", "A-ha", "(x2)").forEach {
            assertFalse(ChordProChordNames.isChordName(it), it)
        }
    }

    @Test
    fun `a star after a name marks a second shape of the chord but a star before it does not`() {
        assertEquals("G/B", ChordProChordNames.withoutShapeMark("G/B*"))
        assertEquals("Am7", ChordProChordNames.withoutShapeMark("Am7**"))
        listOf("*G", "*", "**", "G").forEach { assertEquals(it, ChordProChordNames.withoutShapeMark(it)) }
        assertFalse(ChordProChordNames.isChordName("G/B*"))
    }

    @Test
    fun `the bass follows the last slash`() {
        assertEquals(listOf("B6/9", "F#"), ChordProChordNames.notes("B6/9/F#"))
        assertEquals("(bm7/f#)", ChordProChordNames.rewriteNotes("(Bm7/F#)") { it.lowercase() })
    }

    @Test
    fun `a lowercase root is a minor chord`() {
        assertEquals("Am", ChordProChordNames.lowercaseMinorExpanded("a"))
        assertEquals("Hm7", ChordProChordNames.lowercaseMinorExpanded("h7"))
        assertEquals("F#m", ChordProChordNames.lowercaseMinorExpanded("f#"))
        assertEquals("(Em)", ChordProChordNames.lowercaseMinorExpanded("(e)"))
        assertEquals("Em/G", ChordProChordNames.lowercaseMinorExpanded("e/G"))
        listOf("am", "amaj7", "add", "fine", "A", "N.C.").forEach { assertNull(ChordProChordNames.lowercaseMinorExpanded(it), it) }
        assertEquals("c#7", ChordProChordNames.lowercaseMinorFolded("C#m7"))
        assertEquals("(bb)", ChordProChordNames.lowercaseMinorFolded("(Bbm)"))
    }

    @Test
    fun `a bass note may be written in lowercase`() {
        listOf("D/f#", "A/c#", "C/h", "Dm/f#").forEach { assertTrue(ChordProChordNames.isChordName(it), it) }
        assertEquals(listOf("D", "f#"), ChordProChordNames.notes("D/f#"))
    }

    @Test
    fun `a lowercase root is still not a chord on its own`() {
        listOf("a", "h7", "f#", "break").forEach { assertFalse(ChordProChordNames.isChordName(it), it) }
    }

    @Test
    fun `a chord number is an ASCII digit`() {
        assertFalse(ChordProChordNames.isChordName("C\u06637"))
        assertTrue(ChordProChordNames.isChordName("C7"))
    }

    @Test
    fun `a lowercase minor with a lowercase bass expands`() {
        assertEquals("Dm/f#", ChordProChordNames.lowercaseMinorExpanded("d/f#"))
    }
}
