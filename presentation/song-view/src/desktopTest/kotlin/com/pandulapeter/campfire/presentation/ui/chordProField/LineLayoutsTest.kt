/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

internal class LineLayoutsTest {

    init {
        registerComposeUiRuntime()
    }

    private val density = Density(1f)
    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), density, LayoutDirection.Ltr)
    private val fieldLayout = measurer.measure("[C]Sing along\n[G]and on")

    @Test
    fun `a line drawn again as it was is not laid out again`() {
        val lineLayouts = LineLayouts(measurer)
        assertSame(drawFirstLine(lineLayouts), drawFirstLine(lineLayouts))
    }

    @Test
    fun `a line whose font has changed since it was laid out is laid out again`() {
        var isStale = false
        val lineLayouts = LineLayouts(measurer, hasStaleFonts = { isStale })
        val before = drawFirstLine(lineLayouts)
        isStale = true
        assertNotSame(before, drawFirstLine(lineLayouts))
    }

    private fun drawFirstLine(lineLayouts: LineLayouts): TextLayoutResult {
        lineLayouts.startDrawing(style = TextStyle.Default, density = density, layoutDirection = LayoutDirection.Ltr)
        val layout = lineLayouts.drawnLine(fieldLayout, line = 0) { _, _ -> emptyList() }.layout
        lineLayouts.finishDrawing()
        return layout
    }
}
