/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongSpaceBackingsTest {

    private val song = CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0)
    private val other = CampfireDestination.SongDetails(songFileNames = listOf("b.cho"), setlistFileName = null, initialIndex = 0)

    @Test
    fun `the song on top says whether it has a backing - nothing is said where no song is on top`() {
        val backStack = mutableListOf<CampfireDestination>(CampfireDestination.Metronome)
        val backings = SongSpaceBackings(backStack)
        assertNull(backings.onTop)
        backStack += song
        assertEquals(false, backings.onTop)
        backings.report(song, hasBacking = true)
        assertEquals(true, backings.onTop)
        backStack += other
        backings.report(other, hasBacking = false)
        assertEquals(false, backings.onTop)
        backStack.removeAt(backStack.lastIndex)
        assertEquals(true, backings.onTop)
        backStack += CampfireDestination.Backing
        assertNull(backings.onTop)
    }

    @Test
    fun `a screen no longer on the back stack is not remembered`() {
        val backStack = mutableListOf<CampfireDestination>(song)
        val backings = SongSpaceBackings(backStack)
        backings.report(other, hasBacking = true)
        backStack[0] = other
        assertEquals(false, backings.onTop)
    }
}
