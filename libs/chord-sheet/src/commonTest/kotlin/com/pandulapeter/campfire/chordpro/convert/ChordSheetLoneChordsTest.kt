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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordSheetLoneChordsTest {

    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    @Test
    fun `a chord alone on its line that no letter could be is a chord wherever the song has it`() {
        assertEquals("[Am]Hello [C]world\n[Dm]\n", convert("Am    C\nHello world\nDm"))
        assertEquals("[Am]Hello [C]world\n\n[Em9]\n\n[C]Hello\n", convert("Am    C\nHello world\n\nEm9\n\nC\nHello"))
        assertEquals("[Bb]\n[Am]Hello [C]world\n", convert("Bb\nAm    C\nHello world"))
        assertEquals("[Am]Hello [C]world\nand they sang:\n[Em]\n[Dm]La la\n", convert("Am    C\nHello world\nand they sang:\nEm\nDm\nLa la"))
        assertEquals("[Bm7]\n[C#m7]\n[Am]Hello [C]world\n", convert("Bm7\nC#m7\nAm    C\nHello world"))
    }

    @Test
    fun `a bare letter alone on its line is a chord only where the song plays it and another line is beside it`() {
        assertEquals("[Am]Hello [C]world\n[C]\n", convert("Am    C\nHello world\nC"))
        assertEquals("[Am]Hello [C]world\n\nC\n\nmore\n", convert("Am    C\nHello world\n\nC\n\nmore"))
        // The parts of a form.
        assertEquals("[A]Hello [B]world\nA\n\n[A]Hello [B]world\nB\n", convert("A     B\nHello world\nA\n\nA     B\nHello world\nB"))
        assertEquals("[Am]Hello [A2]world\n\nA2\n\nmore\n", convert("Am    A2\nHello world\n\nA2\n\nmore"))
    }

    @Test
    fun `chords printed one under the other are rows down to their lyric - bare letters too`() {
        assertEquals(
            "[Dm]\n[Bb]Hello world\n[F]\n[C]Sing along\n[Dm]\n[A7]\n[A]\n[Dm]all day long\n",
            convert("Dm\nBb\nHello world\nF\nC\nSing along\nDm\nA7\nA\nDm\nall day long"),
        )
    }

    @Test
    fun `a chord alone on its line of a measured document stays text`() {
        val lines = listOf("Am    C", "Hello world", "Dm").map { text ->
            ChordSheet.Line(text.mapIndexed { index, character -> ChordSheet.Span(character.toString(), index * 6.0, (index + 1) * 6.0, 10.0) })
        }
        assertEquals("[Am]Hello [C]world\nDm\n", ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single())
    }

    @Test
    fun `chords each a blank line apart are a progression between lyrics`() {
        assertEquals(
            "[Am]Hello [C]world\n\n[Em]\n\n[C]\n\n[Dm]\n\n[C]Sing along\n",
            convert("Am    C\nHello world\n\nEm\n\nC\n\nDm\n\nC\nSing along"),
        )
    }

    @Test
    fun `chord names listed one a line or under a label are no chord rows`() {
        assertEquals("[Am]Hello [C]world\n\nF#\n\nF#m\n", convert("Am    C\nHello world\n\nF#\n\nF#m"))
        assertEquals("[Am]Hello [C]world\nEasier in:\nEm\n", convert("Am    C\nHello world\nEasier in:\nEm"))
        assertEquals("[Em]Hello\nAkordy v písni\nG\nBm\n[Am]Hello [C]world\n", convert("Em\nHello\nAkordy v písni\nG\nBm\nAm    C\nHello world"))
        assertEquals("Bm7\nC#m7\n\n[Am]Hello [C]world\n", convert("Bm7\nC#m7\n\nAm    C\nHello world"))
        // As likely the key the page names over the song.
        assertEquals("Dm\n\n{comment: Intro}\n[Am]Hello [C]world\n", convert("Dm\nIntro\nAm    C\nHello world"))
        assertEquals("{key: C}\n\n[Am]Hello [C]world\n", convert("Key: C\nAm    C\nHello world"))
        assertEquals("Keys to try:\nC, Am\n[Am]Hello [C]world\n", convert("Keys to try:\nC, Am\nAm    C\nHello world"))
    }

    @Test
    fun `a word that spells a Latin chord and a lowercase letter stay lyrics`() {
        assertEquals("[Am]The [D]lion and the\n[Am]Hello [C]world\nLamb\n", convert("Am  D\nThe lion and the\nAm    C\nHello world\nLamb"))
        assertEquals("[Em]Hello\nh\never more\n[Bm]Sing along\n[G]all day long\n", convert("Em\nHello\nh\never more\nBm\nSing along\nG\nall day long"))
        // In a sheet written in Latin it is the chord.
        assertEquals("[LAm]Hello [FA#m]world\n\n[MIm]\n\n[LAm]Hello\n", convert("LAm   FA#m\nHello world\n\nMIm\n\nLAm\nHello"))
    }

    @Test
    fun `many chords one under the other are read in proportion to their number`() {
        assertTakesTimeInProportion(wholeSize = 25_600, inputOf = { size -> "Am    C\nHello world\n" + "word ".repeat(size) + "\n" + "Em\n".repeat(size) }) { convert(it) }
    }

    @Test
    fun `a song whose every row is one chord has its chords set`() {
        assertEquals(
            "[Em]Hello world\n[Bm]Sing along\n[G]all day long\n[Em]\n",
            convert("Em\nHello world\nBm\nSing along\nG\nall day long\nEm"),
        )
        assertEquals("A+\nmaths\nB+\nhistory\nC\nmusic\n", convert("A+\nmaths\nB+\nhistory\nC\nmusic"))
        assertEquals("Em\nHello world\nBm\nSing along\n", convert("Em\nHello world\nBm\nSing along"))
    }

    @Test
    fun `commas and dashes and slashes hanging on a row’s chords are left out`() {
        assertEquals("[Emi]Hello [B]world\n", convert("Emi,  B\nHello world"))
        assertEquals("[C]Hello [G]world\n", convert("C    -G\nHello world"))
        assertEquals("[C] [G] / [F]\n", convert("C/ G / F"))
        assertEquals("[Am]Hello [C]world\nFmaj/ A\n", convert("Am    C\nHello world\nFmaj/ A"))
        assertEquals("[LAm]Hello [REm]world\nLa, La, La\n", convert("LAm   REm\nHello world\nLa, La, La"))
        assertEquals("Am, a word\nHello world\n", convert("Am, a word\nHello world"))
        assertEquals("Options:\nA, B, C, D\nPick one of them.\n", convert("Options:\nA, B, C, D\nPick one of them."))
    }

    @Test
    fun `a count written apart or in another script’s digits and a footnote’s stars end a row`() {
        assertEquals("[Am] [D] [G] [*x 3]\n", convert("Am D G x 3"))
        assertEquals("[Am] [D] [G] [*x (2)]\n", convert("Am D G x [2]"))
        assertEquals("[Am] [D] [G] [*\u06f2]\n", convert("Am D G \u06f2"))
        assertEquals("[Am] [D] [G] [****]\n", convert("Am D G ***"))
        assertEquals("C G 7\n", convert("C G 7"))
    }

    @Test
    fun `a sheet full of capital letters over its lines plays them`() {
        val lines = listOf("D" to "The river runs along the mill", "G" to "And nobody is home today", "D A" to "The wheel is turning slowly", "D" to "And all the leaves are down")
        val sheet = "The Mill\n\n" + (lines + lines).joinToString("\n") { (row, lyric) -> "$row\n$lyric" }

        convert(sheet).let { assertTrue("[D]The river" in it && "[G]And nobody" in it && "D A\n" !in it, it) }
        // An index names every letter once, and a line in a dozen of a text is as likely anything.
        assertTrue("[" !in convert(('A'..'H').joinToString("\n") { "$it\nA song or two\nAnother one" }))
        assertTrue("[" !in convert(sheet + "\nSomebody said so".repeat(60)))
    }

    @Test
    fun `an article alone on its line is no chord in a sheet of letters`() {
        val song = convert("The Mill\n\n" + "D\nThe river runs along\nG\nAnd nobody is home\n".repeat(5) + "\nLa\nbelle rivière")

        assertTrue("La\nbelle" in song && "[D]The" in song, song)
    }

    @Test
    fun `one Latin note over and over is sung beside rows of others`() {
        val rows = "LA       RE     MI\nThe river runs along the mill\n".repeat(3)

        assertTrue("La La La" in convert("The Mill\n\n" + rows + "\nLa La La\n\n" + rows))
    }

    @Test
    fun `one full name right before the song’s first row is its opening chord`() {
        assertTrue("[Am]\n\n[Am]Hello" in convert("The Mill\n\nAm\n\nAm    C\nHello world"))
        assertTrue("[Dm]" !in convert("The Mill\n\nDm\n\nAm    C\nHello world"))
        assertTrue("[Am]\n" !in convert("The Mill\n\nAm\n\nD minor\n\nAm    C\nHello world"))
    }

    @Test
    fun `letters of a book with rows of chords are read as any song’s and not as a sheet full of them`() {
        // The parts of a form, and chords over no words at all.
        assertEquals(emptyList(), loneChords("A", "The river runs along", "", "B", "And nobody is home", "", "A", "", "B"))
        assertEquals(emptyList(), loneChords("Intro", "", "C", "", "D"))
        assertEquals(listOf(0, 3), loneChords("G", "The river runs along", "", "G", "And nobody is home", "Key:", "G"))
    }

    /** The lines of [texts], a song whose book shows its chords, that are rows of one chord, none of them right under another. */
    private fun loneChords(vararg texts: String): List<Int> {
        val lines = ChordSheet.ofPlainText(texts.joinToString("\n")).pages.single().lines.mapIndexed { index, line ->
            Rendered(texts[index], DoubleArray(texts[index].length) { it.toDouble() }, line)
        }
        val candidates = lines.map(ChordSheetChordWords::chordTokens)
        val runs = Array(lines.size) { index -> if (candidates[index] == null) null else index..index }
        return ChordSheetLoneChords.of(lines, LineFeatures.of(lines), candidates, runs).toList().withIndex().filter { it.value }.map { it.index }
    }
}
