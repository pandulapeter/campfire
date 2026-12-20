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
    private val place = PendingLine(block = 0, before = 4)

    @Test
    fun `a pending line is written by its first character and typing goes on in the line written in the same field`() {
        editing.startPending(place)
        val session = editing.session
        val written = mutableListOf<Pair<PendingLine, List<String>>>()
        editing.pendingTyped("A", listOf("A")) { at, lines -> 7.also { written += at to lines } }
        assertEquals(listOf(place to listOf("A")), written)
        assertEquals(7, editing.line)
        assertEquals(1, editing.caret)
        assertNull(editing.pending)
        assertEquals(session, editing.session)
    }

    @Test
    fun `several lines typed into a pending line go on in the last of them in a field of its own`() {
        editing.startPending(place)
        val session = editing.session
        editing.pendingTyped("One\nTwo ", listOf("One", "[C]Two ")) { _, _ -> 9 }
        assertEquals(9, editing.line)
        assertEquals(3, editing.caret)
        assertTrue(editing.session != session)
    }

    @Test
    fun `spaces alone typed into a pending line write nothing`() {
        editing.startPending(place)
        editing.pendingTyped("  ", listOf("  ")) { _, _ -> error("Nothing is written.") }
        assertEquals(place, editing.pending)
    }

    @Test
    fun `Backspace on a pending line goes to the end of the line above`() {
        val lines = ChordProSongBlocks.blocksOf("{start_of_verse}\nOne\n\nTwo\n{end_of_verse}\n")[0].lines
        editing.startPending(PendingLine(block = 0, before = 4))
        assertTrue(editing.pendingJoined(lineAboveOf(lines, lines.size)))
        assertEquals(3, editing.line)
        assertEquals(3, editing.caret)
        // Past the stanza gap.
        assertEquals(1, lineAboveOf(lines, 2)?.line)
        assertNull(lineAboveOf(lines, 0))
    }

    @Test
    fun `Backspace on a pending line with no line above ends typing`() {
        editing.startPending(PendingLine(block = 0, before = null))
        assertFalse(editing.pendingJoined(above = null))
    }

    @Test
    fun `a line emptied becomes a pending line at its place in the same field`() {
        editing.start(line = 4, caret = 1)
        val session = editing.session
        assertTrue(editing.lineEmptied { place })
        assertEquals(place, editing.pending)
        assertNull(editing.line)
        assertEquals(session, editing.session)
    }

    @Test
    fun `a line emptied whose part goes with it ends typing`() {
        editing.start(line = 4, caret = 1)
        assertFalse(editing.lineEmptied { null })
    }

    @Test
    fun `typing ended drops the pending line`() {
        editing.startPending(place)
        editing.end(editing.session)
        assertNull(editing.pending)
    }
}
