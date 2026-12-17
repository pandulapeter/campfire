/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ChristmasCardTest {

    @Test
    fun `the card is shown through December of any year and on no other day`() {
        assertTrue(isShown(today = LocalDate(2026, 12, 1)))
        assertTrue(isShown(today = LocalDate(2027, 12, 31)))
        assertFalse(isShown(today = LocalDate(2026, 11, 30)))
        assertFalse(isShown(today = LocalDate(2027, 1, 1)))
    }

    @Test
    fun `the card stays away once closed`() {
        assertFalse(isShown(isDismissed = true))
    }

    @Test
    fun `the card is for a library read and holding fewer than three songs`() {
        assertTrue(isShown(librarySongCount = 2))
        assertFalse(isShown(librarySongCount = 3))
        assertFalse(isShown(librarySongCount = null))
    }

    @Test
    fun `an empty library shows the card under its placeholder and no other placeholder does`() {
        assertTrue(isShown(librarySongCount = 0, placeholder = Placeholder.NO_SONGS))
        assertFalse(isShown(librarySongCount = 0, placeholder = Placeholder.LOADING))
        assertFalse(isShown(placeholder = Placeholder.ALL_SONGS_HIDDEN))
    }

    @Test
    fun `the card is not shown with a search or the selection or performance mode`() {
        assertFalse(isShown(isSearchOpen = true))
        assertFalse(isShown(isSelecting = true))
        assertFalse(isShown(isPerformanceModeEnabled = true))
    }

    @Test
    fun `the card leads to a file the website offers`() {
        assertNotNull(christmasSetlist())
    }

    private fun isShown(
        today: LocalDate = LocalDate(2026, 12, 17),
        isDismissed: Boolean = false,
        librarySongCount: Int? = 2,
        placeholder: Placeholder? = null,
        isSearchOpen: Boolean = false,
        isSelecting: Boolean = false,
        isPerformanceModeEnabled: Boolean = false,
    ) = isChristmasCardShown(
        today = today,
        isDismissed = isDismissed,
        librarySongCount = librarySongCount,
        placeholder = placeholder,
        isSearchOpen = isSearchOpen,
        isSelecting = isSelecting,
        isPerformanceModeEnabled = isPerformanceModeEnabled,
    )
}
