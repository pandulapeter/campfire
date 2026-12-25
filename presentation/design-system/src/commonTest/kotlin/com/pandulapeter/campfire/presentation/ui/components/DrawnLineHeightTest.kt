/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class DrawnLineHeightTest {

    private val label = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    private val field = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)

    @Test
    fun `a line keeps its proportion to its letters where larger sizes grow less`() {
        assertEquals(32.dp, AndroidLikeDensity.drawnLineHeight(label))
    }

    @Test
    fun `a line is as tall as its line height where every size grows alike`() {
        assertEquals(24.dp, EvenDensity.drawnLineHeight(label))
    }

    @Test
    fun `text that would be drawn taller than its room is written smaller and fills it exactly`() {
        val fitted = AndroidLikeDensity.fitting(height = 40.dp, styles = listOf(field))

        assertEquals(40f, fitted.drawnLineHeight(field).value, absoluteTolerance = 0.01f)
    }

    @Test
    fun `text that fits its room keeps the text size of the system`() {
        assertSame(AndroidLikeDensity, AndroidLikeDensity.fitting(height = 42.dp, styles = listOf(field)))
    }

    /** Twice as large up to 12 sp, and less than that past it, as Android enlarges text at its largest setting. */
    private object AndroidLikeDensity : Density {
        override val density = 1f
        override val fontScale = 2f
        override fun TextUnit.toDp(): Dp = if (value <= 12f) (value * 2).dp else (value + 12).dp
    }

    private object EvenDensity : Density {
        override val density = 1f
        override val fontScale = 1.5f
        override fun TextUnit.toDp(): Dp = (value * fontScale).dp
    }
}
