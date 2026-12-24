/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.workbench.visualGridBackingOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DrawnTabBackingTest {

    @Test
    fun `a section of several tabs is lit and filled through every one of them`() {
        val tab = "{start_of_tab}\n  G\ne|--0-----|--0-----|\n" + listOf("B", "G", "D", "A", "E").joinToString("") { "$it|--------|--------|\n" } + "{end_of_tab}\n"
        val text = "{start_of_intro: Intro}\n$tab\n$tab{end_of_intro}\n\n$tab"
        val grids = assertNotNull(songGridBackingOf(ChordProParser.parse(text), text, builtIns = emptyList(), tabs = READER))
        var bar = 0
        val backing = visualGridBackingOf(
            grids = grids,
            sungLines = { grids.sungLines },
            beat = { MetronomeBeat(beatIndex = 0, barIndex = 0, level = BeatLevel.NORMAL, isSubdivision = false, accompanimentBar = bar) },
            play = null,
            opener = null,
            tabAlone = { null },
            loop = { null },
        )
        val drawn = drawnTabBackingOf(backing, environments = listOf(0, 1))
        val intro = BackingPlace.Tabs(listOf(0, 1))

        val heard = List(6) { index ->
            bar = index
            drawn.heardTab()?.let { it.environment to it.bar } to backing.progressOf(intro, 1f)
        }

        assertEquals(listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1, null, null), heard.map { it.first })
        assertEquals(listOf(0.25f, 0.5f, 0.75f, 1f, null, null), heard.map { it.second })
        assertEquals(0, grids.firstBarOfTabs(intro.environments))
        assertNull(grids.firstBarOfTabs(listOf(3)))
    }

    private companion object {
        val READER = TabPlayer(
            selectors = emptyList(),
            tuning = null,
            hidesTabs = false,
            assumedTuning = { _, _ -> TabTuning(instrument = "guitar", strings = listOf(40, 45, 50, 55, 59, 64)) },
            stringName = { "" },
            notation = ChordNotation.STANDARD,
        )
    }
}
