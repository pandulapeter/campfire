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
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import kotlin.test.Test
import kotlin.test.assertEquals

class PartRowsTest {

    private val block = ChordProSongBlocks.blocksOf("{start_of_verse}\nOne\n{comment: Softly}\nTwo\n{end_of_verse}\n")[0]
    private val contents = block.contents.ifEmpty { block.lines.mapIndexed { index, line -> SongBlockContent.Line(index, line.line, line.lastLine) } }

    @Test
    fun `a pending line stands before its line`() {
        val rows = partRowsOf(contents, block.lines, pending = PendingLine(block = 0, before = block.lines[1].line), typedLine = null)
        assertEquals(
            listOf(PartRow.Line(at = 0, isPending = false, isTyped = false), PartRow.Line(at = 1, isPending = true, isTyped = true), PartRow.Line(at = 1, isPending = false, isTyped = false)),
            rows.filterIsInstance<PartRow.Line>(),
        )
        assertEquals(PartRow.Line(at = 1, isPending = true, isTyped = true), rows[rows.indexOfFirst { it is PartRow.Content } + 1])
    }

    @Test
    fun `a pending line stands on its own side of a comment beside it`() {
        val rows = partRowsOf(contents, block.lines, pending = PendingLine(block = 0, before = block.lines[0].lastLine + 1), typedLine = null)
        assertEquals(listOf(false, true, null, false), rows.map { (it as? PartRow.Line)?.isPending })
    }

    @Test
    fun `a pending line past the lines stands last`() {
        val rows = partRowsOf(contents, block.lines, pending = PendingLine(block = 0, before = block.lastLine), typedLine = null)
        assertEquals(PartRow.Line(at = block.lines.size, isPending = true, isTyped = true), rows.last())
    }

    @Test
    fun `the line typed into is marked`() {
        val rows = partRowsOf(contents, block.lines, pending = null, typedLine = block.lines[1].line)
        assertEquals(listOf(false, true), rows.filterIsInstance<PartRow.Line>().map { it.isTyped })
    }

    @Test
    fun `a part with no line holds only its pending line`() {
        assertEquals(listOf<PartRow>(PartRow.Line(at = 0, isPending = true, isTyped = true)), partRowsOf(emptyList(), emptyList(), pending = PendingLine(block = 0, before = null), typedLine = null))
    }
}
