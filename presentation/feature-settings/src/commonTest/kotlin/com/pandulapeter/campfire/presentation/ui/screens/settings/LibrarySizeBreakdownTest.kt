/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.presentation.ui.state.LibrarySummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibrarySizeBreakdownTest {

    @Test
    fun `the breakdown names every part that takes up space and in order and the total adds them all`() {
        val summary = summary(songsSize = 1_200, picturesSize = 34_000, attachmentsSize = 210_000)

        assertEquals(
            listOf(LibraryPart.SONGS to 1_200L, LibraryPart.PICTURES to 34_000L, LibraryPart.ATTACHMENTS to 210_000L),
            sizeBreakdownOf(summary),
        )
        assertEquals(245_200L, summary.size)
    }

    @Test
    fun `grooves are a part of their own after the setlists and count in the total`() {
        val summary = summary(songsSize = 1_200, setlistsSize = 300, groovesSize = 500, picturesSize = 34_000)

        assertEquals(
            listOf(LibraryPart.SONGS to 1_200L, LibraryPart.SETLISTS to 300L, LibraryPart.GROOVES to 500L, LibraryPart.PICTURES to 34_000L),
            sizeBreakdownOf(summary),
        )
        assertEquals(36_000L, summary.size)
    }

    @Test
    fun `a library that is only one part has no breakdown`() {
        assertTrue(sizeBreakdownOf(summary(songsSize = 1_200)).isEmpty())
        assertTrue(sizeBreakdownOf(summary()).isEmpty())
    }

    @Test
    fun `a library of grooves alone is told by its total and is not empty`() {
        val summary = summary(songCount = 0, grooveCount = 2, groovesSize = 500)

        assertTrue(sizeBreakdownOf(summary).isEmpty())
        assertEquals(500L, summary.size)
        assertFalse(summary.isEmpty)
    }

    @Test
    fun `a library without songs setlists or grooves is empty`() {
        assertTrue(summary(songCount = 0).isEmpty)
    }

    private fun summary(
        songCount: Int = 1,
        grooveCount: Int = 0,
        songsSize: Long = 0,
        setlistsSize: Long = 0,
        groovesSize: Long = 0,
        picturesSize: Long = 0,
        attachmentsSize: Long = 0,
    ) = LibrarySummary(
        songCount = songCount,
        setlistCount = 0,
        grooveCount = grooveCount,
        songsSize = songsSize,
        setlistsSize = setlistsSize,
        groovesSize = groovesSize,
        picturesSize = picturesSize,
        attachmentsSize = attachmentsSize,
    )
}
