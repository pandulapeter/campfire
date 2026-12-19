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

import com.pandulapeter.campfire.chordpro.grid.BackingAddition
import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AddedBackingTest {

    @Test
    fun `backing added to a part in another meter than the song counts its bars in the part’s`() {
        val text = "{title: Waltz chorus}\n{time: 4/4}\n{start_of_verse}\n[C]One two [G]three four\n{end_of_verse}\n\n" +
            "{time: 3/4}\n{start_of_chorus}\n[F]Round [C]and [G]round [Am]and [F]round\n{end_of_chorus}\n"
        fun chartedIn(beatsPerBar: Int) = (ChordProAddedBacking.withBackingAdded(text, 1, "Chorus", beatsPerBar) as BackingAddition.Written).text
        assertNotEquals(chartedIn(4), chartedIn(3))
        assertEquals(chartedIn(3), withBackingAdded(text, section = 1, label = "Chorus"))
    }
}
