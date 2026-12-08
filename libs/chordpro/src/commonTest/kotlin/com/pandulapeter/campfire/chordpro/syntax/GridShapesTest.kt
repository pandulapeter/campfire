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
    fun `a shape attribute is read in a value that is not all attributes`() {
        assertEquals("1+4x2+4", GridShapes.shapeOf("Intro shape=\"1+4x2+4\""))
        assertEquals("1+4x2+4", GridShapes.shapeOf("label=Intro shape = '1+4x2+4'"))
        assertEquals("1+4", GridShapes.shapeOf("note=\"abc shape='1+4'"))
    }

    @Test
    fun `the older form’s shape is no part of the label`() {
        assertEquals("Intro", GridShapes.labelOf("1+4x2+4 Intro"))
        assertNull(GridShapes.labelOf("1+4x2+4"))
        assertEquals("Intro", GridShapes.labelOf("shape=\"1+4x2+4\" label=\"Intro\""))
        assertEquals(listOf<String?>(null), gridLines("{start_of_grid 1+4x2+4}\nA | C . |\n{end_of_grid}").map { it.label })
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
