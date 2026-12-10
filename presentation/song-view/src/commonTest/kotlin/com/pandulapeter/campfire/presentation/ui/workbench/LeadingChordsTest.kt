/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import kotlin.test.Test
import kotlin.test.assertEquals

class LeadingChordsTest {

    @Test
    fun `a chord held over several bars is named once`() {
        val chords = leadingChordsOf(sectionOf("| G . . . | G . . . | C . . . |"))
        assertEquals(listOf("G", "C"), chords.names)
        assertEquals(false, chords.isCut)
    }

    @Test
    fun `only the first four chords are named and the rest is marked as cut`() {
        val chords = leadingChordsOf(sectionOf("| G | C | D | Em | Am |"))
        assertEquals(listOf("G", "C", "D", "Em"), chords.names)
        assertEquals(true, chords.isCut)
    }

    @Test
    fun `an empty bar and a repeated bar add no chord`() {
        assertEquals(listOf("G", "C"), leadingChordsOf(sectionOf("| G . . . | | % | C . . . |")).names)
    }

    private fun sectionOf(bars: String) = ChordProGridSections.sectionsOf("{start_of_grid}\n$bars\n{end_of_grid}\n").single()
}
