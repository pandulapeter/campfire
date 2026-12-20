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

class ChordSheetChordPlacementTest {

    @Test
    fun `a chord set a rounding before a glyph’s start is sung on that glyph - after a hyphen too`() {
        val lyric = "Dwelt a miner, forty-niner, and his daughter, Clementine."
        val lyricLine = glyphs(lyric)
        val chordLine = ChordSheet.Line(
            listOf(
                chord("C", lyricLine, lyric.indexOf("niner")),
                chord("G7", lyricLine, lyric.indexOf("daughter")),
                chord("C", lyricLine, lyric.indexOf("tine")),
            ),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chordLine, lyricLine)))), guessesTitle = false).single()

        assertTrue("forty-[C]niner, and his [G7]daughter, Clemen[C]tine." in result, result)
    }

    @Test
    fun `chords over one long measured span take time in proportion to their number`() {
        // A layout that measures a whole line as one span, with a chord over every word of it.
        fun sheet(words: Int): ChordSheet {
            val lyric = "la ".repeat(words).trimEnd()
            val chords = ChordSheet.Line(List(words) { ChordSheet.Span("C", it * 18.0, it * 18.0 + 6.0, SIZE) })
            return ChordSheet(listOf(ChordSheet.Page(listOf(chords, ChordSheet.Line(listOf(ChordSheet.Span(lyric, 0.0, lyric.length * 6.0, SIZE)))))))
        }
        assertTakesTimeInProportion(wholeSize = 16_000, inputOf = ::sheet) { ChordSheetConverter.convert(it, guessesTitle = false) }
        assertEquals("[C]la ".repeat(3).trimEnd(), ChordSheetConverter.convert(sheet(3), guessesTitle = false).single().trim())
    }

    @Test
    fun `a long lyric spaced with no-break spaces under a chord takes time in proportion to its length`() {
        // A Word paragraph is one line, however long, and its words may be spaced with no-break spaces.
        fun sheet(words: Int): ChordSheet {
            val lyric = List(words) { "la" }.joinToString("\u00a0")
            val chords = ChordSheet.Line(listOf(ChordSheet.Span("C", 0.0, 6.0, SIZE), ChordSheet.Span("G", 18.0, 24.0, SIZE)))
            return ChordSheet(listOf(ChordSheet.Page(listOf(chords, ChordSheet.Line(listOf(ChordSheet.Span(lyric, 0.0, lyric.length * 6.0, SIZE)))))))
        }
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::sheet) { ChordSheetConverter.convert(it, guessesTitle = false) }
    }

    @Test
    fun `chords held with dashes are a chord row - the dashes no part of it`() {
        val sheet = "C-------C-------\n\nG       Am--Am7  C--------\nGive me one more chance now"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertTrue(result.startsWith("[C] [C]\n\n[G]Give me [Am]one [Am7]more [C]chance now"), result)
    }

    @Test
    fun `chords padded with runs of dots are a chord row`() {
        val sheet = "G....C......D\nWalk with me down the road\n..Am...Em\nAll along the way"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertTrue(result.startsWith("[G]Walk [C]with me [D]down the road\nAl[Am]l alo[Em]ng the way"), result)
    }

    @Test
    fun `a sharp typed in front of its letter in a right-to-left sheet is read as the letter’s own`() {
        val sheet = "#Fm       Bm\nسلام ای دوست من\n#F#       Em\nسلام ای یار من"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertEquals("[Bm]سلام ای د[F#m]وست من\n[Em]سلام ای ی[F#]ار من", result.trim())
    }

    @Test
    fun `a sharp typed in front of its letter is read in parentheses too`() {
        val sheet = "#Fm       (#C)\nسلام ای دوست من"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertEquals("[C#]سلام ای دوس[F#m]ت من", result.trim())
    }

    @Test
    fun `a chord right of a right-to-left lyric’s first letter hangs from that letter`() {
        val sheet = "Em   F#m\n سلام ای دوست من"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertEquals("[F#m]سلام [Em]ای دوست من", result.trim())
    }

    @Test
    fun `right-to-left chord rows spaced only after their chords keep those spaces at the right`() {
        val sheet = "F#m\nسلام ای دوست من\nC#m        \nسلام ای یار من\nF#m  Bm     \nسلام ای دوست من"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertEquals("[F#m]سلام ای دوست من\nسلام ای [C#m]یار من\nسلام [Bm]ای د[F#m]وست من", result.trim())
    }

    @Test
    fun `one right-to-left chord row ending in spaces is read as the rest`() {
        val sheet = "F#m      Bm   \nسلام ای دوست من"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()

        assertEquals("[Bm]سلام ای [F#m]دوست من", result.trim())
    }

    @Test
    fun `a gap a layout opens in a word for a chord is no word break - a word space with no glyph drawn is`() {
        // Each part starts where its chord does, a little past where the part before ends; "nem" and "hat" stand a space apart.
        val parts = listOf("Ma ", "nem", "hat rám a ", "józan", "ság sza", "va.")
        val gaps = listOf(0.0, 2.5, 3.37, 2.5, 2.5, 2.5)
        val lyricLine = glyphs(parts.joinToString(""), gaps = parts.indices.associate { index -> parts.take(index).sumOf { it.length } to gaps[index] })
        val chordLine = ChordSheet.Line(
            listOf("C", "G", "Em", "C", "C/B", "Am").mapIndexed { index, name -> chord(name, lyricLine, parts.take(index).sumOf { it.length }) },
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chordLine, lyricLine)))), guessesTitle = false).single()

        assertTrue("[C]Ma [G]nem [Em]hat rám a [C]józan[C/B]ság sza[Am]va." in result, result)
    }

    @Test
    fun `a chord over the last stretch of a wide syllable is sung on the next one - over a narrow letter’s it is not`() {
        // Each syllable (a consonant with its vowel sign, a conjunct) a glyph of its own, as wide as two Latin letters.
        val syllables = listOf("ना", "म", " ", "प्या", "र")
        var x = 40.0
        val lyricLine = ChordSheet.Line(
            syllables.map { syllable ->
                val width = if (syllable == " ") 3.37 else 12.0
                ChordSheet.Span(syllable, x, x + width, SIZE).also { x += width }
            },
        )
        val starts = lyricLine.spans.map { it.start }
        // Two points before the next syllable's start: past the end of the one under it by a sixth of its width.
        val chordLine = ChordSheet.Line(
            listOf(ChordSheet.Span("C", starts[1] - 2.0, starts[1] + 6.0, SIZE, isBold = true), ChordSheet.Span("G", starts[4] - 2.0, starts[4] + 6.0, SIZE, isBold = true)),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chordLine, lyricLine)))), guessesTitle = false).single()
        assertTrue("ना[C]म प्या[G]र" in result, result)

        // The same two points before a letter are more than half of an `i`, which they are still over.
        val latin = glyphs("Clementine")
        val latinChord = ChordSheet.Line(listOf(ChordSheet.Span("C", latin.spans[8].start - 2.0, latin.spans[8].start + 6.0, SIZE, isBold = true)))
        val latinResult = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(latinChord, latin)))), guessesTitle = false).single()
        assertTrue("Clement[C]ine" in latinResult, latinResult)

        // A CJK character is an em wide, a syllable a glyph as an Indic one is.
        val cjk = "我爱你中国".mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 14.0, index * 14.0 + 14.0, 14.0) }
        val cjkChords = ChordSheet.Line(listOf(ChordSheet.Span("C", 11.0, 19.0, 14.0), ChordSheet.Span("G", 40.0, 48.0, 14.0)))
        val cjkResult = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(cjkChords, ChordSheet.Line(cjk))))), guessesTitle = false).single()
        assertTrue("我[C]爱你[G]中国" in cjkResult, cjkResult)
    }

    @Test
    fun `a chord over the last stretch of a European letter drawn as wide as half an em stays on it`() {
        mapOf(
            4.2 to "[Am]Hold on to me tonight [G]",
            9.8 to "H[Am]old on to me tonight [G]",
            15.4 to "Ho[Am]ld on to me tonight [G]",
            29.4 to "Hold [Am]on to me tonight [G]",
            43.4 to "Hold on [Am]to me tonight [G]",
            70.7 to "Hold on to me [Am]tonight [G]",
            76.3 to "Hold on to me t[Am]onight [G]",
        ).forEach { (x, expected) -> assertEquals(expected, overWideLetters("Hold on to me tonight", x)) }
        assertTrue(overWideLetters("Привет мой друг", 4.2).startsWith("[Am]Привет "))
        assertTrue(overWideLetters("გამარჯობა მეგობარო", 4.2).startsWith("[Am]გამარჯობა "))
    }

    /** [text] drawn a glyph a span as a PDF lays it out, every letter 0.556 em wide (Helvetica's `o`), with `Am` at [x]. */
    private fun overWideLetters(text: String, x: Double): String {
        var end = 0.0
        val lyric = ChordSheet.Line(
            text.map { c ->
                val width = if (c == ' ') 2.78 else 5.56
                ChordSheet.Span(c.toString(), end, end + width, 10.0).also { end += width }
            },
        )
        val chords = ChordSheet.Line(listOf(ChordSheet.Span("Am", x, x + 12, 10.0), ChordSheet.Span("G", end + 20, end + 26, 10.0)))
        return ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chords, lyric)))), guessesTitle = false).single().trim()
    }

    /** [text] drawn glyph by glyph in a proportional type, whose glyphs' edges a layout rounds, [gaps] left before the glyphs they name. */
    private fun glyphs(text: String, gaps: Map<Int, Double> = emptyMap()): ChordSheet.Line {
        var x = 40.0
        return ChordSheet.Line(
            text.mapIndexed { index, c ->
                x += gaps[index] ?: 0.0
                val width = when (c) {
                    'i', 'l', '.', ',', ' ' -> 3.37
                    'm', 'w' -> 10.51
                    '-' -> 5.52
                    else -> 7.04
                }
                ChordSheet.Span(c.toString(), x, x + width, SIZE).also { x += width }
            },
        )
    }

    /** A bold chord over the glyph [index] of [lyric], set where a layout measuring the text on its own puts it: a rounding short. */
    private fun chord(name: String, lyric: ChordSheet.Line, index: Int): ChordSheet.Span {
        val start = lyric.spans[index].start - 0.01
        return ChordSheet.Span(name, start, start + name.length * 8.0, SIZE, isBold = true)
    }

    private companion object {
        const val SIZE = 14.52
    }
}
