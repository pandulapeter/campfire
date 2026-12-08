/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackingPreviewsTest {

    private val folk = BackingStyle(
        name = "Folk",
        tracks = listOf(
            BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false), BackingStep.Rest)))),
            BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold)))),
        ),
    )

    @Test
    fun `the chart is the draft’s header and grids without its style`() {
        val draft = BackingDraftText.of(bpm = 96, style = folk)
        val chart = chartPreviewOf(draft)
        assertEquals(
            "{key: G}\n{tempo: 96}\n{time: 4/4}\n\n{start_of_grid}\n${BackingDraftText.STARTING_GRID}\n{end_of_grid}",
            chart,
        )
        assertTrue(ChordProBacking.stylesIn(chart).isEmpty())
        assertEquals(null, ChordProBacking.styleNameOf(ChordProParser.parse(chart).metadata))
    }

    @Test
    fun `the chart keeps every section’s label`() {
        val draft = BackingDraftText.of(bpm = 120, style = folk) +
            "\n{start_of_grid: label=\"Chorus\"}\n| C . . . | G . . . |\n{end_of_grid}\n"
        val chart = chartPreviewOf(draft)
        assertTrue("{start_of_grid: label=\"Chorus\"}" in chart)
        assertFalse("x_campfire" in chart)
    }

    @Test
    fun `a draft with no style shows its chart as written`() {
        val draft = BackingDraftText.of(bpm = 120, style = null)
        assertEquals(draft.trim('\n'), chartPreviewOf(draft))
    }

    @Test
    fun `the groove is the style block alone`() {
        val groove = groovePreviewOf(BackingDraftText.of(bpm = 120, style = folk))
        assertEquals(ChordProBacking.linesOf(folk).joinToString("\n"), groove)
        assertEquals(listOf(folk.normalized()), ChordProBacking.stylesIn(groove))
        assertFalse("{tempo" in groove)
        assertFalse("grid" in groove)
    }

    @Test
    fun `a draft with no style has an empty groove`() = assertEquals("", groovePreviewOf(BackingDraftText.of(bpm = 120, style = null)))
}
