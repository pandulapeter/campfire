/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.scales.Scales
import kotlin.test.Test
import kotlin.test.assertEquals

class ScaleChipBlockTest {

    @Test
    fun `every group has a row of chips followed by one per chord of it worth a scale`() {
        val exception = SongScaleException(chordNames = listOf("A7"), rootName = "A", scales = Scales.all.take(2))
        val groups = listOf(
            SongScaleGroup(label = null, rootName = "C", scales = Scales.all.take(3), exceptions = listOf(exception), joinsSeveral = false, hasUnnamed = false, opening = null, isHome = true),
            SongScaleGroup(label = "Solo", rootName = "D", scales = Scales.all.take(2), exceptions = emptyList(), joinsSeveral = false, hasUnnamed = false, opening = null, isHome = false),
        )
        val rows = scaleChipBlocksOf(groups)
        assertEquals(listOf(ScaleChipBlock(0, null), ScaleChipBlock(0, exception), ScaleChipBlock(1, null)), rows)
        assertEquals(listOf("C", "A", "D"), rows.map { it.rootNameOf(groups) })
    }
}
