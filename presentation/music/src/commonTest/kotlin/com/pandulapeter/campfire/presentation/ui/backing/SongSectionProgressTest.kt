/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongSectionProgressTest {

    private fun grid(environment: Int, bars: Int) = List(bars) { SongHeardBar(environment = environment, line = 0, bar = it, index = it) }

    private fun sung(environment: Int, ordinal: Int, bars: Int, occurrence: Int = 0) =
        List(bars) { SongHeardBar(environment = environment, line = 0, bar = it, sung = ordinal, index = it, occurrence = occurrence) }

    // An intro of four bars, a verse sung over it, a chorus of two lone rows of two bars each, and the verse's recall.
    private val heard = grid(0, 4) + sung(0, ordinal = 0, bars = 4) + grid(1, 2) + grid(2, 2) + sung(0, ordinal = 0, bars = 4, occurrence = 1)

    private fun progressOf(loopBar: Int?, environments: List<Int> = emptyList(), sung: Int? = null) =
        songSectionProgressOf(heard = heard, loopBar = loopBar, environments = environments, sung = sung)

    @Test
    fun `a section in play counts the bar heard among its bars`() {
        assertEquals(0.25f, progressOf(0, environments = listOf(0)))
        assertEquals(0.75f, progressOf(2, environments = listOf(0)))
    }

    @Test
    fun `the bar heard counts as far as it has played`() {
        assertEquals(0f, songSectionProgressOf(heard = heard, loopBar = 0, environments = listOf(0), sung = null, barFraction = 0f))
        assertEquals(0.625f, songSectionProgressOf(heard = heard, loopBar = 2, environments = listOf(0), sung = null, barFraction = 0.5f))
    }

    @Test
    fun `a section of several lone rows counts them as one`() {
        assertEquals(0.25f, progressOf(8, environments = listOf(1, 2)))
        assertEquals(0.75f, progressOf(10, environments = listOf(1, 2)))
    }

    @Test
    fun `the pill stays empty while another section plays`() {
        assertNull(progressOf(9, environments = listOf(0)))
        assertNull(progressOf(5, environments = listOf(0)))
        assertNull(progressOf(1, sung = 0))
    }

    @Test
    fun `a sung section counts the bars of the play heard and starts again when it is sung again`() {
        assertEquals(0.5f, progressOf(5, sung = 0))
        assertEquals(0.25f, progressOf(12, sung = 0))
        assertEquals(0.5f, progressOf(13, sung = 0))
    }

    @Test
    fun `a sung section drawn again for its recall fills only while its own play is heard`() {
        val progressOf = { loopBar: Int, occurrence: Int -> songSectionProgressOf(heard = heard, loopBar = loopBar, environments = emptyList(), sung = 0, occurrence = occurrence) }
        assertEquals(0.5f, progressOf(5, 0))
        assertNull(progressOf(5, 1))
        assertNull(progressOf(13, 0))
        assertEquals(0.5f, progressOf(13, 1))
    }

    @Test
    fun `the last bar of the song fills its section and nothing heard leaves every pill empty`() {
        assertEquals(1f, progressOf(heard.lastIndex, sung = 0))
        assertNull(progressOf(null, environments = listOf(0)))
        assertNull(songSectionProgressOf(heard = emptyList(), loopBar = 0, environments = listOf(0), sung = null))
    }
}
