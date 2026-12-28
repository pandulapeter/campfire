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

    @Test
    fun `a tab left open is closed before the lines that a tune under it or it itself comes to stand above`() {
        val tab = listOf("{start_of_tab}", "e|--1--|")
        val tune = listOf("{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}")
        val song = text(*(tab + tune + listOf("", "Words")).toTypedArray())
        assertEquals(tab + listOf("{end_of_tab}", "", "Words"), ChordProBlockItems.withItemRemoved(song, 2..6)?.trimEnd()?.lines())
        val down = ChordProBlockItems.withItemMoved(song, 2..6, isUp = false)!!
        assertEquals(tab + listOf("{end_of_tab}", "", "Words"), down.text.lines().take(5))
        assertEquals("{start_of_abc}", down.text.lines()[down.lines.single()])
        val up = ChordProBlockItems.withItemMoved(text(*(listOf("Words", "") + tab).toTypedArray()), 2..3, isUp = true)!!.text
        assertEquals(tab + listOf("{end_of_tab}", "Words"), up.trimEnd().lines().filter { it.isNotEmpty() })
    }

    @Test
    fun `the first rows of a tab cut by a comment or a picture move past it with the tab staying one`() {
        listOf("# second half", "{image: src=a.png}").forEach { cut ->
            val song = text("Words", "{start_of_tab}", "e|--1--3--|", cut, "e|--5--7--|", "{end_of_tab}")
            val moved = ChordProBlockItems.withItemMoved(song, 1..2, isUp = false)!!.text
            assertEquals(listOf("Words", cut, "{start_of_tab}", "e|--1--3--|", "e|--5--7--|", "{end_of_tab}"), moved.trimEnd().lines().filter { it.isNotEmpty() })
        }
    }

    @Test
    fun `a tab left open that lands between the rows of a cut one leaves the rest of them tablature`() {
        val cut = listOf("{start_of_tab}", "e|--1--3--|", "# second half", "e|--5--7--|", "{end_of_tab}")
        val moved = ChordProBlockItems.withItemMoved(text(*(cut + listOf("", "{start_of_tab}", "e|--9--|")).toTypedArray()), 6..7, isUp = true)!!.text
        val expected = cut.take(3) + listOf("{start_of_tab}", "e|--9--|") + cut.drop(3)
        assertEquals(expected, moved.trimEnd().lines().filter { it.isNotEmpty() })
    }
}
