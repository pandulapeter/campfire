/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.chordpro.tabs.RealTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A tab among a song's plays: at its place where its file says so, and of a group the one its reader is shown. */
class ChordProTabPlaysTest {

    @Test
    fun `a tab not played leaves the song its verses alone`() {
        val plays = playsOf(AMAZING_GRACE)
        assertEquals(listOf(Triple("grid", 0, 0), Triple("grid", 0, 1)), plays.named())
        assertEquals(listOf(4, 4), plays.map { it.bars.size })
    }

    @Test
    fun `a tab played opens the song with its six bars - its chords as the band hears them`() {
        val plays = playsOf(AMAZING_GRACE.replace("{start_of_tab: Picking pattern}\n", "{start_of_tab: Picking pattern}\n{x_campfire_tab: play=\"true\"}\n{x_campfire_style: folk}\n"))
        assertEquals(listOf(Triple("tab", 0, null), Triple("grid", 0, 0), Triple("grid", 0, 1)), plays.named())
        val tab = plays.first()
        assertEquals(listOf("G", "G7", "C", "Em", "D", "G"), tab.bars.map { bar -> bar.chords.single().name })
        assertEquals(6, (tab.source as PlayedTab).tab.bars.first().moments.size)
        assertEquals("folk", tab.styleName)
        assertEquals("80" to "3/4", tab.tempo to tab.source.time)
        assertEquals(null, tab.grid)
    }

    @Test
    fun `of a selector group only the version the reader is shown plays - and none without a reader`() {
        val text = RealTabs.HOUSE_OF_THE_RISING_SUN.replace("Picking pattern}\n", "Picking pattern}\n{x_campfire_tab: play=\"true\"}\n")
        assertEquals(listOf(Triple("tab", 0, null)), playsOf(text, listOf("guitar")).named())
        assertEquals(listOf(Triple("tab", 4, null)), playsOf(text, listOf("bass")).named())
        assertEquals(listOf(Triple("tab", 0, null)), playsOf(text, listOf("keyboard", "piano")).named())
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(text), player = null).isEmpty())
    }

    @Test
    fun `a grid and a tab of the same number are two plays - each named once`() {
        val text = "{start_of_grid: Intro}\n| C | G |\n{end_of_grid}\n\n{start_of_tab: Riff}\n{x_campfire_tab: play=\"true\"}\n" +
            "e|-0-0-0-0-|\n{end_of_tab}\n\n{start_of_tab}\n{x_campfire_tab: play=\"true\"}\ne|-1-1-1-1-|\n{end_of_tab}\n\n{x_campfire_over: Intro}\n[C]Words"
        val plays = playsOf(text)
        assertEquals(listOf(Triple("grid", 0, null), Triple("tab", 0, null), Triple("tab", 1, null), Triple("grid", 0, 0)), plays.named())
        assertEquals(plays.size, plays.named().distinct().size)
    }

    private fun List<SongPlay>.named() = map { play -> Triple(if (play.source is PlayedTab) "tab" else "grid", play.source.environment, play.sung) }

    private fun playsOf(text: String, selectors: List<String> = listOf("guitar")) = ChordProPlays.playsOf(ChordProParser.parse(text), player(selectors))

    private fun player(selectors: List<String>) = TabPlayer(
        selectors = selectors,
        tuning = null,
        hidesTabs = false,
        assumedTuning = { notes, selector ->
            TUNINGS.firstOrNull { it.instrument == selector && it.strings.size == notes.size } ?: TUNINGS.firstOrNull { it.strings.size == notes.size }
        },
        stringName = { it.toString() },
        notation = ChordNotation.STANDARD,
    )

    private companion object {
        val TUNINGS = listOf(
            TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)),
            TabTuning("bass", listOf(28, 33, 38, 43)),
            TabTuning("ukulele", listOf(67, 60, 64, 69)),
            TabTuning("mandolin", listOf(55, 62, 69, 76)),
            TabTuning("banjo", listOf(67, 50, 55, 59, 62)),
        )

        /** Amazing Grace's picking pattern, shown once, and its verses sung over a hidden grid they are bound to by label. */
        val AMAZING_GRACE = RealTabs.AMAZING_GRACE + """

{start_of_grid: Verse}
{x_campfire_hidden}
| G . . | G7 . . | C . . | G . . |
{end_of_grid}

{start_of_verse}
A[G]mazing [G7]grace, how [C]sweet the [G]sound
{end_of_verse}

{start_of_verse}
'Twas [G]grace that [G7]taught my [C]heart to [G]fear,
{end_of_verse}"""
    }
}
