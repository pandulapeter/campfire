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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class NameStyleTest {

    private val style = TextStyle()

    @Test
    fun `a name of the interface’s own direction is drawn as any text`() {
        assertSame(style, style.inDirectionOf(name = "Help!", layoutDirection = LayoutDirection.Ltr))
        assertSame(style, style.inDirectionOf(name = "אני ואתה!", layoutDirection = LayoutDirection.Rtl))
    }

    @Test
    fun `a name of the other direction is written in its own and stays at the interface’s side`() {
        listOf("Help!", "B♭", "+2").forEach { name ->
            val drawn = style.inDirectionOf(name = name, layoutDirection = LayoutDirection.Rtl)
            assertEquals(TextDirection.Ltr to TextAlign.Right, drawn.textDirection to drawn.textAlign)
        }
        val drawn = style.inDirectionOf(name = "אני ואתה!", layoutDirection = LayoutDirection.Ltr)
        assertEquals(TextDirection.Rtl to TextAlign.Left, drawn.textDirection to drawn.textAlign)
    }

    @Test
    fun `a centered name stays centered`() {
        val centered = TextStyle(textAlign = TextAlign.Center)
        assertEquals(TextAlign.Center, centered.inDirectionOf(name = "Help!", layoutDirection = LayoutDirection.Rtl).textAlign)
    }

    @Test
    fun `a text made of isolated parts keeps the interface’s order where a letter or none at all is of its direction`() {
        listOf("\u2068Help!\u2069 · \u2068אני ואתה\u2069", "\u20683\u2069 · \u206890\u2069").forEach { text ->
            assertSame(style, style.inDirectionOf(name = text, layoutDirection = LayoutDirection.Rtl))
        }
    }

    @Test
    fun `a text made of isolated names of the other direction alone is written in theirs`() {
        val drawn = style.inDirectionOf(name = "\u2068Help!\u2069 · \u2068The Beatles\u2069", layoutDirection = LayoutDirection.Rtl)
        assertEquals(TextDirection.Ltr to TextAlign.Right, drawn.textDirection to drawn.textAlign)
    }
}
