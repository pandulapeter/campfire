/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChartFromChordsOfferTest {

    @Test
    fun `a song with chords and no grid is offered its sung sections`() {
        val sections = chartFromChordsSectionsOf(BackingDraftReading(CHORDS_ONLY))
        assertEquals(listOf(listOf(listOf("G", "C")), listOf(listOf("D", "G"))), sections?.map { it.lines })
    }

    @Test
    fun `a song with a grid is offered nothing`() {
        assertNull(chartFromChordsSectionsOf(BackingDraftReading(CHORDS_ONLY + "\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n")))
    }

    @Test
    fun `a song without chords is offered nothing`() {
        assertNull(chartFromChordsSectionsOf(BackingDraftReading("{title: Quiet}\n\nNo chords here\n")))
    }

    private companion object {
        val CHORDS_ONLY = """
            {title: Offer}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_chorus}
            [D]Sing it [G]loud
            {end_of_chorus}
        """.trimIndent() + "\n"
    }
}
