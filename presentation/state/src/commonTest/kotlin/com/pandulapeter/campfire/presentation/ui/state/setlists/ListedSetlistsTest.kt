/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListedSetlistsTest {

    private val first = setlist("first.setlist.json")
    private val second = setlist("second.setlist.json")
    private val third = setlist("third.setlist.json")

    @Test
    fun `the first setlist listed is open until one is chosen`() {
        assertEquals(first.fileName, listed(first, second).openSetlistFileName(SetlistExpansion.Unchosen, reorderingFileName = null))
        assertNull(listed().openSetlistFileName(SetlistExpansion.Unchosen, reorderingFileName = null))
    }

    @Test
    fun `the chosen setlist is open and choosing none folds them all`() {
        assertEquals(second.fileName, listed(first, second).openSetlistFileName(SetlistExpansion.Chosen(second.fileName), reorderingFileName = null))
        assertNull(listed(first, second).openSetlistFileName(SetlistExpansion.Chosen(null), reorderingFileName = null))
    }

    @Test
    fun `a chosen setlist not listed leaves none open rather than a guess among several`() =
        assertNull(listed(first, second).openSetlistFileName(SetlistExpansion.Chosen(third.fileName), reorderingFileName = null))

    @Test
    fun `a setlist listed alone and the one being reordered are always open`() {
        assertEquals(first.fileName, listed(first).openSetlistFileName(SetlistExpansion.Chosen(null), reorderingFileName = null))
        assertEquals(first.fileName, listed(first, second).openSetlistFileName(SetlistExpansion.Chosen(second.fileName), reorderingFileName = first.fileName))
    }

    @Test
    fun `the shortcut’s setlist is the open one and nothing while none is`() {
        assertEquals(second, listed(first, second).shortcutSetlist(SetlistExpansion.Chosen(second.fileName), reorderingFileName = null))
        assertEquals(first, listed(first, second).shortcutSetlist(SetlistExpansion.Chosen(second.fileName), reorderingFileName = first.fileName))
        assertNull(listed(first, second).shortcutSetlist(SetlistExpansion.Chosen(null), reorderingFileName = null))
        assertNull(listed().shortcutSetlist(SetlistExpansion.Unchosen, reorderingFileName = null))
    }

    private fun listed(vararg setlists: Setlist) = ListedSetlists.Empty.copy(setlists = setlists.map { SetlistWithSongs(setlist = it, entries = emptyList()) })

    private fun setlist(fileName: String) = Setlist(
        fileName = fileName,
        title = fileName,
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = false,
        entries = emptyList(),
        size = 0L,
    )
}
