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

import kotlin.test.Test
import kotlin.test.assertEquals

class GridShortBarsTest {

    @Test
    fun `a tab’s bar neither votes nor is ever short`() {
        fun bar(cells: Int, chords: List<Double>, isTab: Boolean = false) =
            GridPlayedBar(chords = chords.map { GridPlayedChord("C", it) }, cells = cells, strokes = null, line = 0, bar = 0, isTab = isTab)
        val counted = listOf(bar(4, listOf(4.0)), bar(4, listOf(4.0)), bar(2, listOf(2.0)))
        val tabs = List(5) { bar(8, listOf(8.0), isTab = true) } + bar(2, listOf(2.0), isTab = true)
        assertEquals(mapOf(2 to 2), GridShortBars.of(counted + tabs, beats = List(counted.size + tabs.size) { 4 }))
    }
}
