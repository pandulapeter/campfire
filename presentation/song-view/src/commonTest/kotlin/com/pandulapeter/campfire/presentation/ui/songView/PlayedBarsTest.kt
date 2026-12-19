/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayedBarsTest {

    @Test
    fun `the bars before the one heard are dimmed and it and those after it are not`() {
        val lit = listOf(TabLitBar(system = 1, bar = 2) to 1f)
        assertEquals(1f, playedDimmingOf(TabLitBar(0, 5), lit))
        assertEquals(1f, playedDimmingOf(TabLitBar(1, 1), lit))
        assertEquals(0f, playedDimmingOf(TabLitBar(1, 2), lit))
        assertEquals(0f, playedDimmingOf(TabLitBar(1, 3), lit))
        assertEquals(0f, playedDimmingOf(TabLitBar(2, 0), lit))
    }

    @Test
    fun `nothing is dimmed once the light is out`() {
        assertEquals(0f, playedDimmingOf(TabLitBar(0, 0), emptyList()))
    }

    @Test
    fun `a loop starting again brings back every bar`() {
        assertEquals(0f, playedDimmingOf(TabLitBar(0, 3), listOf(TabLitBar(0, 0) to 1f)))
    }

    @Test
    fun `the bar just left dims as the light moves on and the bars before it stay dimmed`() {
        val lit = listOf(TabLitBar(0, 2) to 0.3f, TabLitBar(0, 1) to 0.7f)
        assertEquals(0.3f, playedDimmingOf(TabLitBar(0, 1), lit))
        assertEquals(1f, playedDimmingOf(TabLitBar(0, 0), lit))
    }

    @Test
    fun `a line is dimmed from its start to the bar lit - with what it draws before its first bar`() {
        assertEquals(listOf(PlayedSpan(0f, 40f, 1f)), playedSpansOf(lineStart = 0f, start = 10f, end = 100f, edges = listOf(40f to 1f)))
    }

    @Test
    fun `a line before the one lit is dimmed whole`() {
        assertEquals(listOf(PlayedSpan(0f, 100f, 1f)), playedSpansOf(lineStart = 0f, start = 10f, end = 100f, edges = listOf(100f to 1f)))
    }

    @Test
    fun `a line is not dimmed when its first bar is lit or nothing is`() {
        assertEquals(emptyList(), playedSpansOf(lineStart = 0f, start = 10f, end = 100f, edges = listOf(5f to 1f)))
        assertEquals(emptyList(), playedSpansOf(lineStart = 0f, start = 10f, end = 100f, edges = listOf(10f to 1f)))
        assertEquals(emptyList(), playedSpansOf(lineStart = 0f, start = 10f, end = 100f, edges = emptyList()))
    }

    @Test
    fun `stretches between two lights moving never overlap`() {
        val spans = playedSpansOf(lineStart = 0f, start = 0f, end = 100f, edges = listOf(60f to 0.4f, 30f to 0.6f))
        assertEquals(listOf(PlayedSpan(0f, 30f, 1f), PlayedSpan(30f, 60f, 0.4f)), spans)
    }
}
