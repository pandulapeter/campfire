/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.chordpro.grid.ChordProGridPlayback
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GridShapesTest {

    private val shaped = "{start_of_grid shape=\"1+4x2+4\"}\nA | C . | G . |\n{end_of_grid}"

    private fun gridLines(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }
        .filterIsInstance<ChordProLine.Grid>()

    @Test
    fun `a shape gives the margins of its grid in either form`() {
        assertEquals(GridShapes.Margins(1, 4), GridShapes.marginsOf("shape=\"1+4x2+4\""))
        assertEquals(GridShapes.Margins(1, 4), GridShapes.marginsOf("label=\"Intro\" shape='1+4x2+4'"))
        assertEquals(GridShapes.Margins(2, 0), GridShapes.marginsOf("2+4x4 Intro"))
        assertEquals(GridShapes.Margins(0, 0), GridShapes.marginsOf("shape=\"4x4\""))
        assertNull(GridShapes.marginsOf("Intro"))
        assertNull(GridShapes.marginsOf(null))
    }

    @Test
    fun `a shape attribute is never read inside another attribute’s quoted value`() {
        assertNull(GridShapes.shapeOf("note=\"a shape='1+4x2+4'\""))
        assertEquals("1+4x2+4", GridShapes.shapeOf("label=\"A\" shape='1+4x2+4'"))
    }

    @Test
    fun `attributes are read as ChordPro reads them and not after a bare word`() {
        assertEquals(GridShapes.StartLine("4", GridShapes.Margins(0, 0), "Intro"), GridShapes.read("shape=4 label=Intro"))
        assertEquals(GridShapes.StartLine("1+4x2+4", GridShapes.Margins(1, 4), "Chorus", measures = 4), GridShapes.read("label=Chorus shape=1+4x2+4"))
        assertEquals(GridShapes.StartLine("4", GridShapes.Margins(0, 0), null), GridShapes.read("shape=\"4\" Chorus"))
        assertEquals(GridShapes.StartLine(null, null, "Intro"), GridShapes.read("label=Intro"))
        assertEquals("1", GridShapes.shapeOf("label=Intro shape = '1+4x2+4'"))
        assertNull(GridShapes.shapeOf("note=\"abc shape='1+4'"))
        assertEquals(GridShapes.StartLine(null, null, "X", shapeWithoutCells = "0"), GridShapes.read("label=X noshape"))
        assertNull(GridShapes.shapeOf("Intro shape=\"1+4x2+4\""))
        assertEquals("Intro shape=\"1+4x2+4\"", GridShapes.labelOf("Intro shape=\"1+4x2+4\""))
    }

    @Test
    fun `a bare value starting with a shape is that shape and the rest its label as ChordPro reads it`() {
        assertEquals(GridShapes.StartLine("4", GridShapes.Margins(0, 0), null), GridShapes.read("4"))
        assertEquals(GridShapes.StartLine("2", GridShapes.Margins(0, 0), "Chorus"), GridShapes.read("2 Chorus"))
        assertEquals(GridShapes.StartLine("1+4x2+4", GridShapes.Margins(1, 4), "Intro", measures = 4), GridShapes.read("1+4x2+4 Intro"))
        assertEquals(GridShapes.StartLine("3", GridShapes.Margins(0, 0), "Intro"), GridShapes.read("3+Intro"))
        assertEquals(GridShapes.StartLine("1", GridShapes.Margins(0, 0), "Intro"), GridShapes.read("1:Intro"))
        assertEquals(GridShapes.StartLine("4x2", GridShapes.Margins(0, 0), null, measures = 4), GridShapes.read("4x2"))
        assertEquals(GridShapes.StartLine("1+4x2+4", GridShapes.Margins(1, 4), null, measures = 4), GridShapes.read("1+4x2+4"))
        assertEquals(GridShapes.StartLine("12", GridShapes.Margins(0, 0), "Ének"), GridShapes.read("12 Ének"))
        assertEquals(GridShapes.StartLine("2", GridShapes.Margins(0, 0), "Припев"), GridShapes.read("2 Припев"))
    }

    @Test
    fun `the optional parts of a shape give way as ChordPro’s backtracking gives them`() {
        assertEquals(GridShapes.StartLine("1+4x2", GridShapes.Margins(1, 0), "4Intro", measures = 4), GridShapes.read("1+4x2+4Intro"))
        assertEquals(GridShapes.StartLine("4+1", GridShapes.Margins(4, 0), null), GridShapes.read("4+1"))
        assertEquals(GridShapes.StartLine("4x2+1", GridShapes.Margins(0, 1), null, measures = 4), GridShapes.read("4x2+1"))
    }

    @Test
    fun `a value not starting with a whole shape is the label as a whole`() {
        listOf("Intro", "2nd chorus", "4X2", "4x", "1.5 Bridge", "سلام", "第2節", "Refrén 2").forEach { value ->
            assertEquals(GridShapes.StartLine(null, null, value), GridShapes.read(value), value)
            assertTrue(GridShapes.isPlainLabel(value), value)
        }
        assertFalse(GridShapes.isPlainLabel("2 Chorus"))
        assertFalse(GridShapes.isPlainLabel("label=\"A\""))
    }

    @Test
    fun `a shape of no cells that ChordPro refuses the line for leaves the grid its label and no shape`() {
        assertEquals(GridShapes.StartLine(null, null, null, shapeWithoutCells = "0"), GridShapes.read("0"))
        assertEquals(GridShapes.StartLine(null, null, "Chorus", shapeWithoutCells = "0"), GridShapes.read("0 Chorus"))
        assertEquals(GridShapes.StartLine(null, null, "X", shapeWithoutCells = "1+0"), GridShapes.read("shape=\"1+0\" label=\"X\""))
        assertEquals("Chorus", GridShapes.labelOf("shape=\"0\" label=\"Chorus\""))
        assertNull(GridShapes.marginsOf("0 Chorus"))
        assertEquals(listOf<String?>("Chorus"), gridLines("{start_of_grid: 0 Chorus}\n| C . |\n{end_of_grid}").map { it.label })
        assertEquals(GridShapes.StartLine("00", GridShapes.Margins(0, 0), null), GridShapes.read("00"))
        assertFalse(GridShapes.isPlainLabel("0 Chorus"))
    }

    @Test
    fun `a shape of no cells is found where it is written`() {
        fun found(value: String) = GridShapes.shapeWithoutCellsIn(value)?.let(value::substring)
        assertEquals("0", found(" 0 Chorus"))
        assertEquals("1+0", found("1+0:Intro"))
        assertEquals("shape=\"0\"", found("shape=\"0\" label=\"X\""))
        assertEquals("noshape", found("label=X noshape"))
        assertEquals("shape=0", found("shape=4 shape=0"))
        assertNull(found("shape=0 shape=4"))
        assertNull(found("2 Chorus"))
    }

    @Test
    fun `a shape attribute is read as a bare value with the label attribute coming first`() {
        assertEquals(GridShapes.StartLine("2", GridShapes.Margins(0, 0), "Chorus"), GridShapes.read("shape=\"2 Chorus\""))
        assertEquals("Verse", GridShapes.labelOf("shape=\"2 Chorus\" label=\"Verse\""))
        assertEquals(GridShapes.StartLine(null, null, "Intro"), GridShapes.read("shape=\"Intro\""))
    }

    @Test
    fun `the shape is no part of the label`() {
        assertEquals("Intro", GridShapes.labelOf("1+4x2+4 Intro"))
        assertNull(GridShapes.labelOf("1+4x2+4"))
        assertEquals("Intro", GridShapes.labelOf("shape=\"1+4x2+4\" label=\"Intro\""))
        assertEquals(listOf<String?>(null), gridLines("{start_of_grid 1+4x2+4}\nA | C . |\n{end_of_grid}").map { it.label })
        assertEquals(listOf<String?>("Chorus"), gridLines("{start_of_grid: 2 Chorus}\n| C . |\n{end_of_grid}").map { it.label })
        assertEquals(listOf<String?>(null), gridLines("{sog: 4}\n| C . |\n{end_of_grid}").map { it.label })
        assertEquals(listOf<String?>("2nd chorus"), gridLines("{sog 2nd chorus}\n| C . |\n{end_of_grid}").map { it.label })
    }

    @Test
    fun `a shape without margins reads a row without outer bar lines as cells as no shape does`() {
        val text = "{start_of_grid: 4 Intro}\nA | C . | G . |\n{end_of_grid}"
        assertEquals(GridToken.Chord("A"), gridLines(text).single().tokens.first())
        assertEquals(
            ChordProGridPlayback.barsOf(gridLines(text.replace("4 Intro", "Intro")).map { it.tokens }),
            ChordProGridPlayback.barsOf(gridLines(text).map { it.tokens }),
        )
        val chords = ChordProHighlighter.tokenize(text).filter { it.type == ChordProHighlighter.TokenType.CHORD }.map { text.substring(it.start, it.end) }
        assertEquals(listOf("A", "C", "G"), chords)
    }

    @Test
    fun `the highlighting reads a grid’s start line with a shape of no cells as one that is kept`() {
        val kept = ChordProHighlighter.tokenize("{start_of_grid: 0 Chorus}").map { it.type }
        assertFalse(ChordProHighlighter.TokenType.INVALID in kept)
        val valid = ChordProHighlighter.tokenize("{start_of_grid: 2 Chorus}").map { it.type }
        assertFalse(ChordProHighlighter.TokenType.INVALID in valid)
    }

    @Test
    fun `a plain argument that is no shape is the grid’s label to every reader and gives it no margin`() {
        val text = "{start_of_grid: Pre-chorus}\nA | C . | G . |\n{end_of_grid}"
        assertEquals("Pre-chorus", GridShapes.labelOf("Pre-chorus"))
        assertNull(GridShapes.shapeOf("Pre-chorus"))
        assertNull(GridShapes.marginsOf("Pre-chorus"))
        val section = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().single()
        assertEquals("Pre-chorus", section.label)
        assertEquals(GridToken.Chord("A"), gridLines(text).single().tokens.first())
        assertEquals(text.replace("A |", "B |").replace("C .", "D .").replace("G .", "A ."), ChordProTransposer.transposeText(text, 2))
        val tokens = ChordProHighlighter.tokenize(text)
        assertEquals(listOf("A", "C", "G"), tokens.filter { it.type == ChordProHighlighter.TokenType.CHORD }.map { text.substring(it.start, it.end) })
        assertTrue(tokens.none { it.type == ChordProHighlighter.TokenType.INVALID })
    }

    @Test
    fun `a grid labelled by its plain argument reads as one labelled by the attribute with its environments numbered alike`() {
        val plain = "{sog: Chorus}\n| G |\n{eog}\nWords\n{sog: Pre-chorus}\n| C |\n{eog}\n{sog}\n| D |\n{eog}"
        val attributes = plain.replace("{sog: Chorus}", "{sog: label=\"Chorus\"}").replace("{sog: Pre-chorus}", "{sog: label=\"Pre-chorus\"}")
        assertEquals(ChordProParser.parse(attributes), ChordProParser.parse(plain))
        assertEquals(listOf(0, 1, 2), gridLines(plain).map { it.environment })
    }

    @Test
    fun `a label is plain where neither Campfire nor ChordPro reads it as a shape or as attributes`() {
        listOf("Intro", "Pre-chorus", "2nd chorus", "Coda x2", "4xmas", "Refrén", "Припев", "サビ").forEach { assertTrue(GridShapes.isPlainLabel(it), it) }
        listOf("", " Intro", "Intro ", "4", "4x2", "1+4x2+4", "2 Chorus", "3+Intro", "1:Intro", "a=b", "Say \"hi\"").forEach {
            assertFalse(GridShapes.isPlainLabel(it), it)
        }
    }

    @Test
    fun `a margin the shape gives is a label in the song and not a bar in playing`() {
        val line = gridLines(shaped).single()
        assertEquals(GridToken.Text("A"), line.tokens.first())
        assertEquals(listOf("C", "G"), ChordProGridPlayback.barsOf(listOf(line.tokens)).map { it.chords.single().name })
    }

    @Test
    fun `a grid without a shape still reads a row without outer bar lines as cells`() {
        assertEquals(GridToken.Chord("A"), gridLines("{start_of_grid}\nA | C . | G . |\n{end_of_grid}").single().tokens.first())
    }

    @Test
    fun `a transposition and the highlighting leave a shaped grid’s margin alone`() {
        assertEquals(shaped.replace("C .", "D .").replace("G .", "A ."), ChordProTransposer.transposeText(shaped, 2))
        val chords = ChordProHighlighter.tokenize(shaped).filter { it.type == ChordProHighlighter.TokenType.CHORD }.map { shaped.substring(it.start, it.end) }
        assertEquals(listOf("C", "G"), chords)
    }

    @Test
    fun `a shape holds only for its own grid`() {
        val text = "$shaped\n{start_of_grid}\nA | C . |\n{end_of_grid}"
        assertEquals(GridToken.Chord("A"), gridLines(text).last().tokens.first())
        val chords = ChordProHighlighter.tokenize(text).filter { it.type == ChordProHighlighter.TokenType.CHORD }.map { text.substring(it.start, it.end) }
        assertEquals(listOf("C", "G", "A", "C"), chords)
    }
}
