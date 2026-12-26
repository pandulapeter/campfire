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

class SongStructureTest {

    private fun convertText(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    @Test
    fun `a grid’s shape printed over it is the grid’s not a section’s label`() {
        fun line(text: String, bold: Boolean = false, size: Double = 12.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 7.0, (index + 1) * 7.0, size, isBold = bold) })
        // ChordPro reads a shape's x in lowercase only, so a printed X is written as one.
        listOf("4x4", "4X4").forEach { shape ->
            val lines = listOf(
                line("Song", bold = true, size = 20.0),
                line(shape, bold = true, size = 11.0),
                line("| A7 . . . | D7 . . . |", bold = true),
                line("| E7 . . . | A7 . . . |", bold = true),
                line("Verse", bold = true, size = 11.0),
                line("A7          D7", bold = true),
                line("Woke up this morning"),
            )
            assertEquals(
                "{title: Song}\n\n{start_of_grid: 4x4}\n| A7 . . . | D7 . . . |\n| E7 . . . | A7 . . . |\n{end_of_grid}\n" +
                    "{start_of_verse: Verse}\n[A7]Woke up this [D7]morning\n{end_of_verse}\n",
                ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
                shape,
            )
        }
    }

    @Test
    fun `a lyric in italics with one upright sign keeps the chords over it whatever small word it holds`() {
        // The sign is drawn a little over the letter before it, as kerned type is.
        fun line(text: String, isItalic: Boolean = false) = ChordSheet.Line(
            text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0 - if (c == ',') 0.5 else 0.0, (index + 1) * 6.0, 10.0, isItalic = isItalic && c != ',') },
        )
        val lines = listOf(
            line("Luna"),
            ChordSheet.Line(emptyList()),
            line("    C    a      F"),
            line("Sus luna e alba pe cer,", isItalic = true),
            line("C        G"),
            line("Noapte de vara", isItalic = true),
        )
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()
        assertTrue("Sus [C]luna [a]e alba [F]pe cer," in song, song)
    }

    @Test
    fun `verses numbered at the start of their first line are verse sections under their numbers`() {
        val sheet = """
            |Am           C
            |1. Hello my old friend
            |G
            |Sing it again
            |
            |Am           C
            |2. The second verse is here
            |G
            |Sing it again
            |
            |In 1. place a line is sung
        """.trimMargin()
        assertEquals(
            "{start_of_verse: 1}\n[Am]Hello my [C]old friend\n[G]Sing it again\n{end_of_verse}\n\n" +
                "{start_of_verse: 2}\n[Am]The second [C]verse is here\n[G]Sing it again\n{end_of_verse}\n\nIn 1. place a line is sung\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single(),
        )
    }

    @Test
    fun `a verse’s number on a line of its own or from a second verse on opens the verse under it`() {
        val alone = "1.\nAm           C\nHello my old friend\nSing it again\n\n2.\nAm           C\nThe second verse is here\nSing it again"
        assertEquals(
            "{start_of_verse: 1}\n[Am]Hello my old [C]friend\nSing it again\n{end_of_verse}\n\n" +
                "{start_of_verse: 2}\n[Am]The second ve[C]rse is here\nSing it again\n{end_of_verse}\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(alone), guessesTitle = false).single(),
        )
        val fromTwo = "Am    C\nHello my old friend\nSing it again\n\nAm    C\n2. The second verse\nSing it again\n\nAm    C\n3.The third verse\nSing it again"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(fromTwo), guessesTitle = false).single()
        assertTrue(result.contains("{start_of_verse: 2}\n[Am]The [C]second verse\n"), result)
        assertTrue(result.contains("{start_of_verse: 3}\n[Am]The [C]third verse\n"), result)
    }

    @Test
    fun `a heading in a sheet that leaves its verses unlabelled names only the paragraph under it`() {
        val sheet = "G     C\nFirst verse here\n\nChorus:\nD     G\nSing the chorus\n\nG     C\nSecond verse here"
        assertEquals(
            "[G]First [C]verse here\n\n{start_of_chorus: Chorus}\n[D]Sing [G]the chorus\n{end_of_chorus}\n\n[G]Second [C]verse here\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single(),
        )
    }

    @Test
    fun `a pickup sung straight into the first heading leaves its section to the next heading`() {
        val sheet = "    G\nOh,\n[Verse 1]\nG         C\nFirst line here\nG          C\nSecond line here\n\nG         C\nThird line here\n\n[Chorus]\nD     G\nSing the chorus"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()
        assertTrue(
            "{start_of_verse: Verse 1}\n[G]First line [C]here\n[G]Second line [C]here\n\n[G]Third line [C]here\n\n{end_of_verse}" in result,
            result,
        )
    }

    @Test
    fun `a heading over a long run of blank lines takes time in proportion to them`() {
        // Only the structure is timed: reading each line costs enough to hide what it does at every blank one.
        assertTakesTimeInProportion(
            wholeSize = 200_000,
            inputOf = { size ->
                val texts = listOf("G     C", "First verse here", "", "Chorus:") + List(size) { "" } + "Sing the chorus"
                val lines = ChordSheet.ofPlainText(texts.joinToString("\n")).pages.single().lines.mapIndexed { index, line ->
                    Rendered(texts[index], DoubleArray(texts[index].length) { it.toDouble() }, line)
                }
                val kinds = listOf(LineKind.CHORD, LineKind.LYRIC, LineKind.BLANK, LineKind.SECTION) + List(size) { LineKind.BLANK } + LineKind.LYRIC
                val features = LineFeatures.of(lines)
                val candidates = lines.map { it.row?.tokens }
                val structure = { SongStructure.of(lines, features, kinds, candidates, emptySet(), emptyMap(), convertParentheses = false) }
                structure
            },
        ) { structure ->
            val _ = structure()
        }
    }

    @Test
    fun `a heading in a sheet labelling its first verse too holds every paragraph up to the next heading`() {
        val sheet = "Verse 1:\nG     C\nFirst verse here\n\nG     C\nStill the verse\n\nChorus:\nD     G\nSing the chorus"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()
        assertTrue("{start_of_verse: Verse 1}\n[G]First [C]verse here\n\n[G]Still [C]the verse\n" in result, result)
    }

    private fun converted(sheet: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet.trimMargin())).single()

    @Test
    fun `a sheet that heads no verse ends each section with its paragraph`() {
        assertEquals(
            "{start_of_chorus: Chorus}\n[C]Sing it [G]out\n{end_of_chorus}\n\n[C]Walking down the [G]road\n\n{start_of_bridge: Bridge}\n[F]Over we [C]go\n{end_of_bridge}\n\n[C]Walking down again [G]now\n",
            converted(
                """
                |Chorus:
                |C       G
                |Sing it out
                |
                |C                G
                |Walking down the road
                |
                |Bridge:
                |F       C
                |Over we go
                |
                |C                  G
                |Walking down again now
                """,
            ),
        )
    }

    @Test
    fun `a sheet that heads a verse keeps every stanza to the next heading`() {
        assertEquals(
            "[C]Before it all [G]starts\n\n{start_of_chorus: Chorus}\n[C]Sing it [G]out\n\n[C]Sing it [G]in\n\n{end_of_chorus}\n{start_of_verse: Verse 2}\n[C]Walking down the [G]road\n{end_of_verse}\n",
            converted(
                """
                |C             G
                |Before it all starts
                |
                |Chorus:
                |C       G
                |Sing it out
                |
                |C       G
                |Sing it in
                |
                |Verse 2:
                |C                G
                |Walking down the road
                """,
            ),
        )
    }

    @Test
    fun `a sheet that heads its verses over staves alone keeps every stanza to the next heading`() {
        val staff = "e|--0--2--|\nB|--1--3--|"
        fun chorusUnder(heading: String) = converted("[$heading]\n$staff\n\n[Chorus]\nC       G\nSing it out\n\nC       G\nSing it in").substringAfter("{start_of_chorus: Chorus}").substringBefore("{end_of_chorus}")

        assertEquals(true, "Sing it [G]in" in chorusUnder("Verse 1"))
        assertEquals(false, "Sing it [G]in" in chorusUnder("Verse riff"))
    }

    @Test
    fun `a chorus heading standing apart from another verse recalls the chorus`() {
        val sheet = """
                |Verse 1:
                |C                G
                |Walking down the road
                |
                |Chorus:
                |C       G
                |Sing it out
                |
                |Verse 2:
                |C               G
                |Walking up the hill
                |
                |Chorus
                |
                |C       G
                |%s
        """
        val start = "{start_of_verse: Verse 1}\n[C]Walking down the [G]road\n\n{end_of_verse}\n{start_of_chorus: Chorus}\n[C]Sing it [G]out\n\n{end_of_chorus}\n" +
            "{start_of_verse: Verse 2}\n[C]Walking up the [G]hill\n\n{end_of_verse}\n"
        assertEquals("$start{chorus}\n\n[C]Sleeping [G]now\n", converted(sheet.replace("%s", "Sleeping now")))
        // The chorus written out again under its heading is no verse.
        assertEquals("$start{start_of_chorus: Chorus}\n\n[C]Sing it [G]out\n{end_of_chorus}\n", converted(sheet.replace("%s", "Sing it out")))
    }

    @Test
    fun `a label naming no kind of section over a tab is the tab’s`() {
        val tab = "e|--0--2--|\nB|--1--3--|"
        assertEquals(
            "{comment: Intro}\n[C] [G]\n\n{start_of_tab: Part 1 of 2}\n$tab\n{end_of_tab}\n\n{start_of_tab: Part 2 of 2}\n$tab\n{end_of_tab}\n",
            converted("Intro:\nC G\n\nPart 1 of 2\n\n$tab\n\nPart 2 of 2\n$tab"),
        )
    }

    @Test
    fun `a word beside a staff leaves the tab’s section open`() {
        val tab = "e|--0--2--|\nB|--1--3--|"
        assertEquals(
            "{start_of_intro: Intro}\n{start_of_tab}\n$tab\n{end_of_tab}\ngtr2\n{start_of_tab}\n$tab\n{end_of_tab}\n{end_of_intro}\n\n[C]Walking down the [G]road\n",
            converted("Intro:\n$tab\ngtr2\n$tab\n\nC                G\nWalking down the road"),
        )
    }

    @Test
    fun `a passage played on chords alone holds nothing of the verse after it`() {
        val song = converted("בית 1:\nC   G\nשלום לך\n\nמעבר:\nC G\n\nC   G\nשלום לך")
        assertEquals(true, "{start_of_bridge: מעבר}\n[C] [G]\n{end_of_bridge}\n\n" in song, song)
    }

    @Test
    fun `a line drawn under a stanza is a blank line and no lyric`() {
        assertEquals(
            "{start_of_verse: Verse}\n[C]Walking down the [G]road\n\n[C]Walking up the [G]hill\n{end_of_verse}\n",
            converted("Verse:\nC                G\nWalking down the road\n---\nC              G\nWalking up the hill"),
        )
    }

    @Test
    fun `verses numbered in parentheses or apart from their words are verse sections`() {
        assertEquals(
            "{title: Road}\n\n{start_of_verse: 1}\n[C]Walking down the [G]road\nAll day\n{end_of_verse}\n\n{start_of_verse: 2}\n[C]Walking up the [G]hill\nAll night\n{end_of_verse}\n",
            converted("Road\n\n(1)\nC                G\nWalking down the road\nAll day\n\n(2)\n\nC              G\nWalking up the hill\nAll night"),
        )
    }

    @Test
    fun `a known heading or a bracketed label before a chord row is cut from it`() {
        assertEquals(
            "{comment: Intro}\n[Em] [D] [G]\n\n{comment: Wamp}\n[G]\n\n[C]Walking down the [G]road\n",
            converted("Intro Em D G\n\n[Wamp] G\n\nC                G\nWalking down the road"),
        )
    }

    @Test
    fun `chords played on their own after a section’s last words stand outside it`() {
        assertEquals(
            "{start_of_verse: Verse 1}\n[C]Walking down the [G]road\n{end_of_verse}\n\n[F] [C]\n\n{start_of_verse: Verse 2}\n[C]Walking up the [G]hill\n{end_of_verse}\n",
            converted("Verse 1:\nC                G\nWalking down the road\n\nF C\n\nVerse 2:\nC              G\nWalking up the hill"),
        )
    }

    @Test
    fun `chords after a section’s last words go with the notes on how they are played`() {
        val result = converted("Verse 1:\nC                G\nWalking down the road\n\n(Play twice)\nF#m7 C\n\nVerse 2:\nC              G\nWalking up the hill")
        assertEquals(true, "road\n{end_of_verse}" in result, result)
    }

    @Test
    fun `one chord after a section’s last words is its last bar`() {
        val result = converted("Verse 1:\nC                G\nWalking down the road\n\nF#m7\n\nVerse 2:\nC              G\nWalking up the hill")
        assertEquals(true, "[G]road\n\n[F#m7]\n{end_of_verse}" in result.replace("\n\n{end", "\n{end"), result)
    }

    @Test
    fun `a heading asking for the chorus again recalls it whatever follows`() {
        assertEquals(
            "{start_of_chorus: Chorus}\n[C]Sing it [G]out\n{end_of_chorus}\n\n[C]Walking down the [G]road\n\n{chorus: Repeat chorus}\n[C]Walking up the [G]hill\n",
            converted("Chorus:\nC       G\nSing it out\n\nC                G\nWalking down the road\n\nRepeat chorus\nC              G\nWalking up the hill"),
        )
    }

    @Test
    fun `verses numbered in one form are read beside titles numbered in another`() {
        val result = converted("Road\n\n3) Other roads\n\n1. Walking down the road\nAll day\n\n2. Walking up the hill\nAll night\n\nC   G")
        assertEquals(true, "{start_of_verse: 1}\nWalking down the road\nAll day\n{end_of_verse}" in result, result)
    }

    @Test
    fun `a staff under a blank line goes on its section`() {
        val staff = "e|---0---2---|\nB|---1---3---|\nG|---0---2---|"
        val result = converted("Chorus:\n$staff\nSing it out\n\n$staff\nSing it loud\n\nWalking down the road")
        assertEquals(true, "Sing it loud\n{end_of_chorus}\n\nWalking" in result, result)
    }

    @Test
    fun `a numbered verse goes on past a blank line where the choruses are headed`() {
        val result = converted("Road\n\nC   G   Am\n\n1. Walking down the road\nAll day\n\nAnd all the week\n\nChorus:\nC   G\nSing it out\n\n2. Walking up the hill\nAll night")
        assertEquals(true, "{start_of_verse: 1}\nWalking down the road\nAll day\n\nAnd all the week\n" in result, result)
    }

    @Test
    fun `a cue in brackets among a section’s words is a comment inside it`() {
        val result = converted("[Verse]\n(Riff 1)\nC      G\nWalking down\n\n[Chorus]\nC      G\nSing it out")
        assertEquals(true, "{start_of_verse: Verse}\n{comment: Riff 1}\n[C]Walking" in result, result)
    }

    @Test
    fun `an interlude played like the intro is a comment`() {
        val result = converted("C  G\nWalking down the road\n\nמעבר כמו הפתיחה\n\nC  G\nWalking up the hill")
        assertEquals(true, "{comment: מעבר כמו הפתיחה}" in result, result)
        val bracketed = converted("C  G\nWalking down the road\n\n[מעבר כמו הפתיחה]\n\nC  G\nWalking up the hill")
        assertEquals(true, "{comment: מעבר כמו הפתיחה}" in bracketed, bracketed)
    }

    @Test
    fun `the empty strings of a staff without names are no rules drawn`() {
        val result = converted("C  G\nWalking down the road\n\n--------\n--2--3--\n--------\n\nC  G")
        assertEquals(true, "--------\n--2--3--\n--------\n" in result, result)
    }

    @Test
    fun `a verse likened to the intro stays a verse`() {
        val result = converted("C  G\nWalking down the road\n\nVerse 2 (same as intro)\nC  G\nWalking up the hill")
        assertEquals(true, "{start_of_verse: Verse 2 (same as intro)}" in result, result)
    }

    @Test
    fun `a rule under a heading parts it as a blank line does`() {
        val result = converted("Chorus:\nC  G\nSing it out\n\nChorus\n------\n\nOutro\n-----\nC G Am")
        assertEquals(true, "{end_of_chorus}\n\n{chorus}\n" in result, result)
    }

    @Test
    fun `a chorus first written after dots is no recall`() {
        val result = converted("C  G\nWalking down the road\n\nChorus...\nC  G\nSing it out\n\nC  G\nWalking up the hill\n\nChorus...")
        assertEquals(true, "{start_of_chorus: Chorus}\n[C]Sin" in result && result.trimEnd().endsWith("{chorus}"), result)
    }

    @Test
    fun `a chorus heading closing its verse recalls the chorus`() {
        val result = converted("1.)\nC   G\nWalking down the road\n\nCHORUS:\nC   G\nSing it out\n2.)\nWalking up the hill\nCHORUS\n3.)\nWalking all the day\nCHORUS\nWalking home again")
        assertEquals(2, result.split("{chorus}").size - 1, result)
        assertEquals(true, "{end_of_chorus}\n{start_of_verse: 2}\nWalking up" in result, result)
    }

    @Test
    fun `a chorus labelled on its own first line ends the numbered verse before it`() {
        val result = converted("Road\n\nC   G   Am\n\n1. Walking down the road\nAll day\n\nR: Sing it out\nSing it loud\n\n2. Walking up the hill\nAll night\n\nR:")
        assertEquals(true, "All day\n{end_of_verse}\n\n{start_of_chorus: R}\nSing it out\nSing it loud\n{end_of_chorus}\n\n{start_of_verse: 2}" in result, result)
        assertEquals(true, result.trimEnd().endsWith("{chorus}"), result)
    }

    @Test
    fun `a chorus asked for again is a recall unless its words are written under it`() {
        val sheet = "Chorus:\nC   G\nSing it out\n\nC   G\nWalking down the road\n\nRepeat chorus\nC   G\n"
        assertEquals(true, "{chorus: Repeat chorus}" in converted(sheet + "Walking up the hill"), converted(sheet + "Walking up the hill"))
        assertEquals(true, "{start_of_chorus: Repeat chorus}" in converted(sheet + "Sing it out"), converted(sheet + "Sing it out"))
    }

    @Test
    fun `an outro in brackets right under the last chorus ends it`() {
        val result = converted("[Chorus]\nC       G\nSing it out\n(Outro)\nC G Am F")
        assertEquals(true, result.indexOf("{end_of_chorus}") in 0..<result.indexOf("Outro"), result)
    }

    @Test
    fun `a heading of one word under a chord keeps its own row`() {
        val result = converted("Intro\nAm\nCoro\nAm      G\nla la la")
        assertEquals(true, "{start_of_chorus: Coro}" in result, result)
    }

    @Test
    fun `a row over a direction or a verse’s number or a count stands above it`() {
        for (under in listOf("N.C.", "4/4", "x4", "(4 times)", "(x3, very short)")) {
            val song = convertText("Am      C\nThe river runs\n\nAm      C\n$under\n\nAm      C\nBeside the mill")
            assertTrue("[Am] [C]\n$under" in song, song)
        }
        val numbered = convertText("Am    C    G\n1.\nAm      C\nThe river runs\nBeside the mill\n\n2.\nAm      C\nThe wheel goes round\nAnd nobody is home")
        assertTrue("[Am] [C] [G]" in numbered.substringBefore("{start_of_verse: 1}") && "[Am]The rive[C]r" in numbered.substringAfter("{start_of_verse: 1}"), numbered)
    }

    @Test
    fun `an echo sung in parentheses keeps its chords`() {
        val song = convertText("Am      C\nThe river runs\nAm      C\n(oh, the river)\nG       Am\n1 2 3 4 5 6 7 8\nC       G\n(2x) la la la (hey)")
        assertTrue("[Am](oh, the [C]river)" in song && "[G]1 2 3 4" in song && "[C](2x) la [G]la la (hey)" in song, song)
    }

    @Test
    fun `a word among chords in italics is a remark beside something upright and sung in a line of italics alone`() {
        fun italicRow(upright: String) = "A D gently E $upright".mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0, isItalic = index < 13) }
        fun song(upright: String) = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(ChordSheet.Line(italicRow(upright))))))).single()

        assertTrue("[A] [D] [*gently] [E]" in song("(2x)"), song("(2x)"))
        assertTrue("gently" in song("") && "[*gently]" !in song(""), song(""))
    }

    @Test
    fun `a lyric in italics behind its label is sung though its first word reads as a chord`() {
        fun line(upright: String, italic: String = "") =
            ChordSheet.Line((upright + italic).mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0, isItalic = index >= upright.length) })
        val blank = ChordSheet.Line(emptyList())
        fun song(behindLabel: String): String {
            val lines = listOf(line("Dm      C"), line("The river runs along"), blank, line("Refren:", behindLabel), line("G       C"), line("", "And nobody is home"))
            return ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()
        }

        assertTrue("Am clad the mill in stone" in song(" Am clad the mill in stone") && "[G]And" in song(" Am clad the mill in stone"), song(" Am clad the mill in stone"))
        // With no word beside it, a chord in italics is one.
        assertTrue("[Am]" in song(" Am"), song(" Am"))
    }

    @Test
    fun `a label before a line in italics heads its section whatever small word the line holds`() {
        fun line(upright: String, italic: String = "") =
            ChordSheet.Line((upright + italic).mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0, isItalic = index >= upright.length) })
        val lines = listOf(line("        C       G"), line("Refren:", " Luna e alba pe cer"), line("Am      G"), line("", "Noapte de vara"))
        val song = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()

        assertTrue("{start_of_chorus: Refren}" in song, song)
    }

    @Test
    fun `a passage opening with rows of chords alone holds every one of them up to the first lyric`() {
        val song = converted("בית 1:\nC   G\nשלום לך\n\nמעבר:\nC G\n\nAm F\n\nC G\n\nC   G\nשלום לך")
        assertTrue("{start_of_bridge: מעבר}\n[C] [G]\n\n[Am] [F]\n\n[C] [G]\n{end_of_bridge}\n\n" in song, song)
    }

    @Test
    fun `a passage only played goes on past a sign between its rows of chords`() {
        val song = converted("בית 1:\nC   G\nשלום לך\n\nמעבר:\nC G\nAm\n→\nF G\n\nC   G\nשלום לך")
        assertTrue("[F] [G]" in song.substringAfter("{start_of_bridge").substringBefore("{end_of_bridge}"), song)
    }

    @Test
    fun `a passage only played ends before a line of single letters sung under chords`() {
        val song = converted("בית 1:\nC   G\nשלום לך\n\nמעבר:\nC G\n\nC   G\nO, o, o, o")
        assertTrue('O' in song && 'O' !in song.substringAfter("{start_of_bridge").substringBefore("{end_of_bridge}"), song)
    }

    @Test
    fun `a passage only played ends before one word sung under chords`() {
        val song = converted("בית 1:\nC   G\nשלום לך\n\nמעבר:\nC G\n\nC   G\nHallelujah")
        assertTrue('H' in song && 'H' !in song.substringAfter("{start_of_bridge").substringBefore("{end_of_bridge}"), song)
    }

    @Test
    fun `a passage that is sung goes on past its blank line in a song that heads its verses`() {
        val song = converted("בית 1:\nC   G\nשלום לך\n\nמעבר:\nC   G\nשלום לי\n\nC   G\nשלום לך\n\nבית 2:\nC   G\nשלום לנו")
        // The heading's own words, and the two stanzas under it.
        assertEquals(3, song.substringAfter("{start_of_bridge").substringBefore("{end_of_bridge}").lines().count { line -> line.any { it in 'א'..'ת' } }, song)
    }

    @Test
    fun `a chorus goes on over a blank line where the next stanza sings one of its lines again`() {
        val start = "C  G\nWalking down the road\n\nChorus:\nC  G\nSing it out\nAnd sing it loud\n\nC  G\n"
        val result = converted(start + "Sing it out\nUntil the day\n\nC  G\nWalking up the hill")
        assertTrue("Until the day\n{end_of_chorus}\n\n" in result, result)
        val other = converted(start + "Walking up the hill")
        assertTrue("And sing it loud\n{end_of_chorus}\n\n" in other, other)
        val answered = converted("C  G\nWalking down the road\n\nChorus:\nC  G\nSing it out\n\nC  G\nSing it out\nUntil the day")
        assertTrue(" out\n{end_of_chorus}\n\n" in answered, answered)
    }

    @Test
    fun `verses under a bare number each are verse sections and any other bare number is a line of its own`() {
        val first = "C                G\nWalking down the road\nAll day"
        val second = "C              G\nWalking up the hill\nAll night"
        val song = converted("Road\n\n1\n$first\n\nAm    C    G\n2\n$second")
        assertTrue("{start_of_verse: 1}\n[C]Walking down the [G]road\nAll day\n{end_of_verse}" in song, song)
        assertTrue("[Am] [C] [G]" in song.substringBefore("{start_of_verse: 2}") && "{start_of_verse: 2}\n[C]Walking up" in song, song)
        val counted = converted("Road\n\n1\n$first\n\n3\n$second")
        assertTrue("start_of_verse" !in counted, counted)
    }

    @Test
    fun `a chorus after a verse headed later still ends where the lyrics return to the edge of the first verse`() {
        val result = converted(
            "Road\n\nC       G\nThe river runs\nThe wheel goes round\n\nChorus:\n    Sing it out\n    And sing it loud\n\nVerse 2:\nThe mill is old\nThe boat is gone\n\n" +
                "Chorus:\n    Sing it out\n    And sing it loud\n\nThe ferry waits below\nAnd nobody will come",
        )
        assertTrue("And sing it loud\n{end_of_chorus}\n\nThe ferry waits below" in result, result)
    }
}
