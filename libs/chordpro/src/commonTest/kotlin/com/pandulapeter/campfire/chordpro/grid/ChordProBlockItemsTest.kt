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

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockItemsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}", // 0
        "", // 1
        "{start_of_verse}", // 2
        "[G]First", // 3
        "{image: src=boat.png}", // 4
        "Second", // 5
        "{end_of_verse}", // 6
        "", // 7
        "{start_of_tab}", // 8
        "e|---|", // 9
        "{end_of_tab}", // 10
    )

    @Test
    fun `a picture walks past one line at a time out of its section`() {
        val up = ChordProBlockItems.withItemMoved(song, 4..4, isUp = true)!!
        assertEquals(song.replace("[G]First\n{image: src=boat.png}\n", "{image: src=boat.png}\n[G]First\n"), up.text)
        assertEquals(listOf(3), up.lines)
        val down = ChordProBlockItems.withItemMoved(song, 4..4, isUp = false)!!
        val out = ChordProBlockItems.withItemMoved(down.text, down.lines.single()..down.lines.single(), isUp = false)!!
        assertEquals(song.replace("{image: src=boat.png}\n", "").replace("{end_of_verse}\n", "{end_of_verse}\n\n{image: src=boat.png}\n"), out.text)
    }

    @Test
    fun `a tab passes a section whole and never lands inside one`() {
        val up = ChordProBlockItems.withItemMoved(song, 8..10, isUp = true)!!
        assertEquals(text("{title: Song}", "", "{start_of_tab}", "e|---|", "{end_of_tab}", "", "{start_of_verse}", "[G]First", "{image: src=boat.png}", "Second", "{end_of_verse}"), up.text)
        assertEquals(listOf(2), up.lines)
        assertNull(ChordProBlockItems.withItemMoved(up.text, 2..4, isUp = true))
        assertNull(ChordProBlockItems.withItemMoved(song, 8..10, isUp = false))
    }

    @Test
    fun `a page break passes a tune whole and never lands inside one`() {
        val tune = arrayOf("{start_of_abc}", "X:1", "K:C", "CDEF|", "{end_of_abc}")
        val above = text("{title: Song}", "", "First", "", "{new_page}", "", *tune, "", "Last")
        val below = text("{title: Song}", "", "First", "", *tune, "", "{new_page}", "", "Last")
        assertEquals(below, ChordProBlockItems.withItemMoved(above, 4..4, isUp = false)?.text)
        assertEquals(above, ChordProBlockItems.withItemMoved(below, 10..10, isUp = true)?.text)
    }

    @Test
    fun `an item can move only where it has somewhere to go`() {
        assertTrue(ChordProBlockItems.canItemMove(song, 8..10, isUp = true))
        assertFalse(ChordProBlockItems.canItemMove(song, 8..10, isUp = false))
        val up = ChordProBlockItems.withItemMoved(song, 8..10, isUp = true)!!.text
        assertFalse(ChordProBlockItems.canItemMove(up, 2..4, isUp = true))
        assertTrue(ChordProBlockItems.canItemMove(up, 2..4, isUp = false))
        assertFalse(ChordProBlockItems.canItemMove(song, 11..12, isUp = true))
    }

    @Test
    fun `an item removed takes its lines and the gap it stood alone in`() {
        assertEquals(text("{title: Song}", "", "{start_of_verse}", "[G]First", "{image: src=boat.png}", "Second", "{end_of_verse}"), ChordProBlockItems.withItemRemoved(song, 8..10))
        assertEquals(song.replace("{image: src=boat.png}\n", ""), ChordProBlockItems.withItemRemoved(song, 4..4))
        assertNull(ChordProBlockItems.withItemRemoved(song, 11..12))
    }
}
