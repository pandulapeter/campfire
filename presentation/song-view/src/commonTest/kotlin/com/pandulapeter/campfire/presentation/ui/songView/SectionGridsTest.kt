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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.wholeFoldableKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SectionGridsTest {

    private fun grid(environment: Int, label: String? = null, line: Int = 0) =
        ChordProLine.Grid(tokens = listOf(GridToken.Chord("G")), label = label, environment = environment, line = line)

    /** An intro of an unnamed grid of two lines and a riff, as a song plays its intro and then the riff its verses are sung over. */
    private val intro = listOf(grid(0), grid(0, line = 1), grid(1, label = "Riff"), grid(1, label = "Riff", line = 1))

    @Test
    fun `a section of two played grids heads each one numbered in its order`() {
        assertEquals(
            listOf(SectionGrid(environment = 0, label = null, number = 1), SectionGrid(environment = 1, label = "Riff", number = 2)),
            gridsHeadedOf(intro, intro.wholeFoldableKind()) { true },
        )
    }

    @Test
    fun `a section of one played grid is headed by its own heading alone`() {
        assertNull(gridsHeadedOf(intro, FoldableKind.GRID) { it == 1 })
        assertNull(gridsHeadedOf(intro.take(2), FoldableKind.GRID) { true })
    }

    @Test
    fun `a section of grids among lyrics heads its runs as it always has`() {
        val lines = intro + ChordProLine.Lyrics(text = "Words", chords = emptyList())
        assertNull(gridsHeadedOf(lines, lines.wholeFoldableKind()) { true })
    }

    @Test
    fun `two unnamed grids written one after the other are headed apart`() {
        val lines = listOf(grid(2), grid(3))
        assertEquals(listOf(2, 3), gridsHeadedOf(lines, lines.wholeFoldableKind()) { true }?.map { it.environment })
    }

    @Test
    fun `a blank label names its grid by its place`() {
        val lines = listOf(grid(0, label = " "), grid(1))
        assertEquals(listOf(null, null), gridsHeadedOf(lines, FoldableKind.GRID) { true }?.map { it.label })
    }
}
