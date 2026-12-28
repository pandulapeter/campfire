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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.GridShapes
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProGridSectionsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun chart(vararg sections: Pair<String?, String>) = text(
        "{title: Song}",
        *sections.flatMapIndexed { index, (label, row) ->
            listOfNotNull("".takeIf { index > 0 }, if (label == null) "{start_of_grid}" else "{start_of_grid: label=\"$label\"}", row, "{end_of_grid}")
        }.toTypedArray(),
    )

    /** What each grid plays, in order, as the song view plays it: its label and its heard bars' chords. */
    private fun heard(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { grid ->
        grid.label to grid.bars.joinToString(" ") { bar -> bar.chords.joinToString("~") { it.name ?: "-" } }
    }

    private fun twice(text: String, edit: (String) -> String): String {
        val once = edit(text)
        assertEquals(once, edit(once), "a second write changed the text")
        return once
    }

    @Test
    fun `the sections are the text’s grids in order with their labels bars and passes`() {
        val text = chart("Verse" to "|: G . . . | C . . . :|", null to "| D . . . | G . . . | x3", "Bridge" to "|: Am :|1 D :|2 G |")
        val sections = ChordProGridSections.sectionsOf(text)
        assertEquals(listOf(0, 1, 2), sections.map { it.environment })
        assertEquals(listOf("Verse", null, "Bridge"), sections.map { it.label })
        assertEquals(listOf(2, 3, null), sections.map { it.passes })
        assertEquals(listOf(listOf(listOf("G"), listOf(), listOf(), listOf()), listOf(listOf("C"), listOf(), listOf(), listOf())), sections[0].bars.map { it.cells })
    }

    @Test
    fun `a grid with a repeat inside it or a count on an earlier row has passes of its own`() {
        val inner = chart("A" to "| G | C :| D |")
        val earlier = text("{start_of_grid}", "| G | x2", "| C |", "{end_of_grid}")
        val counted = text("{start_of_grid}", "| G |", "| C | x2", "{end_of_grid}")
        assertNull(ChordProGridSections.sectionsOf(inner).single().passes)
        assertNull(ChordProGridSections.sectionsOf(earlier).single().passes)
        assertNull(ChordProGridSections.sectionsOf(counted).single().passes)
        assertEquals(inner, ChordProGridSections.withPasses(inner, 0, 3))
    }

    @Test
    fun `passes are written as repeat signs around the section and a count past two`() {
        val text = text("{start_of_grid: label=\"Verse\"}", "| G . . . | C . . . |", "|| D . . . | G . . . |", "{end_of_grid}")
        val twiceText = twice(text) { ChordProGridSections.withPasses(it, 0, 2) }
        assertEquals(text("{start_of_grid: label=\"Verse\"}", "|: G . . . | C . . . |", "|| D . . . | G . . . :|", "{end_of_grid}"), twiceText)
        val thrice = twice(twiceText) { ChordProGridSections.withPasses(it, 0, 3) }
        assertEquals("|| D . . . | G . . . :| x3", thrice.lines()[2])
        assertEquals(listOf("Verse" to List(3) { "G C D G" }.joinToString(" ")), heard(thrice))
        val once = twice(thrice) { ChordProGridSections.withPasses(it, 0, 1) }
        assertEquals(text("{start_of_grid: label=\"Verse\"}", "| G . . . | C . . . |", "|| D . . . | G . . . |", "{end_of_grid}"), once)
    }

    @Test
    fun `a one row section counted without signs has its passes and one with other text after its bars its own`() {
        val text = chart("Intro" to "| G | C | x2")
        assertEquals(2, ChordProGridSections.sectionsOf(text).single().passes)
        val four = ChordProGridSections.withPasses(text, 0, 4)
        assertEquals("|: G | C :| x4", four.lines()[2])
        assertEquals(listOf("Intro" to "G C G C G C G C"), heard(four))
        val commented = chart("Intro" to "| G | C | x2 fast")
        assertNull(ChordProGridSections.sectionsOf(commented).single().passes)
        assertEquals(commented, ChordProGridSections.withPasses(commented, 0, 4))
    }

    @Test
    fun `a final or double bar line given a repeat is a plain bar line once the repeat is taken off`() {
        listOf("| G | C |.", "|| G | C |").forEach { row ->
            val repeated = ChordProGridSections.withPasses(chart("Verse" to row), 0, 2)
            assertEquals("|: G | C :|", repeated.lines()[2])
            val once = ChordProGridSections.withPasses(repeated, 0, 1)
            assertEquals(chart("Verse" to "| G | C |"), once)
            assertEquals(listOf("Verse" to "G C"), heard(once))
        }
    }

    @Test
    fun `a label is written in each form a start of grid can take`() {
        fun relabel(line: String, label: String?) = ChordProGridSections.withLabel(text(line, "| G |", "{end_of_grid}"), 0, label).lines().first()
        assertEquals("{start_of_grid: Chorus}", relabel("{start_of_grid}", "Chorus"))
        assertEquals("{sog: Chorus}", relabel("{sog: Verse}", "Chorus"))
        assertEquals("{sog}", relabel("{sog: Verse}", null))
        assertEquals("{start_of_grid: shape=\"1+4x2+4\" label=\"Coda\"}", relabel("{start_of_grid: shape=\"1+4x2+4\" label='A'}", "Coda"))
        assertEquals("{start_of_grid: shape=\"1+4x2+4\" label=\"Outro\"}", relabel("{start_of_grid 1+4x2+4 Intro}", "Outro"))
        assertEquals("{start_of_grid: shape=\"1+4x2+4\"}", relabel("{start_of_grid: shape=\"1+4x2+4\" label=\"A\"}", " "))
        assertEquals("{start_of_grid: label='Say \"hi\"'}", relabel("{start_of_grid}", "Say \"hi\""))
        val relabelled = ChordProGridSections.withLabel(chart("Verse" to "| G |"), 0, "Chorus")
        assertEquals("Chorus", ChordProGridSections.sectionsOf(relabelled).single().label)
        assertEquals(relabelled, ChordProGridSections.withLabel(relabelled, 0, "Chorus"))
    }

    @Test
    fun `a section’s lines are the ones a section added is written as`() {
        val section = NewGridSection(label = "Intro", bars = listOf(listOf(listOf("G")), listOf(listOf("C"))))
        val added = ChordProGridSections.withChartInserted(text("{title: Song}"), line = 1, sections = listOf(section))
        assertEquals(ChordProGridSections.linesOf(section), added.lines().dropWhile { !it.startsWith("{start_of_grid") }.takeWhile { it.isNotEmpty() })
        assertEquals(listOf("Intro" to "G C"), heard(text(*ChordProGridSections.linesOf(section).toTypedArray())))
    }

    @Test
    fun `a label is written as the grid’s plain argument where it reads back as the same label`() {
        fun added(label: String) = ChordProGridSections.withSectionAdded(text("{title: Song}"), after = null, label = label, bars = listOf(listOf(listOf("G"))))
        fun relabelled(label: String) = ChordProGridSections.withLabel(text("{start_of_grid}", "| G |", "{end_of_grid}"), 0, label)
        val written = listOf("Intro", "Verse", "Pre-chorus", "Chorus", "Bridge", "Solo", "Outro", "Refrén", "Припев", "סולו", "サビ", "2nd chorus", "Rock 'n' roll")
        written.forEach { label ->
            listOf(added(label), relabelled(label), twice(relabelled(label)) { ChordProGridSections.withLabel(it, 0, label) }).forEach { text ->
                assertEquals("{start_of_grid: $label}", text.lines().first { it.startsWith("{start_of_grid") })
                assertEquals(label, ChordProGridSections.sectionsOf(text).single().label)
                assertEquals(listOf(label to "G"), heard(text))
            }
        }
    }

    @Test
    fun `a relabelled grid keeps a bare shape as an attribute that reads back as the same shape`() {
        fun relabel(line: String, label: String?) = ChordProGridSections.withLabel(text(line, "| G |", "{end_of_grid}"), 0, label).lines().first()
        assertEquals("{start_of_grid: shape=\"2\" label=\"Verse\"}", relabel("{start_of_grid: 2 Chorus}", "Verse"))
        assertEquals("{start_of_grid: shape=\"2\"}", relabel("{start_of_grid: 2 Chorus}", null))
        assertEquals("{start_of_grid: shape=\"4\" label=\"Intro\"}", relabel("{start_of_grid: 4}", "Intro"))
        assertEquals("{sog: shape=\"3\" label=\"Kórus\"}", relabel("{sog: 3+Intro}", "Kórus"))
        assertEquals("{sog: shape=\"1\" label=\"Припев\"}", relabel("{sog 1:Intro}", "Припев"))
        assertEquals("{start_of_grid: shape=\"4x2\" label=\"2 Chorus\"}", relabel("{start_of_grid: 4x2}", "2 Chorus"))
        assertEquals("{start_of_grid: Bridge}", relabel("{start_of_grid: 2nd chorus}", "Bridge"))
        assertEquals("{start_of_grid: shape=\"2\" label=\"Verse\"}", relabel("{start_of_grid: shape=\"2 Chorus\"}", "Verse"))
        assertEquals("{start_of_grid: label=\"Verse\"}", relabel("{start_of_grid: shape=\"Intro\"}", "Verse"))
        assertEquals("{start_of_grid: Verse}", relabel("{start_of_grid: 0 Chorus}", "Verse"))
    }

    @Test
    fun `a relabelled grid reads back with its shape and its new label`() {
        listOf("2 Chorus", "1+4x2+4 Intro", "4", "4x2", "3+Intro", "1:Intro", "2nd chorus", "1+4x2+4Intro").forEach { value ->
            val text = text("{start_of_grid: $value}", "A | C . | G . |", "{end_of_grid}")
            listOf("Verse", "2 Chorus", "Ének", null).forEach { label ->
                val relabelled = ChordProGridSections.withLabel(text, 0, label)
                val start = relabelled.lines().first().substringAfter(": ", "").removeSuffix("}")
                assertEquals(GridShapes.shapeOf(value), GridShapes.shapeOf(start), relabelled)
                assertEquals(GridShapes.marginsOf(value), GridShapes.marginsOf(start), relabelled)
                assertEquals(label, ChordProGridSections.sectionsOf(relabelled).single().label, relabelled)
                assertEquals(heard(text).single().second, heard(relabelled).single().second, relabelled)
            }
        }
    }

    @Test
    fun `a label that could be read as a shape or as attributes keeps the label attribute`() {
        val attributes = mapOf(
            "4x2" to "label=\"4x2\"",
            "1+4x2+4" to "label=\"1+4x2+4\"",
            "2 Chorus" to "label=\"2 Chorus\"",
            "3+Intro" to "label=\"3+Intro\"",
            "4" to "label=\"4\"",
            "Say \"hi\"" to "label='Say \"hi\"'",
            "a=b" to "label=\"a=b\"",
            "Coda shape=\"1+4\"" to "label='Coda shape=\"1+4\"'",
        )
        attributes.forEach { (label, value) ->
            val text = ChordProGridSections.withLabel(text("{start_of_grid}", "| G |", "{end_of_grid}"), 0, label)
            assertEquals("{start_of_grid: $value}", text.lines().first())
            assertEquals(label, ChordProGridSections.sectionsOf(text).single().label)
            assertEquals(listOf(label to "G"), heard(text))
        }
    }

    @Test
    fun `a start line written with attributes or the older shape keeps the attribute form`() {
        fun relabel(line: String) = ChordProGridSections.withLabel(text(line, "| G |", "{end_of_grid}"), 0, "Chorus").lines().first()
        assertEquals("{start_of_grid: label=\"Chorus\"}", relabel("{start_of_grid: label=\"Verse\"}"))
        assertEquals("{start_of_grid: shape=\"4x4\" label=\"Chorus\"}", relabel("{start_of_grid: shape=\"4x4\"}"))
        assertEquals("{start_of_grid: shape=\"4x2\" label=\"Chorus\"}", relabel("{start_of_grid: 4x2}"))
        assertEquals("{start_of_grid: cc=\"red\" label=\"Chorus\"}", relabel("{start_of_grid: cc=\"red\"}"))
    }

    @Test
    fun `a label is written beside an attribute whose quoted value says label and never inside it`() {
        fun relabel(line: String, label: String?) = ChordProGridSections.withLabel(text(line, "| G |", "{end_of_grid}"), 0, label).lines().first()
        assertEquals("{start_of_grid: note=\"no label='x'\" label=\"Chorus\"}", relabel("{start_of_grid: note=\"no label='x'\"}", "Chorus"))
        assertEquals("{start_of_grid: note=\"a label='x'\"}", relabel("{start_of_grid: note=\"a label='x'\" label=\"B\"}", null))
        assertEquals("{start_of_grid: a=\"1\" label=\"Y\" b=\"2\"}", relabel("{start_of_grid: a=\"1\" label = \"x\" b=\"2\"}", "Y"))
        assertEquals("{start_of_grid: a=\"1\" b=\"2\"}", relabel("{start_of_grid: a=\"1\" label = \"x\" b=\"2\"}", null))
    }

    @Test
    fun `a label written over a start of grid continued on a second line replaces both lines`() {
        val text = text("{start_of_grid: shape=\"1+4+1\" \\", "label=\"A\"}", "| G |", "{end_of_grid}")
        assertEquals("A", ChordProGridSections.sectionsOf(text).single().label)
        val relabelled = twice(text) { ChordProGridSections.withLabel(it, 0, "B") }
        assertEquals(text("{start_of_grid: shape=\"1+4+1\" label=\"B\"}", "| G |", "{end_of_grid}"), relabelled)
    }

    @Test
    fun `a label typed with a line break or braces is written on the start line alone`() {
        val relabelled = ChordProGridSections.withLabel(chart("A" to "| G |"), 0, "Verse\n{quiet}")
        assertEquals(chart("Verse quiet" to "| G |"), relabelled)
    }

    @Test
    fun `a bar appended fills the last row to four bars then starts a row inside the section’s repeat`() {
        val text = chart("Verse" to "|: G | C | D :|")
        val four = ChordProGridSections.withBarAppended(text, 0, listOf(listOf("G")))
        assertEquals("|: G | C | D | G :|", four.lines()[2])
        val five = ChordProGridSections.withBarAppended(four, 0, listOf(listOf("Em"), listOf()))
        assertEquals(listOf("|: G | C | D | G |", "| Em . :|"), five.lines().subList(2, 4))
        assertEquals(2, ChordProGridSections.sectionsOf(five).single().passes)
        assertEquals(listOf("Verse" to "G C D G Em G C D G Em"), heard(five))
    }

    @Test
    fun `a section is added after the one named or the last and plays in its place`() {
        val text = chart("Verse" to "| G | C |", "Chorus" to "| D | G |")
        val bridge = ChordProGridSections.withSectionAdded(text, after = 0, label = "Bridge", bars = listOf(listOf(listOf("Em")), listOf(listOf("C"))))
        assertEquals(listOf("Verse", "Bridge", "Chorus"), ChordProGridSections.sectionsOf(bridge).map { it.label })
        assertEquals(listOf("Verse" to "G C", "Bridge" to "Em C", "Chorus" to "D G"), heard(bridge))
        val outro = ChordProGridSections.withSectionAdded(text, after = null, label = "Outro", bars = List(5) { listOf(listOf("G")) })
        assertEquals(text + text("", "{start_of_grid: Outro}", "| G | G | G | G |", "| G |", "{end_of_grid}"), outro)
        val first = ChordProGridSections.withSectionAdded(text("{title: Song}"), after = null, label = null, bars = listOf(listOf(listOf("A"))))
        assertEquals(text("{title: Song}", "", "{start_of_grid}", "| A |", "{end_of_grid}"), first)
    }

    @Test
    fun `a section added before the first or between two lands there and plays in its place`() {
        val text = chart("Verse" to "| G | C |", "Chorus" to "| D | G |")
        val intro = ChordProGridSections.withSectionAddedBefore(text, before = 0, label = "Intro", bars = listOf(listOf(listOf("Em"))))
        assertEquals(text("{title: Song}", "", "{start_of_grid: Intro}", "| Em |", "{end_of_grid}", "", "{start_of_grid: label=\"Verse\"}", "| G | C |", "{end_of_grid}", "", "{start_of_grid: label=\"Chorus\"}", "| D | G |", "{end_of_grid}"), intro)
        val bridge = ChordProGridSections.withSectionAddedBefore(text, before = 1, label = "Bridge", bars = listOf(listOf(listOf("Em"))))
        assertEquals(listOf("Verse" to "G C", "Bridge" to "Em", "Chorus" to "D G"), heard(bridge))
        assertEquals(text, ChordProGridSections.withSectionAddedBefore(text, before = 2, label = "Outro", bars = listOf(listOf(listOf("Em")))))
    }

    @Test
    fun `a section added before another plays in what is in force there and leaves every other section’s tempo and meter`() {
        val text = text(
            "{title: Song}", "{tempo: 90}", "{time: 4/4}", "{start_of_grid: Verse}", "| G |", "{end_of_grid}",
            "", "{tempo: 140}", "{time: 3/4}", "{start_of_grid: Chorus}", "| D |", "{end_of_grid}",
        )
        fun timings(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { Triple(it.label, it.tempo, it.time) }
        val bridge = ChordProGridSections.withSectionAddedBefore(text, before = 1, label = "Bridge", bars = listOf(listOf(listOf("Em"))))
        assertEquals(listOf(Triple("Verse", "90", "4/4"), Triple("Bridge", "90", "4/4"), Triple("Chorus", "140", "3/4")), timings(bridge))
        val intro = ChordProGridSections.withSectionAddedBefore(text, before = 0, label = "Intro", bars = listOf(listOf(listOf("Em"))))
        assertEquals(listOf(Triple("Intro", "90", "4/4"), Triple("Verse", "90", "4/4"), Triple("Chorus", "140", "3/4")), timings(intro))
        assertEquals(text("{title: Song}", "{tempo: 90}", "{time: 4/4}", "", "{start_of_grid: Intro}", "| Em |", "{end_of_grid}", ""), intro.lines().take(8).joinToString("\n", postfix = "\n"))
    }

    @Test
    fun `a section added after a grid inside a chorus goes after the chorus whatever ends it`() {
        val bars = listOf(listOf(listOf("A")))
        val closed = text("{title: Song}", "{start_of_chorus}", "Sing along", "{start_of_grid: Chorus}", "| G | C |", "{end_of_grid}", "La la", "{end_of_chorus}", "", "Last words")
        assertEquals(
            text("{title: Song}", "{start_of_chorus}", "Sing along", "{start_of_grid: Chorus}", "| G | C |", "{end_of_grid}", "La la", "{end_of_chorus}", "", "{start_of_grid: Outro}", "| A |", "{end_of_grid}", "", "Last words"),
            ChordProGridSections.withSectionAdded(closed, after = null, label = "Outro", bars = bars),
        )
        val endedByGrid = text("{soc}", "{sog}", "| G |", "{eoc}", "Words")
        assertEquals(text("{soc}", "{sog}", "| G |", "{eoc}", "", "{start_of_grid}", "| A |", "{end_of_grid}", "Words"), ChordProGridSections.withSectionAdded(endedByGrid, after = 0, label = null, bars = bars))
        val leftOpen = text("{start_of_chorus}", "{sog}", "| G |", "{eog}", "La la", "{start_of_verse}", "Words", "{end_of_verse}")
        assertEquals(
            text("{start_of_chorus}", "{sog}", "| G |", "{eog}", "La la", "", "{start_of_grid}", "| A |", "{end_of_grid}", "{start_of_verse}", "Words", "{end_of_verse}"),
            ChordProGridSections.withSectionAdded(leftOpen, after = null, label = null, bars = bars),
        )
        val openToTheEnd = text("{start_of_chorus}", "{sog}", "| G |", "{eog}", "La la")
        val added = ChordProGridSections.withSectionAdded(openToTheEnd, after = null, label = "Outro", bars = bars)
        assertEquals(text("{start_of_chorus}", "{sog}", "| G |", "{eog}", "La la", "{end_of_chorus}", "", "{start_of_grid: Outro}", "| A |", "{end_of_grid}"), added)
        val chorus = ChordProParser.parse(added).blocks.filterIsInstance<ChordProBlock.Section>().first()
        assertEquals(1, chorus.lines.filterIsInstance<ChordProLine.Grid>().size)
        assertEquals(listOf(null to "G", "Outro" to "A"), heard(added))
    }

    @Test
    fun `a grid outside any section is still followed directly by a section added after it`() {
        val text = text("{start_of_verse}", "Words", "{end_of_verse}", "{sog: A}", "| G |", "{eog}", "{start_of_chorus}", "Chorus words", "{end_of_chorus}")
        assertEquals(
            text("{start_of_verse}", "Words", "{end_of_verse}", "{sog: A}", "| G |", "{eog}", "", "{start_of_grid: B}", "| C |", "{end_of_grid}", "{start_of_chorus}", "Chorus words", "{end_of_chorus}"),
            ChordProGridSections.withSectionAdded(text, after = 0, label = "B", bars = listOf(listOf(listOf("C")))),
        )
    }

    @Test
    fun `a chart inserted above a song’s first section stands apart from it and never lands inside one`() {
        val song = text("{title: Song}", "{key: G}", "", "{start_of_chorus}", "Sing", "{start_of_grid: Chorus}", "| G | C |", "{end_of_grid}", "{end_of_chorus}")
        val chart = listOf(NewGridSection("Verse", listOf(listOf(listOf("G")), listOf(listOf("D")))), NewGridSection("Chorus", List(5) { listOf(listOf("C")) }))
        val line = ChordProGridSections.chartLineOf(song)
        assertEquals(3, line)
        val inserted = ChordProGridSections.withChartInserted(song, line, chart)
        assertEquals(
            text(
                "{title: Song}", "{key: G}", "",
                "{start_of_grid: Verse}", "| G | D |", "{end_of_grid}", "",
                "{start_of_grid: Chorus}", "| C | C | C | C |", "| C |", "{end_of_grid}", "",
                "{start_of_chorus}", "Sing", "{start_of_grid: Chorus}", "| G | C |", "{end_of_grid}", "{end_of_chorus}",
            ),
            inserted,
        )
        assertEquals(listOf("Verse" to "G D", "Chorus" to "C C C C C", "Chorus" to "G C"), heard(inserted))
        // A line inside the chorus, or inside its grid, puts the chart above the chorus all the same.
        listOf(4, 6).forEach { inside -> assertEquals(inserted, ChordProGridSections.withChartInserted(song, inside, chart)) }
        assertEquals(song, ChordProGridSections.withChartInserted(song, line, emptyList()))
    }

    @Test
    fun `a chart inserted below sections left open goes before the first of them`() {
        val song = text("{title: Song}", "", "{start_of_verse}", "[C]One", "", "{start_of_verse}", "[D]Two", "", "{start_of_chorus}", "[E]Three")
        val inserted = ChordProGridSections.withChartInserted(song, line = 8, listOf(NewGridSection("Chorus", listOf(listOf(listOf("E"))))))
        assertEquals(text("{title: Song}", "", "{start_of_grid: Chorus}", "| E |", "{end_of_grid}", "") + song.substringAfter("\n\n"), inserted)
    }

    @Test
    fun `a chart inserted into a text with no body goes at its end and an empty bar holds`() {
        val text = text("{title: Song}")
        val inserted = ChordProGridSections.withChartInserted(text, ChordProGridSections.chartLineOf(text), listOf(NewGridSection("Verse", List(4) { emptyList() })))
        assertEquals(text("{title: Song}", "", "{start_of_grid: Verse}", "| . | . | . | . |", "{end_of_grid}"), inserted)
        assertEquals(listOf("Verse"), ChordProGridSections.sectionsOf(inserted).map { it.label })
    }

    @Test
    fun `a section duplicated follows itself and one moved swaps with its neighbour leaving the rest in place`() {
        val text = chart("Verse" to "| G | C |", "Chorus" to "| D | G |")
        val duplicated = ChordProGridSections.withSectionDuplicated(text, 1)
        assertEquals(listOf("Verse" to "G C", "Chorus" to "D G", "Chorus" to "D G"), heard(duplicated))
        val moved = ChordProGridSections.withSectionMoved(text, 1, -1)
        assertEquals(listOf("Chorus" to "D G", "Verse" to "G C"), heard(moved))
        assertEquals(text, ChordProGridSections.withSectionMoved(moved, 0, 1))
        assertEquals(text, ChordProGridSections.withSectionMoved(text, 1, 1))
        val song = text("{start_of_grid: label=\"A\"}", "| G |", "{end_of_grid}", "Some words", "{sog: B}", "| C |", "{eog}")
        assertEquals(text("{sog: B}", "| C |", "{eog}", "Some words", "{start_of_grid: label=\"A\"}", "| G |", "{end_of_grid}"), ChordProGridSections.withSectionMoved(song, 0, 1))
    }

    @Test
    fun `a section left open moved before other lines is closed so they stay out of it`() {
        val text = text("{start_of_grid: label=\"B\"}", "| G |", "{end_of_grid}", "Some lyrics", "{start_of_grid: label=\"A\"}", "| C |")
        val moved = ChordProGridSections.withSectionMoved(text, 1, -1)
        assertEquals(
            text("{start_of_grid: label=\"A\"}", "| C |", "{end_of_grid}", "Some lyrics", "{start_of_grid: label=\"B\"}", "| G |", "{end_of_grid}"),
            moved,
        )
        assertEquals(listOf("A" to "C", "B" to "G"), heard(moved))
    }

    @Test
    fun `a section moved several places passes each section between one place back`() {
        val text = chart("Intro" to "| A |", "Verse" to "| G |", "Chorus" to "| D |", "Bridge" to "| Em |")
        val down = ChordProGridSections.withSectionMoved(text, 0, 3)
        assertEquals(chart("Verse" to "| G |", "Chorus" to "| D |", "Bridge" to "| Em |", "Intro" to "| A |"), down)
        assertEquals(text, ChordProGridSections.withSectionMoved(down, 3, -3))
        assertEquals(chart("Intro" to "| A |", "Chorus" to "| D |", "Verse" to "| G |", "Bridge" to "| Em |"), ChordProGridSections.withSectionMoved(text, 2, -1))
        assertEquals(text, ChordProGridSections.withSectionMoved(text, 1, 3))
    }

    @Test
    fun `a section removed takes one blank line with it and the last one is never removed`() {
        val text = chart("Verse" to "| G | C |", "Chorus" to "| D | G |", "Bridge" to "| Em |")
        assertEquals(chart("Verse" to "| G | C |", "Bridge" to "| Em |"), ChordProGridSections.withSectionRemoved(text, 1))
        assertEquals(chart("Chorus" to "| D | G |", "Bridge" to "| Em |"), ChordProGridSections.withSectionRemoved(text, 0))
        val single = chart("Verse" to "| G |")
        assertEquals(single, ChordProGridSections.withSectionRemoved(single, 0))
    }

    @Test
    fun `every section edit keeps the text’s line separator and its final line break or none`() {
        val text = chart("Verse" to "| G | C | D | G |", "Chorus" to "| D | G |")
        val edits = listOf<(String) -> String>(
            { ChordProGridSections.withSectionAdded(it, after = 0, label = "Bridge", bars = listOf(listOf(listOf("Em")))) },
            { ChordProGridSections.withSectionAddedBefore(it, before = 0, label = "Intro", bars = listOf(listOf(listOf("Em")))) },
            { ChordProGridSections.withSectionDuplicated(it, 0) },
            { ChordProGridSections.withSectionMoved(it, 1, -1) },
            { ChordProGridSections.withSectionRemoved(it, 0) },
            { ChordProGridSections.withBarAppended(it, 0, listOf(listOf("A"))) },
        )
        val crlf = text.replace("\n", "\r\n")
        val unterminated = text.removeSuffix("\n")
        edits.forEach { edit ->
            val lf = edit(text)
            assertEquals(lf.replace("\n", "\r\n"), edit(crlf))
            assertEquals(lf.removeSuffix("\n"), edit(unterminated))
            assertEquals(lf.removeSuffix("\n").replace("\n", "\r\n"), edit(crlf.removeSuffix("\r\n")))
        }
    }

    @Test
    fun `lyrics and a comment between grids stay in place as a section is duplicated or removed`() {
        val song = text("{title: Song}", "", "{sog: A}", "| G |", "{eog}", "Some words", "{comment: Softly}", "", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}")
        assertEquals(
            text("{title: Song}", "", "{sog: A}", "| G |", "{eog}", "", "{sog: A}", "| G |", "{eog}", "Some words", "{comment: Softly}", "", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}"),
            ChordProGridSections.withSectionDuplicated(song, 0),
        )
        assertEquals(
            text("{title: Song}", "", "{sog: A}", "| G |", "{eog}", "Some words", "{comment: Softly}", "", "{sog: C}", "| D |", "{eog}"),
            ChordProGridSections.withSectionRemoved(song, 1),
        )
        assertEquals(
            text("{title: Song}", "Some words", "{comment: Softly}", "", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}"),
            ChordProGridSections.withSectionRemoved(song, 0),
        )
    }

    @Test
    fun `bars appended fill each row to four whatever the first row holds`() {
        var text = chart("Verse" to "| G | C | D | G | Em | C |\n| D |")
        repeat(4) { text = ChordProGridSections.withBarAppended(text, 0, listOf(listOf("A"))) }
        assertEquals(listOf("| G | C | D | G | Em | C |", "| D | A | A | A |", "| A |", "{end_of_grid}"), text.lines().subList(2, 6))
    }

    @Test
    fun `bars appended fill each row to the measures its shape names`() {
        var text = "{start_of_grid: 6x4 Verse}\n| G | C |\n{end_of_grid}\n"
        repeat(5) { text = ChordProGridSections.withBarAppended(text, 0, listOf(listOf("A"))) }
        assertEquals("{start_of_grid: 6x4 Verse}\n| G | C | A | A | A | A |\n| A |\n{end_of_grid}\n", text)
    }

    @Test
    fun `a row appended to a counted section of several rows keeps the count on its new last row`() {
        val text = chart("Verse" to "|: G | C | D | G |\n| Em | C | D | G :| x3")
        val appended = ChordProGridSections.withBarAppended(text, 0, listOf(listOf("A")))
        assertEquals(listOf("|: G | C | D | G |", "| Em | C | D | G |", "| A :| x3", "{end_of_grid}"), appended.lines().subList(2, 6))
        assertEquals(3, ChordProGridSections.sectionsOf(appended).single().passes)
        assertEquals(listOf("Verse" to List(3) { "G C D G Em C D G A" }.joinToString(" ")), heard(appended))
    }

    @Test
    fun `a row appended under a strum row goes after it leaving the strokes under their own row`() {
        val strokes = "|S d u d u | d u d u | d u d u | d u d u |"
        val appended = ChordProGridSections.withBarAppended(chart("Verse" to "| G | C | D | G |\n$strokes"), 0, listOf(listOf("A")))
        assertEquals(listOf("| G | C | D | G |", strokes, "| A |", "{end_of_grid}"), appended.lines().subList(2, 6))
        val bars = ChordProGrids.gridsOf(ChordProParser.parse(appended)).single().bars
        assertEquals(List(4) { true } + false, bars.map { !it.strokes.isNullOrEmpty() })
    }

    @Test
    fun `an attribute the start line holds beside the label travels with its section through every edit`() {
        val start = "{start_of_grid: label=\"Chorus\" cc=\"red\"}"
        val text = text("{start_of_grid: label=\"Verse\"}", "| G |", "{end_of_grid}", "", start, "| D |", "{end_of_grid}", "", "{sog: Bridge}", "| Em |", "{eog}")
        assertEquals("Chorus", ChordProGridSections.sectionsOf(text)[1].label)
        val relabelled = ChordProGridSections.withLabel(text, 1, "Refrain")
        assertEquals(text.replace(start, "{start_of_grid: label=\"Refrain\" cc=\"red\"}"), relabelled)
        assertEquals(start, ChordProGridSections.withPasses(text, 1, 2).lines()[4])
        assertEquals(start, ChordProGridSections.withBarAppended(text, 1, listOf(listOf("A"))).lines()[4])
        assertEquals(2, ChordProGridSections.withSectionDuplicated(text, 1).lines().count { it == start })
        val moved = ChordProGridSections.withSectionMoved(text, 1, -1).lines()
        assertEquals(listOf(start, "| D |"), moved.subList(0, 2))
        assertEquals(start, ChordProGridSections.withSectionRemoved(text, 0).lines()[0])
    }

    @Test
    fun `a section’s style and hiding lines stay after its start line through every edit`() {
        val own = listOf("{x_campfire_style: Funk}", "{x_campfire_hidden}")
        val text = text("{start_of_grid: Verse}", "| G |", "{end_of_grid}", "", "{start_of_grid: Chorus}", *own.toTypedArray(), "| D |", "{end_of_grid}")
        fun ownOf(edited: String, environment: Int) = ChordProGridSections.sectionsOf(edited)[environment].let { it.styleName to it.isHidden }
        listOf(
            ChordProGridSections.withLabel(text, 1, "Refrain"),
            ChordProGridSections.withLabel(text, 1, null),
            ChordProGridSections.withPasses(text, 1, 3),
            ChordProGridSections.withBarAppended(text, 1, listOf(listOf("A"))),
            ChordProGridSections.withSectionDuplicated(text, 1),
        ).forEach { edited ->
            val start = edited.lines().indexOfLast { it.startsWith("{start_of_grid") }
            assertEquals(own, edited.lines().subList(start + 1, start + 3), edited)
            assertEquals("Funk" to true, ownOf(edited, 1), edited)
        }
        val moved = ChordProGridSections.withSectionMoved(text, 1, -1)
        assertEquals(listOf("{start_of_grid: Chorus}") + own, moved.lines().take(3))
        assertEquals("Funk" to true, ownOf(moved, 0))
        assertEquals("Funk" to true, ownOf(ChordProGridSections.withSectionRemoved(text, 0), 0))
    }

    @Test
    fun `the sections of a long chart are read in time growing with its length`() {
        fun chartOf(sections: Int) = (0 until sections).joinToString("\n") { "{start_of_grid: label=\"S$it\"}\n| G | C |\n| D | G |\n{end_of_grid}\nWords" }
        // Each section read by walking the text from its start again takes time growing with the square of the sections.
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::chartOf) { ChordProGridSections.sectionsOf(it) }
        assertEquals(4_096, ChordProGridSections.sectionsOf(chartOf(4_096)).size)
    }

    @Test
    fun `sections are numbered as the parser numbers grids whatever opens closes or empties them`() {
        val text = text(
            "{start_of_grid: label=\"A\"}", "| G |", "{end_of_grid}",
            "{start_of_grid}", "", "{end_of_grid}",
            "{start_of_grid}", "# a note", "{comment: Softly}", "{end_of_grid}",
            "{start_of_grid-guitar}", "| C |", "{end_of_grid}",
            "{sog-guitar}", "| F |", "{eog}",
            "{start_of_grid: label=\"B\"}", "| D |",
            "{start_of_verse}", "Words", "{end_of_verse}",
            "{start_of_grid}", "| E |",
        )
        val parsed = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()
            .flatMap { it.lines }
            .filterIsInstance<ChordProLine.Grid>()
            .map { it.environment }
            .distinct()
        assertEquals(parsed, ChordProGridSections.sectionsOf(text).map { it.environment })
        assertEquals(listOf("A", null, "B", null), ChordProGridSections.sectionsOf(text).map { it.label })
    }

    @Test
    fun `a section carries the selector of its start line and says where it starts`() {
        val text = text("{title: Song}", "{start_of_grid: A}", "| G |", "{end_of_grid}", "", "{start_of_grid-ukulele: B}", "| C |", "{end_of_grid}")
        assertEquals(listOf(null, "ukulele"), ChordProGridSections.sectionsOf(text).map { it.selector })
        assertEquals(listOf("A", "B"), ChordProGridSections.sectionsOf(text).map { it.label })
        assertEquals(5, ChordProGridSections.startLineOf(text, 1))
        assertNull(ChordProGridSections.startLineOf(text, 2))
    }

    @Test
    fun `sections are numbered as the song view numbers its grids whatever stands around them`() {
        val text = text("{sov}", "{sog: A}", "| Am |", "{eog}", "{eov}", "{start_of_grid}", "{end_of_grid}", "{start_of_grid: label=\"B\"}", "| C |")
        assertEquals(listOf(0 to "A", 1 to "B"), ChordProGridSections.sectionsOf(text).map { it.environment to it.label })
        assertEquals(ChordProGrids.gridsOf(ChordProParser.parse(text)).map { it.environment }, ChordProGridSections.sectionsOf(text).map { it.environment })
    }

    @Test
    fun `a row leaving out its outer bar lines keeps every bar once it is played more often`() {
        listOf(
            Triple("C G Am F", 2, "|: C G Am F :|"),
            Triple("C", 3, "|: C :| x3"),
            Triple("C . . . | G . . . |", 3, "|: C . . . | G . . . :| x3"),
            Triple("| C | G |\nAm F", 2, "|: C | G |\n| Am F :|"),
            Triple("C foo\n| G |", 2, "|: C foo |\n| G :|"),
        ).forEach { (rows, passes, expected) ->
            val text = chart("Verse" to rows)
            val repeated = ChordProGridSections.withPasses(text, 0, passes)
            assertEquals(chart("Verse" to expected), repeated)
            assertEquals(passes, ChordProGridSections.sectionsOf(repeated).single().passes)
            val bars = ChordProGridSections.sectionsOf(text).single().bars.map { it.cells }
            assertEquals(bars, ChordProGridSections.sectionsOf(ChordProGridSections.withPasses(repeated, 0, 1)).single().bars.map { it.cells })
        }
    }

    @Test
    fun `a grid left open leaves the tempo and the strokes directly above the next one to that`() {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"1\" path=\"0 0 9 9\"}"
        listOf("{tempo: 80}", "{time: 3/4}", stroke).forEach { own ->
            val song = text("{title: T}", "{tempo: 100}", "{time: 4/4}", "", "{start_of_grid}", "| A |", "{start_of_grid}", "| B |", own, "{start_of_grid}", "| C |", "{end_of_grid}")
            val moved = ChordProGridSections.withSectionMoved(song, 1, 1)
            assertEquals(listOf("| A |", "| C |", "| B |"), moved.lines().filter { it.startsWith("|") }, moved)
            assertEquals(moved.lines().indexOf("| C |") - 2, moved.lines().indexOf(own), moved)
        }
    }
}
