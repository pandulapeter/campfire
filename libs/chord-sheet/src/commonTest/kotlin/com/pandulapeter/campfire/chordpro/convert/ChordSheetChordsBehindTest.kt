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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetChordsBehindTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    /** A line of a page set in proportional type: [words] from the left edge, and [chords] at [x]. */
    private fun line(words: String, chords: String = "", x: Double = 300.0, size: Double = 10.0): ChordSheet.Line {
        fun spans(text: String, start: Double) = text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * size / 2, start + (index + 1) * size / 2, size = size) }
        return ChordSheet.Line(spans(words, 40.0) + spans(chords, x))
    }

    private fun page(vararg lines: ChordSheet.Line) = ChordSheet.Page(lines.toList())

    private val blank = ChordSheet.Line(emptyList())

    @Test
    fun `chords are read behind words whose every letter carries a mark however far they stand`() {
        val songs = listOf(
            "Hindi" to listOf("मेरे साथी", "तुम्हारी रातों में", "मेरी रानी"),
            "Bengali" to listOf("তোমার কাছে", "তুমি যাবে", "মোরা গাহি"),
            "Telugu" to listOf("రావే జాబిల్లి", "రారా కృష్ణా", "మేలుకో రాజా"),
        )
        songs.forEach { (language, lines) ->
            for (gap in 2..8) {
                val song = convert(lines.joinToString("\n", prefix = "The Mill\n\n", postfix = "\n") { it + " ".repeat(gap) + "Am  G" })
                assertTrue(lines.joinToString("\n") { "$it [Am] [G]" } in song, "$language, $gap spaces:\n$song")
            }
        }
    }

    @Test
    fun `chords printed behind the words end their lines`() {
        val song = convert("The Mill\n\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\nI ever knew\n")

        assertTrue("The river runs by [a] [e]\nand carries leaves [C] [G] [C]\nof every autumn [F]\nI ever knew" in song, song)
    }

    @Test
    fun `chords spelled out or in Latin are read behind the words too`() {
        val german = convert("The Mill\n\nThe river runs by           fis cis\nand carries leaves          A E\nof every autumn             fis\n")
        val latin = convert("The Mill\n\nThe river runs by           Do Sol\nand carries leaves          Re La\nof every autumn             Fa\n")

        assertTrue("runs by [F#m] [C#m]\nand carries leaves [A] [E]\nof every autumn [F#m]" in german, german)
        assertTrue("runs by [Do] [Sol]\nand carries leaves [Re] [La]\nof every autumn [Fa]" in latin, latin)
    }

    @Test
    fun `chords behind the words of a printed page end their lines`() {
        val song = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    page(
                        line("The Mill", size = 16.0),
                        blank,
                        line("The river runs by", "a e"),
                        line("and carries leaves", "C G C"),
                        line("of every single autumn as it goes down to the sea", "F"),
                        line("I ever knew", "C"),
                    ),
                ),
            ),
        ).single()

        assertTrue("The river runs by [a] [e]\nand carries leaves [C] [G] [C]\n" in song, song)
        assertTrue("as it goes down to the sea [F]\nI ever knew [C]" in song, song)
    }

    @Test
    fun `a chord beside a line under its chord row is one more of that row`() {
        val song = convert("The Mill\n\nAm        C\nThe river runs by\nG         D\nand carries leaves          C\nAm        C\nof every autumn\nG         D\nI ever knew                 C\n")

        assertTrue("[G]and carrie[D]s leaves [C]" in song && "[G]I ever kne[D]w [C]" in song, song)
    }

    @Test
    fun `a page whose chord row stands beside a lyric with more chords behind it keeps its rows`() {
        val song = convert("The Mill\n\nAm        C\nThe river runs by           Am\nG         D\nand carries leaves          C\nAm        C\nof every autumn             G\n")

        assertTrue("[Am]The river [C]runs by" in song, song)
    }

    @Test
    fun `chords behind lines with rows over them do not say the song has its chords there`() {
        val song = convert("Green River Stone\n\nG        C\ngreen river stone here     D\nG        C\npaper lantern hill now     D\nG        C\nsilver button box here     D\nyellow window by the door  G\n")

        assertTrue("[G]green riv[C]er stone here" in song && "[G]paper lan[C]tern hill now" in song && "[G]silver bu[C]tton box here" in song, song)
    }

    @Test
    fun `an intro right over a verse leaves the chords behind its words where they are`() {
        val short = convert("Green River Stone\n\nC  G\ngreen river stone here      C  G\npaper lantern hill now      F  C\nsilver button box here      E\n")
        assertTrue("green river stone here [C] [G]\npaper lantern hill now [F] [C]\nsilver button box here [E]\n" in short, short)
        val verses = convert("Green River Stone\n\nC  G\ngreen river stone here      C  G\npaper lantern hill now      F  C\n\nC  G\nsilver button box here      Am  E\nyellow window by the door   F  G\n")
        assertTrue("green river stone here [C] [G]\npaper lantern hill now [F] [C]\n" in verses && "silver button box here [Am] [E]\nyellow window by the door [F] [G]\n" in verses, verses)
        val long = convert("Green River Stone\n\nC G a F\ngreen river stone here      C  G\npaper lantern hill now      F  C\nsilver button box here      a  E\nyellow window by the door   F  G\n")
        assertTrue("\ngreen river stone here [C] [G]\n" in long, long)
    }

    @Test
    fun `syllables sung behind a gap are no chords`() {
        val text = convert("The Mill\n\ntra la la      la la la\nhey la la      la la\nhey my my      la la la la\nThe river runs by\n")

        assertFalse('[' in text, text)
    }

    @Test
    fun `an ordinary space before a name leaves it sung`() {
        val song = convert("The Mill\n\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\nand so do e\n")

        assertTrue("and so do e" in song, song)
    }

    @Test
    fun `a section’s name keeps the row behind it under it`() {
        val song = convert("The Mill\n\nIntro                       C G D\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\n")

        assertTrue("Intro}\n[C] [G] [D]" in song, song)
    }

    @Test
    fun `a line sung twice keeps its count behind its chords`() {
        val song = convert("The Mill\n\nThe river runs by           a e x2\nand carries leaves          (C G) C\nof every autumn             Fisz\n")

        assertTrue("The river runs by [a] [e] [*x2]\nand carries leaves [C] [G] [C]\nof every autumn [F#]" in song, song)
    }

    @Test
    fun `a book printing its chords behind the words needs one line of a song to say so`() {
        fun words(text: String) = line(text, "C G")
        val pages = List(6) { page ->
            page(*(listOf(line("The Mill of $page", size = 18.0), blank) + (if (page == 5) listOf(words("One lone line")) else List(4) { words("The river runs by") }) + line("without a chord")).toTypedArray())
        }
        val songs = ChordSheetConverter.convert(ChordSheet(pages))

        assertTrue("One lone line [C] [G]" in songs.last(), songs.last())
    }

    @Test
    fun `chords in brackets among the words stay where they are to the last one`() {
        val line = "      [B] The river [Em] runs by  [B]\n\n"
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("The Mill\n\n" + "      B                 Em\n\n".repeat(3) + line.repeat(4)), isPage = true).single()

        assertTrue("[B] The river [Em] runs by  [B]" in song, song)
    }

    @Test
    fun `bars drawn behind the words are left out of them`() {
        val song = convert("The Mill\n\nThe river runs by           | a | e |\nand carries leaves          | C | G |\nof every autumn             | F |\n")

        assertTrue("The river runs by [a] [e]\nand carries leaves [C] [G]" in song, song)
    }

    @Test
    fun `one line ends in chords only where the song’s rows play them`() {
        fun song(line: String) = convert("The Mill\n\nAm   C\nThe river runs by\n\n$line\n")

        assertTrue("and carries leaves [C]\n" in song("and carries leaves          C"))
        assertTrue("A>let it ring [C]\n" in song("A>let it ring          C"))
        assertTrue("and carries leaves [C] [F7] [*2x]\n" in song("and carries leaves          C  F7  2x"))
        for (line in listOf("and carries leaves          G", "Chords for beginners:       C", "and carries D leaves        C", "and carries leaves C", "leaves          C")) {
            assertTrue("[C]\n" !in song(line).substringAfter("runs by") && "[G]" !in song(line), song(line))
        }
    }

    @Test
    fun `chords behind a lyric with a slash between them are two`() {
        val song = convert("The Mill\n\nC    D\nThe river runs by\n\nand carries leaves          C / D\n")

        assertTrue("[C/D]" !in song && "[D]" in song.substringAfter("leaves"), song)
    }

    @Test
    fun `a letter or a word sung right under the row’s last chord stays sung`() {
        for ((row, words) in listOf("C     G     Am" to "Tell me who I Am", "G     A      D" to "Give me vitamin D", "E    A    B" to "What of plan B", "E   A   B" to "Talking to Mr. B", "E   A   B" to "From me to you, A")) {
            val song = convert("The Mill\n\n$row\n$words")

            assertTrue(words in song.replace(Regex("\\[[A-G]m?]"), ""), song)
        }
    }

    @Test
    fun `an interlude a blank line over a verse leaves the chords behind its words where they are`() {
        val verses = convert("Bieszczady\n\ne D C G\n\nKiedy rano wstaje slonce nad gora      a F\nIde sciezka przez las      d E\n\ne D C G\n\nDrugi raz wstaje slonce nad gora       a F\nIde dalej przez las\n\ne D C G\n\nKoniec drogi\n")
        val lines = convert("Bieszczady\n\n" + listOf("Kiedy rano wstaje slonce      a F", "Ide sciezka przez las         d E", "Drugi raz wstaje slonce       a F").joinToString("\n\n") { "e D C G\n\n$it" })

        assertTrue("[e] [D] [C] [G]\n\nKiedy rano wstaje slonce nad gora [a] [F]\nIde sciezka przez las [d] [E]\n" in verses && "Drugi raz wstaje slonce nad gora [a] [F]\n" in verses, verses)
        for (line in listOf("Kiedy rano wstaje slonce [a] [F]", "Ide sciezka przez las [d] [E]", "Drugi raz wstaje slonce [a] [F]")) assertTrue(line in lines, lines)
    }

    @Test
    fun `a name no word is spelled as stays a chord right under one of its row`() {
        for (name in listOf("F#m7", "G")) {
            val song = convert("The Mill\n\nAm        C\nThe river runs by\nG                   Bm7\nand carries leaves  $name\n${name.padEnd(10)}C\nof every autumn\n")

            assertTrue("[Bm7]" in song && "[$name]\n" in song && "]$name\n" !in song, song)
        }
    }

    @Test
    fun `a row of names run together is not cut into words and a chord`() {
        val song = convert("The Mill\n\nLAm      RE\nThe river runs along\nRE       SOL\nAnd nobody is home\n\nsim7LA DOSOL    RE\nBeside the old mill")

        assertTrue("\nsim7LA DOSOL    RE\n" in song, song)
    }

    @Test
    fun `a row with a name misspelt or run together is not cut into words and chords`() {
        for (row in listOf("Fa     Do     SOl7+      LAm     RE", "Sol    Re     SoI        RE      LAm")) {
            val song = convert("The Mill\n\nLAm      RE\nThe river runs along\nRE       SOL\nAnd nobody is home\n\n$row\nBeside the old mill")

            assertTrue("Beside the old mill" in song.replace(Regex("\\[[^\\]]+]"), ""), song)
        }
        val rows = listOf("lam      re", "re       sol", "sim7LA         re", "DOSOL la       re", "sim7LA         sol")
        val song = convert("The Mill\n\n" + rows.joinToString("") { "$it\nThe river runs beside the mill\n" })
        assertTrue("sim7LA" !in song && "DOSOL" !in song && "[Sim7]" in song, song)
    }

    @Test
    fun `a row of letters with two run together is not cut into words and chords`() {
        val row = "C   d   gC      F"
        val song = convert("The Mill\n\nd        F\nThe river runs along\nC        d\nAnd nobody is home\n\n$row\n\nd        F\nBeside the old mill")

        assertTrue("\n[C] [d] [*gC] [F]\n" in song, song)
    }

    @Test
    fun `a row whose chords have remarks in braces is not cut into words and chords`() {
        val rows = listOf(line("C          G7"), line("The river runs along"), line("G          C"), line("And nobody is home"), line("   G{pause}   (/)      G7{pause}      C"), line("Beside the mill the wheel goes round and round"))
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(line("The Mill", size = 16.0), blank) + rows)))).single()

        assertTrue(song.lines().any { "G7{pause}" in it && it.endsWith(" C") }, song)
    }

    @Test
    fun `a line sung on the names of notes ends in its chords`() {
        assertTrue("La mi dolore [G]" in convert("The Mill\n\nC        G\nThe river runs along\n\nLa mi dolore         G"))
    }

    @Test
    fun `a line sung in capitals on the names of notes keeps the chords behind it`() {
        val song = convert("The Mill\n\nThe river runs by           a e\nand carries leaves          C G C\nSI, MI AMOR                 Am E7\nof every autumn             F\n")

        assertTrue("SI, MI AMOR [Am] [E7]" in song, song)
    }

    @Test
    fun `chords behind the words stay before the ones the row over them holds further right`() {
        val song = convert("The Mill\n\nAm     C\nThe river runs by\nF      G\nand on\n\n                                  F\nand carries leaves       Am  C\nto the sea")

        assertTrue(Regex("leaves.*\\[Am].*\\[C].*\\[F]").containsMatchIn(song), song)
    }

    @Test
    fun `a note in italics before a row is no line with its chords behind it`() {
        val noted = line("no strum", "C    /    F", x = 160.0).let { line -> line.copy(spans = line.spans.map { if (it.start < 100.0) it.copy(isItalic = true) else it }) }
        val song = ChordSheetConverter.convert(ChordSheet(listOf(page(line("The Mill", size = 16.0), blank, line("C              F"), line("The river runs by the mill"), blank, noted, blank, line("And nobody is home"))))).single()

        assertTrue("[*no strum] [C] / [F]" in song, song)
    }

    @Test
    fun `chords typed over a line and again behind it are read once`() {
        val song = convert("The Mill\n\nAm       C\nThe river runs by\n\nAm                    C  G\nBeside us             C  G\n")

        assertTrue("[Am]Beside us [C] [G]\n" in song, song)
    }

    @Test
    fun `a title keeps its key off its own line`() {
        val song = convert("The Mill                    C\n\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\n")

        assertFalse("[C]The Mill" in song || "The Mill [C]" in song, song)
    }

    @Test
    fun `a paste is read with the chords behind its words`() {
        val text = ChordSheetConverter.convertFragment("Hello you               C\nThe river runs by           a e\nand carries leaves          C G C\nof every autumn             F\n")

        assertEquals("Hello you [C]\nThe river runs by [a] [e]\nand carries leaves [C] [G] [C]\nof every autumn [F]\n", text)
    }

    @Test
    fun `reading chords behind the words takes time in proportion to the song`() {
        assertTakesTimeInProportion(wholeSize = 200_000, inputOf = { size -> "The Mill\n\n" + "The river runs by           a e\n".repeat(size / 32) }) { convert(it) }
    }
}
