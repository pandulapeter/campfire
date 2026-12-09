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
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.songPartsOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShownPartsTest {

    private val song = "{title: Song}\n\n{start_of_grid: label=\"Intro\" x_campfire_hidden=\"true\"}\n| C | G |\n{end_of_grid}\n\n" +
        "{start_of_verse}\n[C]One [G]two\n{end_of_verse}\n\n{start_of_grid: label=\"Bridge\" x_campfire_hidden=\"true\"}\n| D |\n{end_of_grid}\n\n" +
        "{start_of_chorus}\n[Am]Three\n{end_of_chorus}\n\n{start_of_grid: Solo}\n| E |\n{end_of_grid}"

    private val lane = chordLaneOf(song)
    private val parts = songPartsOf(ChordProSongBlocks.blocksOf(song), lane, ChordProSungSections.sectionsOf(song))

    @Test
    fun `every part is drawn with the backing`() = assertEquals(listOf(0, 1, 2, 3, 4), shownBlocksOf(parts, lane, isBackingShown = true))

    @Test
    fun `a grid hidden from the song is not drawn without the backing and a shown one is`() {
        assertEquals(listOf(1, 3, 4), shownBlocksOf(parts, lane, isBackingShown = false))
        assertEquals(listOf(2), shownSectionsOf(parts[4] as SongPart.Grids, lane!!, isBackingShown = false))
    }

    @Test
    fun `a move passes the parts not drawn between two drawn ones`() {
        val shown = listOf(1, 3, 4)
        assertEquals(2, blockOffsetOf(shown, block = 1, offset = 1))
        assertEquals(-2, blockOffsetOf(shown, block = 3, offset = -1))
        assertEquals(3, blockOffsetOf(shown, block = 1, offset = 2))
    }

    @Test
    fun `there is no move past the first or the last drawn part`() {
        val shown = listOf(1, 3, 4)
        assertNull(blockOffsetOf(shown, block = 1, offset = -1))
        assertNull(blockOffsetOf(shown, block = 4, offset = 1))
    }

    @Test
    fun `with every part drawn a move is the offset asked`() {
        val shown = listOf(0, 1, 2)
        assertEquals(1, blockOffsetOf(shown, block = 0, offset = 1))
        assertEquals(-1, blockOffsetOf(shown, block = 2, offset = -1))
    }
}
