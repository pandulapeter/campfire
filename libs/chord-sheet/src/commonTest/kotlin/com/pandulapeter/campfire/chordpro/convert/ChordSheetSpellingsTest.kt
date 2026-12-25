/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetSpellingsTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    private fun chords(text: String) = Regex("\\[([^\\]]+)]").findAll(convert(text)).map { it.groupValues[1] }.toList()

    @Test
    fun `accidentals spelled out are read with their signs and a small letter’s chord is minor`() {
        assertEquals(
            listOf("E", "C#m", "G#", "A", "F#7/C#", "Bb7"),
            chords("The Mill\n\nE        cis       Gis\nThe river runs beside the mill\nA        Fis7/Cis  Bes7\nAnd nobody is home"),
        )
        assertEquals(listOf("Eb", "Ab", "Eb", "Cm"), chords("The Mill\n\nEs       As\nThe river runs along\nEs       Cm\nAnd nobody is home"))
    }

    @Test
    fun `a spelled name alone over a lyric is a chord in a song that spells them`() =
        assertEquals(listOf("E", "C#m", "F#m"), chords("The Mill\n\nE        cis\nThe river runs along\nfis\nAnd nobody is home"))

    @Test
    fun `a B beside spelled flats alone is a B flat`() {
        assertEquals(listOf("Bb", "Eb", "Gm", "Bb"), chords("The Mill\n\n[B]      [Esz]\nThe river runs along\n[Gm]     [B]\nAnd nobody is home"))
        assertEquals(listOf("B", "C#m", "E", "B"), chords("The Mill\n\nB        cis\nThe river runs along\nE        B\nAnd nobody is home"))
    }

    @Test
    fun `words that look like spelled notes stay sung`() {
        val result = convert("The Mill\n\nC        G\nThe river runs along\nAs a\nDes\nC        G\nAnd nobody is home (bis)")

        assertTrue("As a\nDes" in result && "(bis)" in result, result)
    }

    @Test
    fun `Latin names in small letters are minor beside majors in capitals`() = assertEquals(
        listOf("SOL", "Lam", "RE7", "Mim", "DO", "RE7", "SOL"),
        chords("The Mill\n\nSOL      la      RE7\nThe river runs beside the mill\nmi       DO\nAnd nobody is home\nRE7      SOL\nTonight"),
    )

    @Test
    fun `Latin names in small letters are major where the song marks its minors`() = assertEquals(
        listOf("Lam", "Re", "Sol", "Lam", "Do"),
        chords("The Mill\n\nlam      re      sol\nThe river runs beside the mill\nlam      do\nAnd nobody is home"),
    )

    @Test
    fun `a song writing few majors reads its small letters as minor where those are in capitals`() = assertEquals(
        listOf("Sim", "Mim", "Sim", "LA", "Mim", "Sim", "RE", "Mim", "Sim", "Mim"),
        chords("The Mill\n\nsi       mi      si     LA\nThe river runs beside the mill\nmi       si     RE\nAnd nobody is home\nmi     si     mi\nTonight"),
    )

    @Test
    fun `small Latin names stay major beside marked minors and a few names in capitals`() = assertEquals(
        listOf("Lam", "Rem", "Mi", "Lam", "Rem", "Mi", "LA", "RE"),
        chords("The Mill\n\nlam      rem     mi\nThe river runs beside the mill\nlam      rem     mi\nAnd nobody is home\nLA       RE\nTonight we go"),
    )

    @Test
    fun `a sharp typed after a Latin minor or seventh belongs to its root`() =
        assertEquals(listOf("Fa#m", "SI7", "MI", "Do#m", "SOL#7"), chords("The Mill\n\nfam#     SI7     MI\nThe river runs beside the mill\ndom#     SOL7#\nAnd nobody is home"))

    @Test
    fun `small Latin names joined by a dash are two chords`() =
        assertEquals(listOf("SOL", "Lam", "Mim", "DO", "Lam", "SOL"), chords("The Mill\n\nSOL      la-mi\nThe river runs beside the mill\nDO       la      SOL\nAnd nobody is home"))

    @Test
    fun `a refrain of one syllable stays sung in small letters and in capitals`() {
        val song = convert("The Mill\n\nSOL      la      RE7\nThe river runs beside the mill\nmi       DO\nAnd nobody is home\nDO   FA7\nLa la la la (LA LA LA)")

        assertTrue("la la" in song, song)
    }

    @Test
    fun `sung syllables and a melody’s note names stay as they are`() {
        val sung = convert("The Mill\n\nC        G\nThe river runs along\nla la la la\nsol sol re6 mi6\nre6 sol mi6\nC        G\nAnd nobody is home")

        assertTrue("la la la la\nsol sol re6 mi6\nre6 sol mi6" in sung, sung)
    }

    @Test
    fun `syllables sung in a song of small Latin names stay sung`() {
        val song = convert("The Mill\n\nlam      re      sol\nThe river runs beside the mill\nlam      do\nAnd nobody is home\nla la mi la\nla\nTonight")

        assertTrue("home\nla la mi la\nla\nTonight" in song, song)
    }

    @Test
    fun `a Latin name’s raised seventh is a major seventh`() =
        assertEquals(listOf("DOmaj7", "LAm", "FAmaj7/LA", "SOL"), chords("The Mill\n\nDO7+     LAm\nThe river runs along\nFA7+/LA  SOL\nAnd nobody is home"))

    @Test
    fun `a song spelling its flats out keeps the bass of a C over B natural`() {
        val song = convert("The Mill\n\nEs       C\nThe river runs\nB        C/B\nBeside the mill\nAs       Es\nAnd nobody is home")

        assertTrue("[C/B]" in song && "[Bb]Beside" in song, song)
    }

    @Test
    fun `a B among the chords of a flat key is the German B flat`() {
        val song = convert("The Mill\n\nF         B\nThe river runs\nC7       F\nBeside the mill\nGm   Dm   B   C\nAnd nobody is home\nF        C\nAnd the wheel goes round")

        assertTrue("The river [Bb]runs" in song, song)
        assertFalse("[B]" in song, song)
    }

    @Test
    fun `a B in a sharp key or beside an E major or an H or among a few chords stays as it is written`() {
        fun song(first: String, second: String, times: Int) = convert("The Mill\n\n" + "$first\nThe river runs\n$second\nBeside the mill\n".repeat(times))
        for ((first, second) in listOf("Em       B" to "Am       G", "F        B" to "E        C", "G        B" to "C        Cm")) {
            val song = song(first, second, times = 4)
            assertTrue("[B]" in song && "[Bb]" !in song, song)
        }
        assertFalse("[Bb]" in song("F        B", "C        H", times = 4))
        assertFalse("[Bb]" in song("F        B", "C        Dm", times = 1))
    }

    @Test
    fun `a small letter over a spelled bass is a minor chord`() =
        assertEquals(listOf("Eb", "Fm/Eb", "Ab", "Fm/Eb"), chords("The Mill\n\nEs       f/Es\nThe river runs along\nAs       f/Es\nAnd nobody is home"))

    @Test
    fun `a flat typed as a capital in a Latin name is one beside other names`() {
        assertEquals(listOf("FA", "SIb", "MIb7", "FA"), chords("The Mill\n\nFA       SIB\nThe river runs along\nMIB7     FA\nAnd nobody is home"))
        val words = convert("The Mill\n\nLAm      FA\nThe river runs along\nLAB      LAB\nAnd nobody is home")
        assertTrue("LAB      LAB" in words, words)
    }

    @Test
    fun `a B is flat on a page whose own scale names an H beside it`() {
        val scale = listOf("Transpose", "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "B", "H")
        assertTrue(ChordSheetConverter.namesH(scale) && ChordSheetConverter.namesH(listOf("Tuning: E A D G H e")))
        assertFalse(ChordSheetConverter.namesH(scale - "H") || ChordSheetConverter.namesH(listOf("A  B  H  C", "E A D G B E")))

        fun song(rows: List<String>) = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n" + rows.joinToString("\n") { "$it\nThe river runs along" }), isPageOfH = true).single()
        assertTrue("[Bb]" in song(listOf("F        C", "B        C")))
        assertFalse("[Bb]" in song(listOf("F        C", "B        H")))
        assertFalse("[Bb]" in song(listOf("E        B", "C#m      A")))
    }

    @Test
    fun `a B beside sharps typed as signs is natural on a page and in a book of H`() {
        val rows = "The Mill\n\nA        E\nThe river runs along\nB        F♯\nAnd nobody is home"
        val onPage = ChordSheetConverter.convert(ChordSheet.ofPlainText(rows), isPageOfH = true).single()
        assertTrue("[B]And" in onPage && "[Bb]" !in onPage, onPage)

        fun lines(text: String) = text.lines().map { Rendered(it, DoubleArray(it.length) { at -> at.toDouble() }, ChordSheet.Line(emptyList())) }
        assertFalse(ChordSheetFlatB.isFlatIn(lines("A   F♯   B\nC♯m   F♯"), isBookOfH = true))
        assertTrue(ChordSheetFlatB.isFlatIn(lines("A   F   B\nC   F"), isBookOfH = true))
    }

    @Test
    fun `a B minor among the chords of a sharp key is natural on a page of H and flat among those of a flat one`() {
        fun song(first: String, second: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n$first\nThe river runs along\n$second\nAnd nobody is home"), isPageOfH = true).single()

        val sharp = song("D        A", "Bm       G")
        assertTrue("[Bm]And" in sharp, sharp)
        val flat = song("Fm       C", "Bm       Fm")
        assertTrue("[Bbm]And" in flat, flat)
    }

    @Test
    fun `a B beside the A of a minor key is flat on a page of H`() {
        for ((first, second) in listOf("Dm       A7" to "B        A7", "A        B" to "C        A")) {
            val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n$first\nThe river runs along\n$second\nAnd nobody is home"), isPageOfH = true).single()
            assertTrue("[Bb]" in song && "[B]" !in song, song)
        }
    }

    @Test
    fun `a list of the chords goes where it names a B the song plays flat`() {
        val sheet = ChordSheet.ofPlainText("The Mill\n\nF        C\nThe river runs along\nB        C\nAnd nobody is home\n\nAkordy: F, C, B")
        val song = ChordSheetConverter.convert(sheet, isPageOfH = true).single()

        assertTrue("[Bb]And" in song && "Akordy" !in song, song)
    }
}
