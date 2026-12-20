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
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class ChordProBackingLengthTest {

    private fun lengthOf(vararg lines: String, selectors: List<String> = emptyList()): Duration? =
        ChordProBackingLength.of(ChordProParser.parse(lines.joinToString("\n", postfix = "\n")), selectors)

    /**
     * An intro of four bars (two repeated) at 120 in 4/4, a verse sung over a hidden grid of two, then an outro of two
     * bars of 3/4 at 60: 4 × 2 s + 2 × 2 s + 2 × 3 s.
     */
    private val song = arrayOf(
        "{title: Song}",
        "{tempo: 120}",
        "{time: 4/4}",
        "{start_of_grid: Verse}",
        "{x_campfire_hidden}",
        "| C | G |",
        "{end_of_grid}",
        "{start_of_grid: Intro}",
        "|: C | G :|",
        "{end_of_grid}",
        "{start_of_verse}",
        "{x_campfire_over: Verse}",
        "[C]Hello, [G]world",
        "{end_of_verse}",
        "{tempo: 60}",
        "{time: 3/4}",
        "{start_of_grid: Outro}",
        "| F | C |",
        "{end_of_grid}",
    )

    @Test
    fun `a song whose backing plays every section lasts as long as the backing once through`() {
        assertEquals(18.seconds, lengthOf(*song))
    }

    @Test
    fun `a section sung over a grid twice plays it twice`() {
        val twice = song.map { if (it == "{x_campfire_over: Verse}") "{x_campfire_over: label=\"Verse\" times=\"2\"}" else it }
        assertEquals(22.seconds, lengthOf(*twice.toTypedArray()))
    }

    @Test
    fun `a sung section with no bars under it leaves the song without a length`() {
        assertNull(lengthOf(*song, "{start_of_bridge}", "[Am]No backing here", "{end_of_bridge}"))
    }

    @Test
    fun `a section saying none leaves the song without a length`() {
        assertNull(lengthOf(*song.map { if (it == "{x_campfire_over: Verse}") "{x_campfire_over: none}" else it }.toTypedArray()))
    }

    @Test
    fun `a song of no section or no grid has no length`() {
        assertNull(lengthOf("{title: Song}", "{tempo: 120}"))
        assertNull(lengthOf("{title: Song}", "[C]Only words"))
    }

    @Test
    fun `a text has the length its song has wherever its words and tabs stand`() {
        val tab = "{start_of_tab: Riff}\ne|--0-2-3-5-|\nB|----------|\n{end_of_tab}"
        val lengths = listOf(
            tab,
            "{start_of_verse}\nWords\n$tab\n{end_of_verse}",
            "{start_of_verse}\nWords\n{end_of_tab}\n$tab\n{end_of_verse}",
            "{start_of_verse}\n{end_of_verse}\n$tab",
            "$tab\nWords",
            "$tab\n{start_of_verse}\nWords\n{end_of_verse}",
            "$tab\n{sov}\n{comment: Softly}\nWords\n{eov}",
            "Words",
        ).map { text -> ChordProBackingLength.of(text).also { assertEquals(lengthOf(text), it, text) } }

        assertEquals(listOf(true, true, true, true, true, false, false, false), lengths.map { it != null })
    }

    @Test
    fun `a chart of grids alone lasts as long as its bars`() {
        assertEquals(6.seconds, lengthOf("{tempo: 120}", "{time: 6/8}", "{start_of_grid}", "| C | G |", "{end_of_grid}"))
    }

    @Test
    fun `a song naming no tempo or meter plays at 120 in 4 4`() {
        assertEquals(4.seconds, lengthOf("{start_of_grid}", "| C | G |", "{end_of_grid}"))
    }

    @Test
    fun `a hidden grid no section sings over is no part of the song`() {
        assertEquals(4.seconds, lengthOf("{start_of_grid: Unused}", "{x_campfire_hidden}", "| C | G | C |", "{end_of_grid}", "{start_of_grid}", "| C | G |", "{end_of_grid}"))
    }

    @Test
    fun `a short bar of a chart counted to the beat lasts its beats`() {
        assertEquals(5.seconds, lengthOf("{start_of_grid}", "| C . . . | G . |", "| F . . . |", "{end_of_grid}"))
    }

    @Test
    fun `a tab the file plays counts its bars and one it leaves out leaves its section unplayed`() {
        val grid = arrayOf("{start_of_verse}", "{start_of_grid}", "| C | G |", "{end_of_grid}", "{end_of_verse}")
        val tab = arrayOf("{start_of_bridge}", "{start_of_tab}", "  C", "e|-0---|-1---|", "{end_of_tab}", "{end_of_bridge}")
        assertEquals(8.seconds, lengthOf(*grid, *tab))
        val leftOut = arrayOf("{start_of_bridge}", "{start_of_tab}", "{x_campfire_tab: play=\"false\"}", "e|-0---|-1---|", "{end_of_tab}", "{end_of_bridge}")
        assertNull(lengthOf(*grid, *leftOut))
    }

    @Test
    fun `a tab for another instrument is no part of its reader’s song`() {
        val grid = arrayOf("{start_of_verse}", "{start_of_grid}", "| C | G |", "{end_of_grid}", "{end_of_verse}")
        val tab = arrayOf("{start_of_bridge}", "{start_of_tab-ukulele}", "A|-0---|-1---|", "{end_of_tab}", "{end_of_bridge}")
        assertEquals(4.seconds, lengthOf(*grid, *tab, selectors = listOf("guitar")))
        assertEquals(8.seconds, lengthOf(*grid, *tab, selectors = listOf("ukulele")))
    }

    @Test
    fun `reading the length takes time in proportion to the song`() {
        fun songOf(verses: Int) = "{title: Song}\n{tempo: 100}\n{start_of_grid: Verse}\n{x_campfire_hidden}\n| C | G | Am | F |\n{end_of_grid}\n" +
            (0 until verses).joinToString("\n") { "{start_of_verse}\n[C]One [G]two [Am]three [F]four\n{end_of_verse}" }
        assertTakesTimeInProportion(wholeSize = 1_024, inputOf = ::songOf) { ChordProBackingLength.of(ChordProParser.parse(it)) }
    }

    @Test
    fun `a song with a tune its reader sees has no length wherever the tune stands`() {
        val grid = arrayOf("{start_of_grid: Verse}", "| G . . . | C . . . |", "{end_of_grid}")
        fun tune(start: String) = arrayOf("{$start}", "X:1", "M:4/4", "L:1/4", "K:G", "D|\"G\"GABc|d3|]", "{end_of_abc}")
        assertNull(lengthOf(*grid, *tune("start_of_abc")))
        assertNull(lengthOf(*grid, "{start_of_verse}", "{x_campfire_over: Verse}", "[G]One [C]two", *tune("start_of_abc"), "{end_of_verse}"))
        assertEquals(4.seconds, lengthOf(*grid, *tune("start_of_abc-ukulele"), selectors = listOf("guitar")))
    }
}
