/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import kotlin.test.Test
import kotlin.test.assertEquals

internal class GridMarksTest {

    @Test
    fun `grids sung over are marked in the song’s order and the rest are not`() {
        assertEquals(mapOf(1 to 0, 3 to 1), gridMarksOf(environments = listOf(0, 1, 2, 3), sungGrids = setOf(3, 1)))
    }

    @Test
    fun `a song with nothing sung over a grid has no marks`() {
        assertEquals(emptyMap(), gridMarksOf(environments = listOf(0, 1), sungGrids = emptySet()))
    }

    @Test
    fun `the sections of one grid share its mark`() {
        assertEquals(mapOf(0 to 0, 1 to 0, 2 to 1), gridMarksOf(environments = listOf(4, 4, 6), sungGrids = setOf(4, 6)))
    }
}
