/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisualLineEditingTest {

    private val editing = VisualLineEditing()
    private val place = PendingLine(block = 0, at = 2)

    @Test
    fun `a pending line is written by its first character and typing goes on in the line written`() {
        editing.startPending(place)
        val written = mutableListOf<Pair<PendingLine, List<String>>>()
        editing.pendingTyped("A", run = null) { at, lines -> 7.also { written += at to lines } }
        assertEquals(listOf(place to listOf("A")), written)
        assertEquals(7, editing.line)
        assertEquals(1, editing.caret)
        assertNull(editing.pending)
    }

    @Test
    fun `spaces alone typed into a pending line write nothing`() {
        editing.startPending(place)
        editing.pendingTyped("  ", run = null) { _, _ -> error("Nothing is written.") }
        assertEquals(place, editing.pending)
    }

    @Test
    fun `Backspace on a pending line goes to the end of the line above`() {
        val lines = ChordProSongBlocks.blocksOf("{start_of_verse}\nOne\n\nTwo\n{end_of_verse}\n")[0].lines
        editing.startPending(PendingLine(block = 0, at = lines.size))
        assertTrue(editing.pendingJoined(lineAboveOf(lines, lines.size)))
        assertEquals(3, editing.line)
        assertEquals(3, editing.caret)
        // Past the stanza gap.
        assertEquals(1, lineAboveOf(lines, 2)?.line)
        assertNull(lineAboveOf(lines, 0))
    }

    @Test
    fun `Backspace on a pending line with no line above ends typing`() {
        editing.startPending(PendingLine(block = 0, at = 0))
        assertFalse(editing.pendingJoined(above = null))
    }

    @Test
    fun `a line emptied becomes a pending line at its place`() {
        editing.start(line = 4, caret = 1)
        assertTrue(editing.lineEmptied(place, run = null) { true })
        assertEquals(place, editing.pending)
        assertNull(editing.line)
    }

    @Test
    fun `a line emptied whose part goes with it ends typing`() {
        editing.start(line = 4, caret = 1)
        assertFalse(editing.lineEmptied(place, run = null) { false })
    }

    @Test
    fun `typing ended drops the pending line`() {
        editing.startPending(place)
        editing.end(editing.session)
        assertNull(editing.pending)
    }
}
