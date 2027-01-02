/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.withItemOrder
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class SetlistRowsTest {

    private val first = setlistWithSongs("first", description = "", "a", "b", "c")
    private val second = setlistWithSongs("second", description = "For the encore", "d")

    @Test
    fun `without a drag the rows are the entries`() = assertEquals(
        first.entries.map { SetlistRow.Song(entry = it, index = it.index, note = "", gridIndex = it.index) },
        first.rows(dragOrder = null),
    )

    @Test
    fun `a drag renumbers the rows by the slot they now sit in`() {
        val rows = first.rows(dragOrder = listOf("b", "a", "c"))
        assertEquals(listOf("b", "a", "c"), rows.map { it.id })
        assertEquals(listOf(0, 1, 2), rows.map { (it as SetlistRow.Song).index })
    }

    @Test
    fun `a dragged name the setlist no longer has is left out`() =
        assertEquals(listOf("c", "a"), first.rows(dragOrder = listOf("c", "gone", "a")).map { it.id })

    @Test
    fun `a header counts the headers and summaries before it and the open setlist’s entries`() {
        val setlists = listOf(second, first)
        assertEquals(0, setlists.headerIndexOf("second.setlist.json", openFileName = "second.setlist.json"))
        assertEquals(4, setlists.headerIndexOf("first.setlist.json", openFileName = "second.setlist.json"))
        assertEquals(5, listOf(first, second).headerIndexOf("second.setlist.json", openFileName = "first.setlist.json"))
        assertNull(setlists.headerIndexOf("third.setlist.json", openFileName = null))
        assertNull(setlists.headerIndexOf(null, openFileName = null))
    }

    @Test
    fun `a folded setlist counts its header alone and no description`() {
        assertEquals(1, listOf(second, first).headerIndexOf("first.setlist.json", openFileName = "first.setlist.json"))
        assertEquals(1, listOf(first, second).headerIndexOf("second.setlist.json", openFileName = null))
    }

    @Test
    fun `a header in read only mode counts the open setlist’s songs but no button for adding songs before it`() {
        assertEquals(3, listOf(second, first).headerIndexOf("first.setlist.json", openFileName = "second.setlist.json", isPerformanceModeEnabled = true))
        assertEquals(1, listOf(second, first).headerIndexOf("first.setlist.json", openFileName = null, isPerformanceModeEnabled = true))
    }

    @Test
    fun `an open followed setlist counts its state but no button for adding songs`() {
        val followed = setlistWithSongs("followed:key/band", description = "", "a", "b")
        assertEquals(4, listOf(followed, second).headerIndexOf("second.setlist.json", openFileName = "followed:key/band.setlist.json"))
        assertEquals(1, listOf(followed, second).headerIndexOf("second.setlist.json", openFileName = null))
        assertFalse(followed.canReorder)
    }

    @Test
    fun `a countdown counts as a summary before a header even without a description or folded`() {
        val counted = setlistWithSongs("counted", description = "", "a", "b", "c", isCountdownShown = true)
        assertEquals(6, listOf(counted, second).headerIndexOf("second.setlist.json", openFileName = "counted.setlist.json"))
        assertEquals(2, listOf(counted, second).headerIndexOf("second.setlist.json", openFileName = null))
    }

    @Test
    fun `a row moves one place either way`() {
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").movedOnePlace(from = 0, by = 1))
        assertEquals(listOf("a", "c", "b"), listOf("a", "b", "c").movedOnePlace(from = 2, by = -1))
    }

    @Test
    fun `only a setlist in use with two rows or more can be reordered`() {
        assertTrue(first.canReorder)
        assertFalse(second.canReorder)
        assertTrue(second.withBreaks(before = "d", interval).canReorder)
        assertFalse(first.copy(setlist = first.setlist.copy(isArchived = true)).canReorder)
    }

    @Test
    fun `a move within a setlist puts the song where it was dropped`() {
        val moved = null.afterMove(from = key("first", "a"), to = key("first", "c"), setlists = listOf(first, second))

        assertEquals(DraggedSetlist(setlistFileName = "first.setlist.json", itemIds = listOf("b", "c", "a")), moved)
    }

    @Test
    fun `a move continues from the order the drag has put the setlist in`() {
        val dragged = DraggedSetlist(setlistFileName = "first.setlist.json", itemIds = listOf("c", "b", "a"))

        assertEquals(listOf("b", "c", "a"), dragged.afterMove(from = key("first", "c"), to = key("first", "b"), setlists = listOf(first))?.itemIds)
    }

    @Test
    fun `a move onto another setlist or onto no song is no move`() {
        assertNull(null.afterMove(from = key("first", "a"), to = key("second", "d"), setlists = listOf(first, second)))
        assertNull(null.afterMove(from = key("first", "a"), to = SetlistItemKey("setlist_first.setlist.json"), setlists = listOf(first)))
    }

    @Test
    fun `a drag settles once the library has its order`() {
        val dragged = DraggedSetlist(setlistFileName = "first.setlist.json", itemIds = listOf("a", "b", "c"))

        assertTrue(dragged.isSettledBy(first, isDragging = false))
        assertFalse(dragged.copy(itemIds = listOf("b", "a", "c")).isSettledBy(first, isDragging = false))
    }

    @Test
    fun `a drag is given up for a setlist that changed its songs or went or was archived`() {
        val dragged = DraggedSetlist(setlistFileName = "first.setlist.json", itemIds = listOf("b", "a"))

        assertTrue(dragged.isSettledBy(first, isDragging = false))
        assertTrue(dragged.isSettledBy(null, isDragging = false))
        assertTrue(dragged.copy(itemIds = listOf("b", "a", "c")).isSettledBy(first.copy(setlist = first.setlist.copy(isArchived = true)), isDragging = false))
    }

    @Test
    fun `a break is a row of its own that takes no number and starts the columns again`() {
        val rows = first.withBreaks(before = "b", interval).rows(dragOrder = null)

        assertEquals(listOf("a", null, "b", "c"), rows.map { (it as? SetlistRow.Song)?.id })
        assertEquals(interval, (rows[1] as SetlistRow.Break).setlistBreak)
        assertEquals(listOf(0, 1, 2), rows.filterIsInstance<SetlistRow.Song>().map { it.index })
        assertEquals(listOf(0, 0, 1), rows.filterIsInstance<SetlistRow.Song>().map { it.gridIndex })
    }

    @Test
    fun `a header counts the breaks of the open setlist before it`() {
        val setlists = listOf(first.withBreaks(before = "b", interval, interval), second)
        assertEquals(7, setlists.headerIndexOf("second.setlist.json", openFileName = "first.setlist.json"))
        assertEquals(1, setlists.headerIndexOf("second.setlist.json", openFileName = null))
    }

    @Test
    fun `a dragged break moves like a song and settles only once the library has it there`() {
        val setlist = first.withBreaks(before = "b", interval)
        val breakId = setlist.rows(dragOrder = null)[1].id
        val moved = null.afterMove(from = key("first", breakId), to = key("first", "c"), setlists = listOf(setlist))

        assertEquals(listOf("a", "b", "c", breakId), moved?.itemIds)
        assertFalse(moved!!.isSettledBy(setlist, isDragging = false))
        assertTrue(moved.isSettledBy(setlist.copy(setlist = setlist.setlist.withItemOrder(moved.itemIds)), isDragging = false))
    }

    @Test
    fun `a break dragged past one that reads the same settles once the library has the order`() {
        val setlist = first.withBreaks(before = "b", interval).let { it.copy(setlist = it.setlist.copy(closingBreaks = listOf(interval))) }
        val ids = setlist.rows(dragOrder = null).map { it.id }
        val dragged = DraggedSetlist(setlistFileName = "first.setlist.json", itemIds = listOf(ids[0], ids[2], ids[3], ids[4], ids[1]))

        assertFalse(dragged.isSettledBy(setlist, isDragging = false))
        assertTrue(dragged.isSettledBy(setlist.copy(setlist = setlist.setlist.withItemOrder(dragged.itemIds)), isDragging = false))
    }

    @Test
    fun `a break held past one that reads the same keeps the order it was dragged into`() {
        val setlist = first.withBreaks(before = "b", interval, interval)
        val ids = setlist.rows(dragOrder = null).map { it.id }
        val dragged = DraggedSetlist(setlistFileName = "first.setlist.json", itemIds = listOf(ids[0], ids[2], ids[1], ids[3], ids[4]))

        assertFalse(dragged.isSettledBy(setlist, isDragging = true))
        assertTrue(dragged.isSettledBy(setlist, isDragging = false))
    }

    private val interval = Setlist.Break(title = "Interval", length = 20.minutes)

    private fun SetlistWithSongs.withBreaks(before: String, vararg breaks: Setlist.Break) =
        copy(setlist = setlist.copy(entries = setlist.entries.map { if (it.songFileName == before) it.copy(breaks = breaks.toList()) else it }))

    private fun key(setlist: String, song: String) = SetlistItemKey(setlistFileName = "$setlist.setlist.json", itemId = song)

    private fun setlistWithSongs(
        name: String,
        description: String,
        vararg songFileNames: String,
        isCountdownShown: Boolean = false,
    ) = SetlistWithSongs(
        setlist = Setlist(
            fileName = "$name.setlist.json",
            title = name,
            description = description,
            date = LocalDate(2026, 1, 1),
            isCountdownShown = isCountdownShown,
            isArchived = false,
            entries = songFileNames.map { Setlist.Entry(songFileName = it) },
            size = 0,
        ),
        entries = songFileNames.mapIndexed { index, songFileName -> SetlistWithSongs.Entry.Missing(index = index, songFileName = songFileName) },
    )
}
