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
import com.pandulapeter.campfire.presentation.ui.state.setlists.ListedSetlists
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetlistRemovalTest {

    private val first = setlistWithSongs("first", description = "", "a", "b")
    private val second = setlistWithSongs("second", description = "For the encore", "c")

    @Test
    fun `a deleted setlist and a song taken out of one are removals`() {
        assertTrue(listed(first).isRemovalFrom(listed(first, second)))
        assertTrue(listed(setlistWithSongs("first", description = "", "b"), second).isRemovalFrom(listed(first, second)))
    }

    @Test
    fun `a break taken out is a removal and one put in is not`() {
        val withBreak = first.copy(setlist = first.setlist.copy(closingBreaks = listOf(Setlist.Break(title = "Interval"))))
        assertTrue(listed(first).isRemovalFrom(listed(withBreak)))
        assertFalse(listed(withBreak).isRemovalFrom(listed(first)))
    }

    @Test
    fun `a rename or an addition or a list unchanged is not a removal`() {
        assertFalse(listed(first, setlistWithSongs("renamed", description = "", "c")).isRemovalFrom(listed(first, second)))
        assertFalse(listed(first, second).isRemovalFrom(listed(first)))
        assertFalse(listed(first, second).isRemovalFrom(listed(second, first)))
    }

    @Test
    fun `a search and a library still being read and the last setlist leaving are not staged`() {
        assertFalse(listed(first).copy(filterKey = "a").isRemovalFrom(listed(first, second)))
        assertFalse(listed(first).copy(isLibraryRead = false).isRemovalFrom(listed(first, second)))
        assertFalse(listed().isRemovalFrom(listed(first)))
    }

    @Test
    fun `the keys stand where the grid counts the headers`() {
        val followed = setlistWithSongs("followed:key/band", description = "", "d", "e")
        val setlists = listOf(second, followed, first)
        listOf(false, true).forEach { isPerformanceModeEnabled ->
            listOf("first.setlist.json", "second.setlist.json", "followed:key/band.setlist.json", null).forEach { open ->
                assertEquals(
                    setlists.headerIndexOf("first.setlist.json", openFileName = open, isPerformanceModeEnabled = isPerformanceModeEnabled),
                    listed(second, followed, first).itemKeys(open, isPerformanceModeEnabled).indexOf(SetlistItemKey.header("first.setlist.json")),
                )
            }
        }
    }

    private fun listed(vararg setlists: SetlistWithSongs) = ListedSetlists.Empty.copy(setlists = setlists.toList(), isLibraryRead = true)

    private fun setlistWithSongs(
        name: String,
        description: String,
        vararg songFileNames: String,
    ) = SetlistWithSongs(
        setlist = Setlist(
            fileName = "$name.setlist.json",
            title = name,
            description = description,
            date = LocalDate(2026, 1, 1),
            isArchived = false,
            entries = songFileNames.map { Setlist.Entry(songFileName = it) },
            size = 0,
        ),
        entries = songFileNames.mapIndexed { index, songFileName -> SetlistWithSongs.Entry.Missing(index = index, songFileName = songFileName) },
    )
}
