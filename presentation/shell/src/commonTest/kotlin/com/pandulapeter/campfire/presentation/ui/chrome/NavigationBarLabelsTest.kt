/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationBarLabelsTest {

    @Test
    fun `five short labels at phone width are all shown`() {
        assertTrue(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = listOf(40.dp, 52.dp, 50.dp, 34.dp, 50.dp)))
    }

    @Test
    fun `a label that fits its share only shrunk to the floor still keeps every label`() {
        // Five items at 360dp share 65.6dp each, a dp of it kept for rounding, so a label up to about 86dp fits at 75%.
        assertTrue(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = listOf(40.dp, 52.dp, 86.dp, 34.dp, 50.dp)))
        assertFalse(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = listOf(40.dp, 52.dp, 87.dp, 34.dp, 50.dp)))
    }

    @Test
    fun `fewer items leave each label more room`() {
        val labels = listOf(110.dp, 100.dp, 90.dp, 80.dp, 70.dp)
        assertFalse(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = labels))
        assertTrue(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = labels.take(3)))
    }

    @Test
    fun `a wider bar keeps labels that a phone cannot`() {
        val labels = List(5) { 120.dp }
        assertFalse(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = labels))
        assertTrue(areAllNavigationBarLabelsShown(barWidth = 560.dp, labelWidths = labels))
    }

    @Test
    fun `a bar without items shows every label`() {
        assertTrue(areAllNavigationBarLabelsShown(barWidth = 360.dp, labelWidths = emptyList()))
    }
}
