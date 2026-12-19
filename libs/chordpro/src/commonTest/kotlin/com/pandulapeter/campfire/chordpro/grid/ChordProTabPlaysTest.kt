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

/** A tab among a song's plays: at its place unless its file leaves it out, and only where its selector holds for its reader. */
class ChordProTabPlaysTest {

    @Test
    fun `a tab its file leaves out leaves the song its verses alone`() {
        val plays = playsOf(AMAZING_GRACE.replace("{start_of_tab: Picking pattern}\n", "{start_of_tab: Picking pattern}\n{x_campfire_tab: play=\"false\"}\n"))
        assertEquals(listOf(Triple("grid", 0, 0), Triple("grid", 0, 1)), plays.named())
        assertEquals(listOf(4, 4), plays.map { it.bars.size })
    }

    @Test
    fun `a tab opens the song with its six bars by default - its chords as the band hears them`() {
        val plays = playsOf(AMAZING_GRACE.replace("{start_of_tab: Picking pattern}\n", "{start_of_tab: Picking pattern}\n{x_campfire_style: folk}\n"))
        assertEquals(listOf(Triple("tab", 0, null), Triple("grid", 0, 0), Triple("grid", 0, 1)), plays.named())
        val tab = plays.first()
        assertEquals(listOf("G", "G7", "C", "Em", "D", "G"), tab.bars.map { bar -> bar.chords.single().name })
        assertEquals(6, (tab.source as PlayedTab).tab.bars.first().moments.size)
        assertEquals("folk", tab.styleName)
        assertEquals("80" to "3/4", tab.tempo to tab.source.time)
        assertEquals(null, tab.grid)
        val saidTrue = AMAZING_GRACE.replace("{start_of_tab: Picking pattern}\n", "{start_of_tab: Picking pattern}\n{x_campfire_tab: play=\"true\"}\n{x_campfire_style: folk}\n")
        assertEquals(plays.named(), playsOf(saidTrue).named())
    }

    @Test
    fun `only a tab written for the reader plays - and none without a reader`() {
        val text = RealTabs.HOUSE_OF_THE_RISING_SUN
        assertEquals(listOf(Triple("tab", 0, null)), playsOf(text, listOf("guitar")).named())
        assertEquals(listOf(Triple("tab", 4, null)), playsOf(text, listOf("bass")).named())
        assertEquals(emptyList(), playsOf(text, listOf("keyboard", "piano")).named())
        assertTrue(ChordProPlays.playsOf(ChordProParser.parse(text), player = null).isEmpty())
    }

    @Test
    fun `House of the Rising Sun plays its picking pattern once - then the intro - then the verses sung over the hidden grid`() {
        val plays = playsOf(HOUSE_OF_THE_RISING_SUN, listOf("guitar"))
        assertEquals(listOf(Triple("tab", 0, null), Triple("grid", 0, null), Triple("grid", 1, 0), Triple("grid", 1, 1)), plays.named())
        assertEquals(listOf(5, 4, 4, 4), plays.map { it.bars.size })
        assertEquals(listOf(Triple("tab", 1, null), Triple("grid", 0, null), Triple("grid", 1, 0), Triple("grid", 1, 1)), playsOf(HOUSE_OF_THE_RISING_SUN, listOf("ukulele")).named())
    }

    @Test
    fun `a song whose only tab is another instrument’s plays its grids alone - and sings a section over that tab as over nothing`() {
        val text = "{start_of_tab-ukulele: Riff}\nA|-0-0-0-0-|\nE|---------|\nC|---------|\nG|---------|\n{end_of_tab}\n\n" +
            "{start_of_grid: Intro}\n| C | G |\n{end_of_grid}\n\n{start_of_verse}\n{x_campfire_over: Riff}\n[C]Words\n{end_of_verse}"
        assertEquals(listOf(Triple("grid", 0, null)), playsOf(text, listOf("guitar")).named())
        assertEquals(listOf(Triple("tab", 0, null), Triple("grid", 0, null), Triple("tab", 0, 0)), playsOf(text, listOf("ukulele")).named())
    }

    @Test
    fun `a tab nested in a section plays at its place and goes on into the next section`() {
        val text = "{start_of_intro}\n{start_of_tab-guitar}\n  D5\n$STAFF\n\n  G5\n$STAFF\n{end_of_tab}\n{end_of_intro}\n\n" +
            "{start_of_grid: Verse}\n{x_campfire_hidden}\n| Dm | C |\n{end_of_grid}\n\n{start_of_verse}\n{x_campfire_over: Verse}\n[Dm]Your cruel [C]device\n{end_of_verse}"
        val plays = playsOf(text)
        assertEquals(listOf(Triple("tab", 0, null), Triple("grid", 0, 0)), plays.named())
        assertEquals(listOf("D5", "G5"), plays.first().bars.map { bar -> bar.chords.single().name })
    }

    @Test
    fun `a tab that would sound nothing takes no time in the song’s order`() {
        val sketch = "{start_of_tab}\nAm  C\nsome words\n{end_of_tab}\n\n{start_of_tab}\n|-0-0-0-0-|\n|---------|\n|---------|\n{end_of_tab}\n\n" +
            "{start_of_grid}\n| C | G |\n{end_of_grid}"
        assertEquals(listOf(Triple("grid", 0, null)), playsOf(sketch).named())
    }

    @Test
    fun `a grid and a tab of the same number are two plays - each named once`() {
        val text = "{start_of_grid: Intro}\n| C | G |\n{end_of_grid}\n\n{start_of_tab: Riff}\n$STAFF\n{end_of_tab}\n\n" +
            "{start_of_tab}\n$STAFF\n{end_of_tab}\n\n{x_campfire_over: Intro}\n[C]Words"
        val plays = playsOf(text)
        assertEquals(listOf(Triple("grid", 0, null), Triple("tab", 0, null), Triple("tab", 1, null), Triple("grid", 0, 0)), plays.named())
        assertEquals(plays.size, plays.named().distinct().size)
    }

    @Test
    fun `a riff written above a sung section’s words plays before them`() {
        val text = "{start_of_grid: Intro}\n{x_campfire_hidden}\n| C | G |\n{end_of_grid}\n\n" +
            "{start_of_verse}\n{x_campfire_over: Intro}\n{start_of_tab: Riff}\n$STAFF\n{end_of_tab}\n[C]Words\n{end_of_verse}"
        assertEquals(listOf(Triple("tab", 0, null), Triple("grid", 0, 0)), playsOf(text).named())
        assertEquals(listOf(0, null), playsOf(text).map { it.opens })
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
        /** A bar of four notes on the open top string of a six-string staff, which says the guitar. */
        const val STAFF = "e|-0-0-0-0-|\nB|---------|\nG|---------|\nD|---------|\nA|---------|\nE|---------|"

        /**
         * The shape of a House of the Rising Sun as a player writes it: its picking pattern for five instruments, naming
         * no style, before an intro holding a grid, then verses sung over a hidden grid.
         */
        val HOUSE_OF_THE_RISING_SUN = RealTabs.HOUSE_OF_THE_RISING_SUN + """

{start_of_intro: Intro}
{start_of_grid}
| Am . | C . | D . | F . |
{end_of_grid}
{end_of_intro}

{start_of_grid: Verse}
{x_campfire_hidden}
| Am . | C . | D . | F . |
{end_of_grid}

{start_of_verse}
{x_campfire_over: Verse}
There [Am]is a [C]house in [D]New Or[F]leans
{end_of_verse}

{start_of_verse}
{x_campfire_over: Verse}
It's [Am]been the [C]ruin of [D]many a poor [F]boy
{end_of_verse}"""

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
