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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AddBackingOfferTest {

    @Test
    fun `a song with chords and no grid is offered backing for every section`() {
        assertTrue(isAddBackingOfferedFor(BackingDraftReading(CHORDS_ONLY)))
    }

    @Test
    fun `a song with a grid is offered nothing`() {
        assertFalse(isAddBackingOfferedFor(BackingDraftReading(CHORDS_ONLY + "\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n")))
    }

    @Test
    fun `a song without chords is offered nothing`() {
        assertFalse(isAddBackingOfferedFor(BackingDraftReading("{title: Quiet}\n\nNo chords here\n")))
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
