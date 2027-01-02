/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SetlistSlotsTest {

    @Test
    fun `preserves positions including missing entries`() {
        val entries = listOf("first.cho", "missing.cho", "last.cho").map { Setlist.Entry(it) }
        assertEquals(slots(listOf(0, 2), 3), buildSetlistSlots(entries, closingBreaks = emptyList(), listOf("first.cho", "last.cho")))
    }

    @Test
    fun `duplicate names use first entry`() {
        val entries = listOf("song.cho", "song.cho").map { Setlist.Entry(it) }
        assertEquals(slots(listOf(0), 2), buildSetlistSlots(entries, closingBreaks = emptyList(), listOf("song.cho")))
    }

    @Test
    fun `a page has the note of its entry and every break since the page before it`() {
        val (first, second, third) = listOf("First", "Second", "Third").map { Setlist.Break(title = it) }
        val entries = listOf(
            Setlist.Entry("first.cho", note = "Capo"),
            Setlist.Entry("missing.cho", note = "Gone", breaks = listOf(first)),
            Setlist.Entry("last.cho", breaks = listOf(second, third)),
        )
        assertEquals(
            SetlistSlots(slotByPage = listOf(0, 2), entryCount = 3, noteByPage = listOf("Capo", ""), breaksByPage = listOf(emptyList(), listOf(first, second, third))),
            buildSetlistSlots(entries, closingBreaks = emptyList(), listOf("first.cho", "last.cho")),
        )
    }

    @Test
    fun `the breaks after the last page are its own and those of the missing songs after it`() {
        val (first, second) = listOf("First", "Second").map { Setlist.Break(title = it) }
        val entries = listOf(Setlist.Entry("first.cho"), Setlist.Entry("missing.cho", breaks = listOf(first)))
        assertEquals(listOf(first, second), buildSetlistSlots(entries, closingBreaks = listOf(second), listOf("first.cho"))?.closingBreaks)
    }

    private fun slots(slotByPage: List<Int>, entryCount: Int) =
        SetlistSlots(slotByPage = slotByPage, entryCount = entryCount, noteByPage = slotByPage.map { "" }, breaksByPage = slotByPage.map { emptyList() })

    @Test
    fun `unavailable pager song invalidates all slots`() {
        val entries = listOf(Setlist.Entry("present.cho"))
        assertNull(buildSetlistSlots(entries, closingBreaks = emptyList(), listOf("present.cho", "removed.cho")))
        assertNull(buildSetlistSlots(emptyList(), closingBreaks = emptyList(), listOf("renaming.cho")))
    }
}
