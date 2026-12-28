/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import kotlin.test.Test
import kotlin.test.assertEquals

internal class DockPanelGridTest {

    private fun xsOf(widths: List<Int>, headers: Set<Int> = emptySet()) =
        dockPanelGridOf(widths = widths, headers = headers, maxWidth = 140, gap = 8).lines.map { line -> line.map { it.x } }

    @Test
    fun `diagrams that fit two to a line make two columns`() {
        assertEquals(listOf(listOf(0, 72), listOf(0, 72)), xsOf(listOf(64, 64, 64, 64)))
    }

    @Test
    fun `an odd last diagram stays in the first column`() {
        assertEquals(listOf(listOf(0, 72), listOf(0)), xsOf(listOf(64, 64, 64)))
    }

    @Test
    fun `a diagram too wide to share its line is centred in the panel`() {
        assertEquals(listOf(listOf(0, 72), listOf(28), listOf(0, 72)), xsOf(listOf(64, 64, 80, 64, 64)))
    }

    @Test
    fun `a wide last diagram alone on its line is centred too`() {
        assertEquals(listOf(listOf(0, 72), listOf(28)), xsOf(listOf(64, 64, 80)))
    }

    @Test
    fun `a narrow diagram pushed onto a line of its own by a wide one is centred`() {
        assertEquals(listOf(listOf(0, 72), listOf(36), listOf(28)), xsOf(listOf(64, 64, 64, 80)))
    }

    @Test
    fun `a header takes a line of its own over columns centred in the panel`() {
        assertEquals(
            listOf(listOf(0), listOf(2, 74), listOf(0), listOf(2, 74)),
            xsOf(widths = listOf(140, 64, 64, 140, 64, 64), headers = setOf(0, 3)),
        )
    }

    @Test
    fun `an odd last diagram under each header stays in the first column`() {
        assertEquals(
            listOf(listOf(0), listOf(2, 74), listOf(2), listOf(0), listOf(2, 74), listOf(2)),
            xsOf(widths = listOf(140, 64, 64, 64, 140, 64, 64, 64), headers = setOf(0, 4)),
        )
    }

    @Test
    fun `a panel with a header is as wide as its room`() {
        assertEquals(140, dockPanelGridOf(widths = listOf(140, 64), headers = setOf(0), maxWidth = 140, gap = 8).width)
        assertEquals(64, dockPanelGridOf(widths = listOf(64), headers = emptySet(), maxWidth = 140, gap = 8).width)
    }
}
