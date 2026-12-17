/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.SectionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProChartFromChordsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun sungOf(text: String) = ChordProChartFromChords.sungSectionsOf(ChordProParser.parse(text))

    /** What each grid of [text] plays, in order: its label and its heard bars' chords. */
    private fun heard(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { grid ->
        grid.label to grid.bars.joinToString(" ") { bar -> bar.chords.joinToString("~") { it.name ?: "-" } }
    }

    private val song = text(
        "{title: Song}",
        "{start_of_verse: Verse 1}",
        "[G]Words and [C]more",
        "[C]Again and [D]on",
        "{end_of_verse}",
        "",
        "{start_of_chorus}",
        "[Em]Sing it [D]loud",
        "{end_of_chorus}",
        "",
        "{start_of_verse}",
        "No chords here",
        "{end_of_verse}",
        "",
        "{chorus: Last chorus}",
    )

    @Test
    fun `the sections are read in the order they are sung with a recalled chorus and the labels the song gives`() {
        assertEquals(
            listOf(
                SungSection(SectionType.Verse, "Verse 1", isRecall = false, lines = listOf(listOf("G", "C"), listOf("C", "D"))),
                SungSection(SectionType.Chorus, null, isRecall = false, lines = listOf(listOf("Em", "D"))),
                SungSection(SectionType.Chorus, "Last chorus", isRecall = true, lines = listOf(listOf("Em", "D"))),
            ),
            sungOf(song),
        )
    }

    @Test
    fun `a chord repeated on the next line is a bar of its own and every line fills at least two bars`() {
        val verse = sungOf(song).first()
        val section = ChordProChartFromChords.sectionOf("Verse 1", verse.lines, beatsPerBar = 4)
        val written = ChordProGridSections.withChartInserted(song, ChordProGridSections.chartLineOf(song), listOf(section))
        assertEquals(
            text("{title: Song}", "", "{start_of_grid: Verse 1}", "| G | C | C | D |", "{end_of_grid}", ""),
            written.lines().take(6).joinToString("\n", postfix = "\n"),
        )
        assertEquals(listOf("Verse 1" to "G C C D"), heard(written))
    }

    /** Bad Moon Rising's chorus and verse, as the song writes them. */
    private val badMoonRising = text(
        "{start_of_verse}",
        "[D]I see the [A]bad [G]moon a-[D]rising,",
        "[D]I see [A]trouble [G]on the [D]way,",
        "{end_of_verse}",
        "",
        "{start_of_chorus}",
        "[G]Don't go around tonight,",
        "Well, it's [D]bound to take your life,",
        "[A]There's a [G]bad moon on the [D]rise.",
        "{end_of_chorus}",
    )

    @Test
    fun `bad moon rising’s chorus is charted as its hand written grid`() {
        val chorus = sungOf(badMoonRising)[1]
        val section = ChordProChartFromChords.sectionOf("Chorus", chorus.lines, beatsPerBar = 4)
        assertEquals(listOf("G", "G", "D", "D", "A", "G", "D", "D"), section.bars.map { it.single().single() })
    }

    @Test
    fun `a line of four chords is a bar each and a line of more is half a bar each made up to whole bars`() {
        val verse = sungOf(badMoonRising)[0]
        assertEquals(8, ChordProChartFromChords.sectionOf("Verse", verse.lines, beatsPerBar = 4).bars.size)
        assertEquals(listOf(2, 2, 2, 2, 8), ChordProChartFromChords.beatsOf(chords = 5, beatsPerBar = 4))
        assertEquals(listOf(4, 4, 8), ChordProChartFromChords.beatsOf(chords = 3, beatsPerBar = 4))
        assertEquals(listOf(8), ChordProChartFromChords.beatsOf(chords = 1, beatsPerBar = 4))
        assertEquals(listOf(1, 1, 1, 1, 2), ChordProChartFromChords.beatsOf(chords = 5, beatsPerBar = 3))
        assertEquals(List(8) { 2 } + 16, ChordProChartFromChords.beatsOf(chords = 9, beatsPerBar = 4))
        assertEquals(emptyList<Int>(), ChordProChartFromChords.beatsOf(chords = 0, beatsPerBar = 4))
    }

    @Test
    fun `a chord changed by its stepper lasts its own bars and a line of none takes no bar`() {
        val section = ChordProChartFromChords.sectionOfChords(
            "Chorus",
            listOf(listOf(ChartChord("Em", 12), ChartChord("D", 4)), listOf(ChartChord("G", 0)), listOf(ChartChord("C", 4))),
            beatsPerBar = 4,
        )
        val written = ChordProGridSections.withChartInserted(text("{title: Song}"), 1, listOf(section))
        assertEquals(text("{title: Song}", "", "{start_of_grid: Chorus}", "| Em | Em | Em | D |", "| C |", "{end_of_grid}"), written)
    }

    /** The grid lines [lines] of chords, each a chord's name and its beats, are written as in bars of [beatsPerBar]. */
    private fun written(beatsPerBar: Int, vararg lines: List<Pair<String, Int>>): List<String> {
        val section = ChordProChartFromChords.sectionOfChords(null, lines.map { line -> line.map { (name, beats) -> ChartChord(name, beats) } }, beatsPerBar)
        return ChordProGridSections.withChartInserted(text("{title: Song}"), 1, listOf(section)).lines().filter { it.startsWith("|") }
    }

    @Test
    fun `two chords a bar in 4 4 share it a cell each and a chord a beat fills a bar of four`() {
        assertEquals(listOf("| G C | D G |"), written(4, listOf("G" to 2, "C" to 2, "D" to 2, "G" to 2)))
        assertEquals(listOf("| G C D G |"), written(4, listOf("G" to 1, "C" to 1, "D" to 1, "G" to 1)))
        assertEquals(listOf("| G . . C |"), written(4, listOf("G" to 3, "C" to 1)))
    }

    @Test
    fun `a chord running past its bar is written again in the next and a 3 4 bar takes a cell a beat where its chords differ`() {
        assertEquals(listOf("| Am . . C | C . F G |"), written(4, listOf("Am" to 3, "C" to 3, "F" to 1, "G" to 1)))
        assertEquals(listOf("| D . A | A |"), written(3, listOf("D" to 2, "A" to 4)))
        assertEquals(listOf("| D A G |"), written(3, listOf("D" to 1, "A" to 1, "G" to 1)))
    }

    @Test
    fun `a line ending inside a bar has its last chord fill the rest and a chord written again on the next line starts a bar of its own`() {
        assertEquals(listOf("| G C | D | D |"), written(4, listOf("G" to 2, "C" to 2, "D" to 2), listOf("D" to 4)))
        assertEquals(listOf("| G C D . |"), written(4, listOf("G" to 1, "C" to 1, "D" to 1)))
        assertEquals(listOf("| G C | C D |"), written(4, listOf("G" to 2, "C" to 2), listOf("C" to 2, "D" to 2)))
    }

    @Test
    fun `a section left out of the chart is not written and the others keep their order`() {
        val sung = sungOf(song)
        val chart = sung.filterIndexed { index, _ -> index != 1 }.map { ChordProChartFromChords.sectionOf(it.label ?: "Chorus", it.lines, 4) }
        val written = ChordProGridSections.withChartInserted(song, ChordProGridSections.chartLineOf(song), chart)
        assertEquals(listOf("Verse 1" to "G C C D", "Last chorus" to "Em D"), heard(written))
    }

    @Test
    fun `a chord sheet’s marks and annotations are no chords and a section cut by a comment stays one`() {
        val sheet = text(
            "{start_of_verse: Intro}",
            "[*Riff][G] [C] x2",
            "{comment: Softly}",
            "[D]Words [D/F#]here",
            "{end_of_verse}",
            "Plain [Am]paragraph [N.C.]",
        )
        assertEquals(
            listOf(
                SungSection(SectionType.Verse, "Intro", isRecall = false, lines = listOf(listOf("G", "C"), listOf("D", "D/F#"))),
                SungSection(SectionType.Paragraph, null, isRecall = false, lines = listOf(listOf("Am", "N.C."))),
            ),
            sungOf(sheet),
        )
    }

    @Test
    fun `the section at the caret is its environment or its paragraph and its chart goes after it`() {
        val text = text("{title: Song}", "", "{start_of_chorus}", "[Em]Sing [D]it", "{end_of_chorus}", "", "[G]A [C]paragraph", "[D]two lines", "", "No chords")
        val chorus = ChordProChartFromChords.sectionAt(text, text.indexOf("Sing"))
        assertEquals(SungSection(SectionType.Chorus, null, isRecall = false, lines = listOf(listOf("Em", "D"))), chorus?.section)
        assertEquals(5, chorus?.line)
        val paragraph = ChordProChartFromChords.sectionAt(text, text.indexOf("two"))
        assertEquals(listOf(listOf("G", "C"), listOf("D")), paragraph?.section?.lines)
        assertEquals(8, paragraph?.line)
        val inserted = ChordProGridSections.withChartInserted(text, paragraph!!.line, listOf(ChordProChartFromChords.sectionOf(null, paragraph.section.lines, 4)))
        assertEquals(text("{title: Song}", "", "{start_of_chorus}", "[Em]Sing [D]it", "{end_of_chorus}", "", "[G]A [C]paragraph", "[D]two lines", "", "{start_of_grid}", "| G | C | D | D |", "{end_of_grid}", "", "No chords"), inserted)
        assertNull(ChordProChartFromChords.sectionAt(text, text.indexOf("No chords")))
        assertNull(ChordProChartFromChords.sectionAt(text, text.indexOf("\n\n") + 1))
    }

    @Test
    fun `the section at the caret is found in a file written with bare carriage returns`() {
        val text = listOf("{title: Song}", "", "{start_of_chorus}", "[Em]Sing [D]it", "{end_of_chorus}", "", "[G]A [C]paragraph").joinToString("\r")
        assertEquals(listOf(listOf("G", "C")), ChordProChartFromChords.sectionAt(text, text.indexOf("paragraph"))?.section?.lines)
        assertEquals(listOf(listOf("Em", "D")), ChordProChartFromChords.sectionAt(text, text.indexOf("Sing"))?.section?.lines)
    }

    @Test
    fun `the section at the caret has the chords the text names so that its chart reads back as them`() {
        mapOf("German" to listOf("C", "H", "Em"), "Latin" to listOf("Do", "Si", "Mim"), "standard" to listOf("C", "B", "Bb")).forEach { (notation, names) ->
            val text = text("{start_of_verse}", names.joinToString(" ") { "[$it]la" }, "{end_of_verse}")
            val at = ChordProChartFromChords.sectionAt(text, text.indexOf("la"))!!
            assertEquals(listOf(names), at.section.lines, notation)
            val written = ChordProGridSections.withChartInserted(text, at.line, listOf(ChordProChartFromChords.sectionOf("Verse", at.section.lines, beatsPerBar = 4)))
            val heard = ChordProGrids.gridsOf(ChordProParser.parse(written)).single().passesPlayed(1).flatMap { bar -> bar.chords.map { it.name } }
            assertEquals(sungOf(text).single().lines.single(), heard.distinct(), notation)
        }
    }
}
