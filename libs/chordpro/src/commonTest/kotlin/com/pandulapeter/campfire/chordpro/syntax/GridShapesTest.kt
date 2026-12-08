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
import kotlin.test.assertNull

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
