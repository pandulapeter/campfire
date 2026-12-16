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
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

internal class LineLayoutsTest {

    init {
        registerComposeUiRuntime()
    }

    private val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr)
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

    @Test
    fun `a line is drawn in the text size the field was laid out in, not the screen’s`() {
        val largerField = measurer.measure("[C]Sing along\n[G]and on", density = Density(density = 1f, fontScale = 2f))
        val layout = drawFirstLine(LineLayouts(measurer), largerField)
        assertEquals(largerField.getLineRight(0) - largerField.getLineLeft(0), layout.size.width.toFloat(), absoluteTolerance = 1f)
    }

    private fun drawFirstLine(lineLayouts: LineLayouts, fieldLayout: TextLayoutResult = this.fieldLayout): TextLayoutResult {
        lineLayouts.startDrawing(style = TextStyle.Default, fieldLayout = fieldLayout)
        val layout = lineLayouts.drawnLine(fieldLayout, line = 0) { _, _ -> emptyList() }.layout
        lineLayouts.finishDrawing()
        return layout
    }
}
