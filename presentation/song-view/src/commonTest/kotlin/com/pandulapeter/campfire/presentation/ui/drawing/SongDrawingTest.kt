/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongDrawingTest {

    private val circle = LyricMark(LyricMark.Tool.PEN, LyricMark.Color.RED, position = 3, path = listOf(0, -40, 12, -37))
    private val highlight = LyricMark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.YELLOW, position = 0, path = listOf(0, -20, 300, -20))
    private val text = "{title: Song}\n\nOne\nTwo\nOne"

    private fun drawing(text: String = this.text) = SongDrawing(text, text)
    private fun SongDrawing.draw(line: Int, mark: LyricMark) = add(mark.tool) { line to mark }

    @Test
    fun `strokes are undone one by one down to the text as it was`() {
        val drawing = drawing()
        assertFalse(drawing.canUndo)
        drawing.draw(2, circle)
        drawing.draw(2, highlight)
        assertEquals(listOf(circle, highlight), drawing.marksOn(2))
        drawing.undo()
        assertEquals(ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle))), drawing.applyTo(text))
        drawing.undo()
        assertFalse(drawing.canUndo)
        assertEquals(text, drawing.applyTo(text))
    }

    @Test
    fun `a song of a tab alone is drawn on and one of nothing but comments is not`() {
        assertFalse(drawing("{title: Song}\n{c: Instrumental}").canDraw)
        val tab = "{title: Song}\n{sot}\ne|-0-|\n{eot}"
        val drawing = drawing(tab)
        assertTrue(drawing.canDraw)
        assertEquals(1, drawing.lineOf(DrawnRun(DrawnRun.Kind.TAB, 0)))
        drawing.draw(1, circle.copy(position = 0, anchor = LyricMark.Anchor.NOTE))
        assertEquals("{title: Song}\n{x_campfire_mark: tool=\"pen\" color=\"red\" note=\"0\" path=\"0 -40 12 3\"}\n{sot}\ne|-0-|\n{eot}", drawing.applyTo(tab))
    }

    @Test
    fun `a stroke is left unwritten until it is written and so is one undone since`() {
        val drawing = drawing()
        assertFalse(drawing.isLeftUnwritten)
        drawing.draw(2, circle)
        assertTrue(drawing.isLeftUnwritten)
        drawing.applyTo(text)
        assertFalse(drawing.isLeftUnwritten)
        drawing.undo()
        assertTrue(drawing.isLeftUnwritten)
    }

    @Test
    fun `one touch of the eraser is one step to undo however many strokes it takes`() {
        val drawing = drawing()
        drawing.draw(2, circle)
        drawing.draw(3, highlight)
        drawing.beginStroke(isPen = false, isErasing = true)
        drawing.erase(mapOf(2 to listOf(circle)))
        drawing.erase(emptyMap())
        drawing.erase(mapOf(3 to listOf(highlight)))
        assertEquals(text, drawing.applyTo(text))
        drawing.undo()
        assertEquals(listOf(circle) to listOf(highlight), drawing.marksOn(2) to drawing.marksOn(3))
    }

    @Test
    fun `a stroke written as the app was left and undone since is taken out again`() {
        val drawing = drawing()
        drawing.draw(2, circle)
        val written = drawing.applyTo(text)
        assertTrue(drawing.isOf(written))
        drawing.undo()
        assertTrue(drawing.isChanged)
        assertEquals(text, drawing.applyTo(written))
    }

    @Test
    fun `strokes erased from the file and brought back by an undo are written again`() {
        val drawn = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle)))
        val drawing = drawing(drawn)
        drawing.beginStroke(isPen = false, isErasing = true)
        drawing.erase(mapOf(3 to listOf(circle)))
        assertEquals(text, drawing.applyTo(drawn))
        drawing.undo()
        assertEquals(drawn, drawing.applyTo(text))
    }

    @Test
    fun `a change another device made is kept beside the strokes - also when they are written twice`() {
        val drawing = drawing()
        drawing.draw(2, circle)
        val elsewhere = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(highlight), 3 to listOf(highlight))).replace("Song", "Another song")
        val expected = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(highlight, circle), 3 to listOf(highlight))).replace("Song", "Another song")
        val written = drawing.applyTo(elsewhere)
        assertEquals(expected, written)
        assertEquals(expected, drawing.applyTo(written))
    }

    @Test
    fun `strokes on a line gone meanwhile go with it and those on an equal one stay on their own`() {
        val drawing = drawing()
        drawing.draw(3, circle)
        drawing.draw(4, highlight)
        val current = "{title: Song}\n{artist: Somebody}\n\nOne\nOne"
        assertEquals(ChordProLyricMarks.withMarks(current, mapOf(4 to listOf(highlight))), drawing.applyTo(current))
    }

    @Test
    fun `the text drawn on coming back after the strokes were read from the file is another device taking them out`() {
        val drawing = drawing()
        drawing.draw(2, circle)
        val written = drawing.applyTo(text)
        assertTrue(drawing.isOf(text) && drawing.isUnwrittenIn(text), "The page has not read the strokes yet.")
        drawing.showed(text)
        assertTrue(drawing.isOf(text))
        drawing.showed(written)
        assertTrue(drawing.isOf(written))
        assertFalse(drawing.isUnwrittenIn(written))
        assertFalse(drawing.isOf(text))
    }

    @Test
    fun `strokes undone are redone until another is drawn`() {
        val drawing = drawing()
        drawing.draw(2, circle)
        drawing.draw(3, highlight)
        drawing.undo()
        drawing.undo()
        drawing.redo()
        assertEquals(listOf(circle) to emptyList(), drawing.marksOn(2) to drawing.marksOn(3))
        drawing.draw(4, circle)
        assertFalse(drawing.canRedo)
    }

    @Test
    fun `every stroke is taken out as one step - the file’s too`() {
        val drawn = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle), 4 to listOf(highlight)))
        val drawing = drawing(drawn)
        assertTrue(drawing.hasMarks)
        drawing.clear()
        assertFalse(drawing.hasMarks)
        assertEquals(text, drawing.applyTo(drawn))
        drawing.undo()
        assertEquals(drawn, drawing.applyTo(text))
    }

    @Test
    fun `strokes given up go from the file they were written into meanwhile - back to those kept last`() {
        val drawing = drawing()
        drawing.draw(2, circle)
        assertTrue(drawing.isUnsaved)
        drawing.keep()
        assertFalse(drawing.isUnsaved)
        drawing.draw(3, highlight)
        val written = drawing.applyTo(text)
        assertTrue(drawing.isUnsaved)
        drawing.revert()
        assertFalse(drawing.isUnsaved || drawing.canUndo || drawing.canRedo)
        assertEquals(ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle))), drawing.applyTo(written))
    }

    @Test
    fun `a copy of the song with the strokes is what would be written and says nothing of them as written`() {
        val drawing = drawing(ChordProLyricMarks.withMarks(text, mapOf(3 to listOf(highlight))))
        val current = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle), 3 to listOf(highlight)))
        drawing.clear()
        val copy = drawing.drawnOver(current)
        assertTrue(drawing.isLeftUnwritten)
        assertEquals(ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle))), copy)
        assertEquals(copy, drawing.applyTo(current))
        assertFalse(drawing.isLeftUnwritten)
        drawing.undo()
        assertEquals(current, drawing.drawnOver(copy))
    }

    @Test
    fun `a stroke held still is a straight line whose end alone goes on`() {
        val drawing = drawing()
        drawing.beginStroke(isPen = false, isErasing = false)
        listOf(Offset(0f, 0f), Offset(50f, 6f), Offset(100f, 30f)).forEach(drawing::drawTo)
        drawing.straighten(fontSize = 20f)
        assertEquals(listOf(Offset(0f, 0f), Offset(100f, 30f)), drawing.stroke.toList())
        drawing.drawTo(Offset(150f, 90f))
        drawing.drawTo(Offset(200f, 5f))
        drawing.straighten(fontSize = 20f)
        assertEquals(listOf(Offset(0f, 0f), Offset(200f, 0f)), drawing.stroke.toList())
        assertFalse(drawing.canUndo)
        drawing.beginStroke(isPen = false, isErasing = false)
        listOf(Offset(0f, 0f), Offset(50f, 6f), Offset(100f, 30f)).forEach(drawing::drawTo)
        assertEquals(3, drawing.stroke.size)
    }

    @Test
    fun `a bent stroke held still goes on as it was drawn`() {
        val drawing = drawing()
        val bent = listOf(Offset(0f, 0f), Offset(50f, 60f), Offset(100f, 0f))
        drawing.beginStroke(isPen = false, isErasing = false)
        bent.forEach(drawing::drawTo)
        drawing.straighten(fontSize = 20f)
        drawing.drawTo(Offset(150f, 60f))
        assertEquals(bent + Offset(150f, 60f), drawing.stroke.toList())
    }
}
