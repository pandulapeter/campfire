/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.grid.BackingAddition
import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.ui.backing.BackingSource
import com.pandulapeter.campfire.presentation.ui.backing.backingLoopOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class AddedBackingTest {

    @Test
    fun `backing added to a part in another meter than the song counts its bars in the part’s`() {
        val text = "{title: Waltz chorus}\n{time: 4/4}\n{start_of_verse}\n[C]One two [G]three four\n{end_of_verse}\n\n" +
            "{time: 3/4}\n{start_of_chorus}\n[F]Round [C]and [G]round [Am]and [F]round\n{end_of_chorus}\n"
        fun chartedIn(beatsPerBar: Int) = (ChordProAddedBacking.withBackingAdded(text, 1, "Chorus", beatsPerBar) as BackingAddition.Written).text
        assertNotEquals(chartedIn(4), chartedIn(3))
        assertEquals(chartedIn(3), withBackingAdded(text, section = 1, label = "Chorus"))
    }

    @Test
    fun `new bars for a part in another meter than the song count its bars in the part’s and replace what it played`() {
        val text = "{title: Waltz chorus}\n{time: 4/4}\n{start_of_grid: Riff}\n| C | G |\n{end_of_grid}\n\n" +
            "{time: 3/4}\n{start_of_chorus}\n{x_campfire_over: Riff}\n[F]Round [C]and [G]round [Am]and [F]round\n{end_of_chorus}\n"
        fun chartedIn(beatsPerBar: Int) = (ChordProAddedBacking.withNewBars(text, 1, "Chorus", beatsPerBar) as BackingAddition.Written).text
        assertNotEquals(chartedIn(4), chartedIn(3))
        assertEquals(chartedIn(3), withNewBars(text, section = 1, label = "Chorus"))
    }

    @Test
    fun `new bars refused leave the text as it was`() {
        val text = "{start_of_verse}\nOnly words\n{end_of_verse}\n"
        assertEquals(text, withNewBars(text, section = 0, label = "Verse"))
    }

    @Test
    fun `House of the Rising Sun’s first verse given new bars plays its own chords at its place and the other verses play on as they did`() = runTest {
        val song = listOf(
            "{title: House of the Rising Sun}", "{key: Am}", "{tempo: 236}", "{time: 6/8}", "",
            "{start_of_grid: Verse}", "{x_campfire_hidden}",
            "| Am | C  | D  | F     |", "| Am | C  | E7 | E7    |", "| Am | C  | D  | F     |", "| Am | E7 | Am | Am E7 |",
            "{end_of_grid}", "",
            "{start_of_verse: Verse 1}", "{x_campfire_over: Verse}",
            "There [Am]is a [C]house in [D]New Or[F]leans", "You [Am]call the [C]Rising [E7]Sun",
            "It's [Am]been the [C]ruin of [D]many a poor [F]soul", "And [Am]me, oh [E7]God, I'm [Am]one", "{end_of_verse}", "",
            "{start_of_verse: Verse 2}", "{x_campfire_over: Verse}",
            "If I'd [Am]listened to [C]what mama [D]said[F]", "I'd [Am]be at [C]home to[E7]day",
            "Being [Am]so young and [C]foolish, [D]poor [F]girl", "I [Am]let a gambler [E7]lead me a[Am]stray", "{end_of_verse}",
        ).joinToString("\n")
        val written = withNewBars(song, section = 1, label = "Verse 1")
        val grids = ChordProGridSections.sectionsOf(written)
        assertEquals(listOf("Verse", "Verse 1"), grids.mapNotNull { it.label }.sorted())
        assertEquals(listOf("Verse 1", "Verse"), ChordProSungSections.sectionsOf(written).map { it.sungOver?.name })
        val chords = ChordProGrids.gridsOf(ChordProParser.parse(written)).first { it.label == "Verse 1" }.bars.map { bar -> bar.chords.map { it.name } }
        assertEquals(EXPECTED_BARS, chords, written)
        val loop = backingLoopOf(BackingSource(text = written), emptyMap(), referencePitch = 440)!!
        val newGrid = ChordProGrids.gridsOf(ChordProParser.parse(written)).indexOfFirst { it.label == "Verse 1" }
        val (first, second) = loop.spans.filter { it.sung != null }
        assertEquals(newGrid to chords.size, first.environment to first.bars)
        assertEquals(16, second.bars)
        assertNotEquals(newGrid, second.environment)
    }

    private companion object {
        /** Its chords a bar each, in the order they are sung, as the hand-written Verse grid has them but for its last bar. */
        val EXPECTED_BARS = listOf("Am", "C", "D", "F", "Am", "C", "E7", "E7", "Am", "C", "D", "F", "Am", "E7", "Am", "Am").map { listOf(it) }
    }
}
