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

    @Test
    fun `a piece of the line heard is dimmed as far as the light is past it`() {
        assertEquals(0f, playedDimmingWithin(isLinePlayed = false, lineAlpha = 1f, lit = 1f, litAfter = 0f))
        assertEquals(0.3f, playedDimmingWithin(isLinePlayed = false, lineAlpha = 1f, lit = 0.7f, litAfter = 0.3f), 0.001f)
        assertEquals(1f, playedDimmingWithin(isLinePlayed = false, lineAlpha = 1f, lit = 0f, litAfter = 1f))
    }

    @Test
    fun `a piece already dimmed stays as dimmed while its line fades to it`() {
        listOf(1f, 0.8f, 0.6f, PLAYED_ALPHA).forEach { lineAlpha ->
            val dimming = playedDimmingWithin(isLinePlayed = true, lineAlpha = lineAlpha, lit = 0f, litAfter = 0f)
            assertEquals(PLAYED_ALPHA, lineAlpha * (1f - dimming * (1f - PLAYED_ALPHA)), 0.001f)
        }
    }

    @Test
    fun `the last piece of a line played dims as its light goes out and is never dimmed twice`() {
        assertEquals(0f, playedDimmingWithin(isLinePlayed = true, lineAlpha = 1f, lit = 1f, litAfter = 0f))
        assertEquals(0.5f, playedDimmingWithin(isLinePlayed = true, lineAlpha = 1f, lit = 0.5f, litAfter = 0f), 0.001f)
        assertEquals(0f, playedDimmingWithin(isLinePlayed = true, lineAlpha = PLAYED_ALPHA, lit = 0f, litAfter = 0f))
    }

    @Test
    fun `a line that stops being played comes back as a whole`() {
        assertEquals(0f, playedDimmingWithin(isLinePlayed = false, lineAlpha = 0.6f, lit = 0f, litAfter = 0f))
    }

    @Test
    fun `the words before the place reached are dimmed and those from it on are not`() {
        assertEquals(listOf(0..9 to 1f), playedWordSpansOf(length = 30, lit = listOf(10 to 1f), isLinePlayed = false, lineAlpha = 1f))
        assertEquals(emptyList(), playedWordSpansOf(length = 30, lit = listOf(0 to 1f), isLinePlayed = false, lineAlpha = 1f))
        assertEquals(emptyList(), playedWordSpansOf(length = 30, lit = emptyList(), isLinePlayed = false, lineAlpha = 1f))
    }

    @Test
    fun `a chord after the last word of a line dims the whole line`() {
        assertEquals(listOf(0..29 to 1f), playedWordSpansOf(length = 30, lit = listOf(30 to 1f), isLinePlayed = false, lineAlpha = 1f))
    }

    @Test
    fun `the words just sung dim as the light moves to the next place`() {
        val spans = playedWordSpansOf(length = 30, lit = listOf(20 to 0.25f, 10 to 0.75f), isLinePlayed = false, lineAlpha = 1f)
        assertEquals(listOf(0..9, 10..19), spans.map { it.first })
        assertEquals(1f, spans[0].second, 0.001f)
        assertEquals(0.25f, spans[1].second, 0.001f)
    }

    @Test
    fun `every word of a line sung stays dimmed but the ones its light is leaving`() {
        val spans = playedWordSpansOf(length = 30, lit = listOf(20 to 1f), isLinePlayed = true, lineAlpha = 1f)
        assertEquals(listOf(0..19 to 1f), spans)
    }
}
