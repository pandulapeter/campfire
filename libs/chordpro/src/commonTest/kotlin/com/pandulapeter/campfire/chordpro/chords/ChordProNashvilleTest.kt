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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProNashvilleTest {

    private fun nashville(name: String, key: String = "C") = ChordProNashville.number(name, ChordProNashville.tonicOf(key)!!, isRoman = false)
    private fun roman(name: String, key: String = "C") = ChordProNashville.number(name, ChordProNashville.tonicOf(key)!!, isRoman = true)

    private fun lyricChords(song: ChordProSong) = song.blocks.flatMap { block ->
        when (block) {
            is ChordProBlock.Section -> listOf(block)
            is ChordProBlock.ChorusRecall -> block.blocks.filterIsInstance<ChordProBlock.Section>()
            else -> emptyList()
        }
    }.flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().flatMap { line -> line.chords.map { it.name } }

    private fun shown(text: String, notation: ChordNotation = ChordNotation.NASHVILLE, transposition: Int = 0) =
        ChordProNotation.toNotation(ChordProTransposer.transpose(ChordProParser.parse(text), transposition), notation)

    @Test
    fun `every step is numbered in a major key`() {
        assertEquals(
            listOf("1", "b2", "2", "b3", "3", "4", "#4", "5", "b6", "6", "b7", "7"),
            listOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B").map { nashville(it) },
        )
        assertEquals(listOf("1", "4", "5", "6-"), listOf("Bb", "Eb", "F", "Gm").map { nashville(it, key = "Bb") })
        assertEquals(listOf("1", "4", "5", "6-", "#4"), listOf("E", "A", "B", "C#m", "A#").map { nashville(it, key = "E") })
        // The steps between are written the same whatever the accidentals say.
        assertEquals("#4", nashville("Gb"))
        assertEquals("b7", nashville("A#"))
    }

    @Test
    fun `a half diminished and a diminished chord are signed however the file spells them`() {
        assertEquals(listOf("7ø7", "7°", "7°7", "4ma7"), listOf("Bh7", "B0", "B07", "Fma7").map { nashville(it) })
        assertEquals(listOf("viiø7", "vii°", "vii°7", "IVma7"), listOf("Bh7", "B0", "B07", "Fma7").map { roman(it) })
        assertFalse(ChordProNashville.isDegree("5h7"))
    }

    @Test
    fun `a minor chord is written with a dash and every other quality is kept`() {
        assertEquals("6-", nashville("Am"))
        assertEquals("6-7", nashville("Am7"))
        assertEquals("6-7", nashville("Ami7"))
        assertEquals("6-7b5", nashville("Amin7b5"))
        assertEquals("6-maj7", nashville("Ammaj7"))
        assertEquals("1maj7", nashville("Cmaj7"))
        assertEquals("1M7", nashville("CM7"))
        assertEquals("7dim", nashville("Bdim"))
        assertEquals("5sus4", nashville("Gsus4"))
        assertEquals("1(7)", nashville("C7"))
        assertEquals("1(6/9)", nashville("C6/9"))
    }

    @Test
    fun `a bass note is a step of its own`() {
        assertEquals("5/7", nashville("G/B"))
        assertEquals("2/#4", nashville("D/f#"))
        assertEquals("(4)", nashville("(F)"))
    }

    @Test
    fun `a word that is no chord is left as it is`() {
        assertEquals("N.C.", nashville("N.C."))
        assertEquals("Chorus 2x", nashville("Chorus 2x"))
    }

    @Test
    fun `a minor key is numbered from its own tonic`() {
        listOf("Am", "A minor", "a-moll", "Am (capo 2)").forEach { key ->
            assertEquals(listOf("1-", "b6", "b3", "b7", "5(7)"), listOf("Am", "F", "C", "G", "E7").map { nashville(it, key) }, key)
        }
        assertEquals("7°", nashville("G#°", "Am"))
        assertEquals(listOf("1-", "b6", "b3", "b7"), lyricChords(shown("{key: Em}\n[Em]a [C]b [G]c [D]d")))
    }

    @Test
    fun `a song with no key or an unreadable one stays in letters`() {
        val noKey = ChordProParser.parse("[C]a [G]b")
        assertSame(noKey, ChordProNotation.toNotation(noKey, ChordNotation.NASHVILLE))
        assertEquals(listOf("C", "G"), lyricChords(shown("{key: unknown}\n[C]a [G]b")))
        assertNull(ChordProNashville.tonicOf("Unknown"))
        assertSame(noKey, ChordProNotation.toNotation(noKey, ChordNotation.NASHVILLE, fallbackKey = "unknown"))
    }

    @Test
    fun `a song with no key is counted from the key its chords suggest which it still does not name`() {
        val noKey = ChordProTransposer.transpose(ChordProParser.parse("[G]a [C]b [D]c\n{transpose: 2}\n[G]d"), 0)
        val song = ChordProNotation.toNotation(noKey, ChordNotation.ROMAN, fallbackKey = "G")

        assertEquals(listOf("I", "IV", "V", "I"), lyricChords(song))
        assertNull(song.metadata.key)
        assertEquals(mapOf("G" to "I", "C" to "IV", "D" to "V", "A" to "I"), ChordProNotation.shownNames(noKey, ChordNotation.ROMAN, fallbackKey = "G"))
    }

    @Test
    fun `a key the file names wins over the one its chords suggest`() {
        assertEquals(listOf("5", "1"), lyricChords(ChordProNotation.toNotation(ChordProParser.parse("{key: C}\n[G]a [C]b"), ChordNotation.NASHVILLE, fallbackKey = "G")))
        assertEquals(listOf("G", "C"), lyricChords(ChordProNotation.toNotation(ChordProParser.parse("[G]a [C]b"), ChordNotation.GERMAN, fallbackKey = "G")))
    }

    @Test
    fun `the key stays in letters and so does the key a modulation names`() {
        val song = shown("{key: G}\n[G]a [C]b\n{transpose: 2}\n{key: A}\n[G]c [C]d")

        assertEquals("G", song.metadata.key)
        assertTrue(song.blocks.filterIsInstance<ChordProBlock.Transpose>().single().key.orEmpty().all { it.isLetter() })
        // The stretch after the modulation was moved up by two, and is counted from the key it moved to.
        assertEquals(listOf("1", "4", "1", "4"), lyricChords(song))
    }

    @Test
    fun `a chorus recalled after a modulation reads the same numbers`() {
        val song = shown("{key: C}\n{soc}\n[C]a [F]b [G]c\n{eoc}\n{transpose: 2}\n{chorus}")

        assertEquals(listOf("1", "4", "5", "1", "4", "5"), lyricChords(song))
    }

    @Test
    fun `a transposed song is numbered the same`() {
        assertEquals(lyricChords(shown("{key: C}\n[C]a [Am]b [F]c [G7]d")), lyricChords(shown("{key: C}\n[C]a [Am]b [F]c [G7]d", transposition = 5)))
        assertEquals("F", shown("{key: C}\n[C]a", transposition = 5).metadata.key)
    }

    @Test
    fun `grids - comments and the chord rows of tabs are numbered`() {
        val song = shown("{key: C}\n{start_of_grid}\n| C . F . |\n{end_of_grid}\n{start_of_tab}\nC    G\ne|--0----3--|\n{end_of_tab}\n{c: Intro: [G] [Am]}")
        val lines = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }

        assertEquals(listOf("1", "4"), lines.filterIsInstance<ChordProLine.Grid>().single().tokens.filterIsInstance<GridToken.Chord>().map { it.name })
        assertEquals("Intro: [5] [6-]", song.blocks.filterIsInstance<ChordProBlock.Comment>().single().text)
        assertEquals("1    5", lines.filterIsInstance<ChordProLine.Tab>().first().text)
    }

    @Test
    fun `the definitions are left in letters`() {
        val song = shown("{key: C}\n{define: G base-fret 1 frets 3 2 0 0 0 3}\n[G]a")

        assertEquals("G", song.metadata.definitions.single().name)
    }

    @Test
    fun `Roman numerals carry the quality in the numeral`() {
        assertEquals(listOf("I", "IV", "V", "vi"), listOf("C", "F", "G", "Am").map { roman(it) })
        assertEquals("V7", roman("G7"))
        assertEquals("ii7", roman("Dm7"))
        assertEquals("vii°", roman("Bdim"))
        assertEquals("viiø7", roman("Bm7b5"))
        assertEquals("viiø7", roman("Bø7"))
        assertEquals("I+", roman("Caug"))
        assertEquals("I+", roman("C+"))
        assertEquals("IVmaj7", roman("Fmaj7"))
        assertEquals("Vsus4", roman("Gsus4"))
        assertEquals("V/7", roman("G/B"))
        assertEquals("I/3", roman("C/E"))
        assertEquals("i°7", roman("Cdim7"))
        assertEquals("vi6", roman("Am6"))
        assertEquals("viMaj7", roman("AmMaj7"))
        assertEquals(
            listOf("I", "bII", "II", "bIII", "III", "IV", "#IV", "V", "bVI", "VI", "bVII", "VII"),
            listOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B").map { roman(it) },
        )
        assertEquals(listOf("i", "ii", "biii", "iv", "v", "vi", "bvii"), listOf("Cm", "Dm", "Ebm", "Fm", "Gm", "Am", "Bbm").map { roman(it) })
    }

    @Test
    fun `a minor key is numbered from its own tonic in numerals too`() {
        assertEquals(listOf("i", "bVI", "bIII", "bVII", "V7"), lyricChords(shown("{key: Am}\n[Am]a [F]b [C]c [G]d [E7]e", ChordNotation.ROMAN)))
    }

    @Test
    fun `a degree is recognized as a page shows it`() {
        listOf(
            "1", "6-", "b7", "5(7)", "5/7", "1(6/9)", "2-7", "#4", "bVII", "viiø7", "IV/3", "vii°", "I+", "V7", "ii7", "b7(7sus4)", "#4(6/9)",
            "5(7)/7", "1(7)(b9)", "(5(7))", "2(7alt)", "1(add9)",
        ).forEach {
            assertTrue(ChordProNashville.isDegree(it), it)
        }
        listOf("I", "Iv", "IIII", "8", "Verse", "Intro", "x2", "b", "VIIII").forEach { assertFalse(ChordProNashville.isDegree(it), it) }
    }

    @Test
    fun `a row of numbers over a staff travels with its columns and a lyric line of I does not`() {
        assertTrue(ChordProChordNames.isDisplayedChordName("6-", ChordNotation.NASHVILLE))
        assertTrue(ChordProChordNames.isDisplayedChordName("Sol", ChordNotation.LATIN))
        assertTrue(ChordProChordNames.isDisplayedChordName("IV", ChordNotation.ROMAN))
        assertEquals(
            listOf(listOf("    6-", "Hello darkness"), listOf("1", "my old friend")),
            wrapPreformatted(listOf("    6-         1", "Hello darkness my old friend"), maxColumns = 14, notation = ChordNotation.NASHVILLE),
        )
        assertEquals(
            listOf(listOf("I I I I I I"), listOf("Hello darkness"), listOf("my old friend")),
            wrapPreformatted(listOf("I I I I I I", "Hello darkness my old friend"), maxColumns = 14, notation = ChordNotation.NASHVILLE),
        )
        assertEquals(
            listOf(listOf("    5(7)", "Hello darkness"), listOf("#4(6/9)", "my old friend")),
            wrapPreformatted(listOf("    5(7)       #4(6/9)", "Hello darkness my old friend"), maxColumns = 14, notation = ChordNotation.NASHVILLE),
        )
        assertEquals(
            listOf(listOf("(5(7)", "Hello darkness"), listOf("1(add9))", "my old friend")),
            wrapPreformatted(listOf("(5(7)          1(add9))", "Hello darkness my old friend"), maxColumns = 14, notation = ChordNotation.NASHVILLE),
        )
        assertEquals(
            listOf(listOf("    C(add9)", "Hello darkness"), listOf("(G)  x2", "my old friend")),
            wrapPreformatted(listOf("    C(add9)    (G)  x2", "Hello darkness my old friend"), maxColumns = 14, notation = ChordNotation.NASHVILLE),
        )
    }

    @Test
    fun `an extension that starts with a digit is set off in parentheses`() {
        assertEquals("b7(7sus4)", nashville("Bb7sus4"))
        assertEquals("b6(13)", nashville("Ab13"))
        assertEquals("#4(6/9)", nashville("F#6/9"))
        assertEquals("2(7#9)", nashville("D7#9"))
        assertEquals("1(5)", nashville("C5"))
        assertEquals("5(7)/7", nashville("G7/B"))
        assertEquals("1(6/9)/3", nashville("C6/9/E"))
        assertEquals("1(7)(b9)", nashville("C7(b9)"))
        assertEquals("1(add9)", nashville("C(add9)"))
        assertEquals("(5(7))", nashville("(G7)"))
        assertEquals("5sus", nashville("Gsus"))
        assertEquals("2-7", nashville("Dm7"))
        assertEquals("bVII7sus4", roman("Bb7sus4"))
        assertEquals(listOf("1", "5(7)"), lyricChords(shown("{key: C}\n[C]a [G7]b")))
        assertEquals(1, ChordProHighlighter.chordsOfShownText("Intro: [#4(6/9)]", ChordNotation.NASHVILLE).size)
    }

    @Test
    fun `the names a song shows are listed for its chords`() {
        val song = ChordProParser.parse("{key: C}\n[C]a [G/B]b\n{transpose: 2}\n[D]c")
        val moved = ChordProTransposer.transpose(song, 0)

        assertEquals(mapOf("C" to "1", "G/B" to "5/7", "E" to "2"), ChordProNotation.shownNames(moved, ChordNotation.NASHVILLE))
        assertEquals(mapOf("C" to "Do", "G/B" to "Sol/Si", "E" to "Mi"), ChordProNotation.shownNames(moved, ChordNotation.LATIN))
    }

    @Test
    fun `a text and a summary given a numbering are read as standard`() {
        assertEquals("Bb", ChordProParser.summarize("{key: Bb}\n[B]a", ChordNotation.NASHVILLE).metadata.key)
        assertEquals(listOf("B"), lyricChords(ChordProParser.parse("[B]a", ChordNotation.ROMAN)))
    }

    @Test
    fun `a chord’s numeral beside its letters is the one the roman notation shows`() {
        assertEquals("I", ChordProNotation.romanNumeral("C", "C"))
        assertEquals("ii", ChordProNotation.romanNumeral("Dm", "C"))
        assertEquals("V7", ChordProNotation.romanNumeral("G7", "C"))
        assertEquals("bVII", ChordProNotation.romanNumeral("Bb", "C"))
        assertEquals("II7", ChordProNotation.romanNumeral("D7", "C"))
        assertEquals("V/7", ChordProNotation.romanNumeral("G/B", "C"))
        assertEquals("♭VII", ChordProNotation.withAccidentalSigns(ChordProNotation.romanNumeral("G", "Am")!!))
        assertEquals("i", ChordProNotation.romanNumeral("Am", "A minor"))
    }

    @Test
    fun `no numeral is given for a word or against a key that is no note`() {
        assertNull(ChordProNotation.romanNumeral("N.C.", "C"))
        assertNull(ChordProNotation.romanNumeral("C", "unknown"))
    }

    private fun chord(numeral: String, key: String = "C", isOnKeyScale: Boolean = false, isCaseQuality: Boolean = true) =
        ChordProNotation.romanNumeralChord(numeral, key, isOnKeyScale, isCaseQuality)

    @Test
    fun `a numeral is read back into the chord it names in a key - spelled as the key spells`() {
        listOf("C", "Dm", "G7", "Bb", "D7", "G/B", "Bdim", "Bm7b5", "C+", "Fmaj7", "Ebsus4", "(G)").forEach { name ->
            assertEquals(name, chord(ChordProNotation.romanNumeral(name, "C")!!), name)
        }
        assertEquals("Eb", chord("bVII", "F"))
        assertEquals("F#m", chord("vi", "A"))
    }

    @Test
    fun `a numeral’s case is its quality where the sheet mixes cases`() {
        assertEquals(listOf("C", "F", "G", "Am", "Dm", "Em", "Bdim"), listOf("I", "IV", "V", "vi", "ii", "iii", "vii\u00b0").map { chord(it) })
    }

    @Test
    fun `numerals in capitals throughout name their qualities in words`() {
        assertEquals(
            listOf("C", "F", "G", "Am", "Dm7", "Bdim", "Am", "Dm7"),
            listOf("I", "IV", "V", "VIm", "IIm7", "VIIdim", "VI-", "II-7").map { chord(it, isCaseQuality = false) },
        )
    }

    @Test
    fun `numerals in small letters throughout name their qualities in words and a written minor is minor once`() {
        assertEquals(listOf("C", "F", "G", "Am", "Dm7"), listOf("i", "iv", "v", "vim", "iim7").map { chord(it, isCaseQuality = false) })
        assertEquals(listOf("Am", "Dm7", "Am"), listOf("vim", "iim7", "vi-").map { chord(it) })
    }

    @Test
    fun `a flat or a sharp before a numeral moves its step`() {
        assertEquals(listOf("F", "F", "C#m", "C#"), listOf("bVII", "\u266dVII", "#iv", "\u266fIV").map { chord(it, "G") })
        assertEquals("Bbm7", chord("\u266dvii7"))
    }

    @Test
    fun `diminished and half-diminished and augmented numerals are read by their signs and words`() {
        assertEquals(listOf("Bdim", "Bdim", "Bm7b5", "Bm7b5", "E+", "Eaug"), listOf("vii\u00b0", "viio", "vii\u00f87", "vii\u2300", "III+", "IIIaug").map { chord(it) })
    }

    @Test
    fun `an extension is kept and a numeral after a dominant’s slash is the step it is applied to and any other the bass`() {
        assertEquals(listOf("G7", "Fmaj7", "Dm7", "D7", "E", "C/E", "F/G", "G/B"), listOf("V7", "IVmaj7", "ii7", "V7/V", "V/vi", "I/iii", "IV/V", "V/7").map { chord(it) })
        assertEquals("C#dim", chord("vii\u00b0/V", "G"))
    }

    @Test
    fun `a minor key’s third - sixth and seventh are the minor scale’s only where the sheet counts on the key’s scale`() {
        assertEquals("F", chord("III", "Dm", isOnKeyScale = true))
        assertEquals("Bb", chord("VI", "Dm", isOnKeyScale = true))
        assertEquals("C", chord("VII", "D minor", isOnKeyScale = true))
        assertEquals("A7", chord("V7", "Dm", isOnKeyScale = true))
        assertEquals("Dm#5", chord("i#5", "Dm", isOnKeyScale = true))
        assertEquals("C#", chord("III", "Am"))
        assertEquals("E", chord("III", "C", isOnKeyScale = true))
    }

    @Test
    fun `no chord is read from a word or a number or against a key that is no note`() {
        listOf("Verse", "Iv", "IIII", "5", "b7", "x2", "Ix", "mix", "I.").forEach { assertNull(chord(it), it) }
        assertNull(chord("IV", "unknown"))
    }

    @Test
    fun `numbers in a comment are coloured as chords only in a numbering`() {
        assertEquals(1, ChordProHighlighter.chordsOfShownText("Intro: [5] [Verse]", ChordNotation.NASHVILLE).size)
        assertEquals(0, ChordProHighlighter.chordsOfShownText("Intro: [5] [Verse]").size)
    }

    private fun wrapPreformatted(lines: List<String>, maxColumns: Int, notation: ChordNotation) =
        ChordProTabWrapper.wrapPreformatted(lines, maxColumns, notation).map { row -> row.map { it.text } }
}
