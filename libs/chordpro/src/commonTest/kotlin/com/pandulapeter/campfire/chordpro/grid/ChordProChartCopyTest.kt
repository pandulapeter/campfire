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
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProChartCopyTest {

    @Test
    fun `a song’s chart is its key and timing and its grids as written and nothing else`() {
        val song = listOf(
            "{title: Song}",
            "{key: Am}",
            "{tempo: 96}",
            "{time: 4/4}",
            "{x_campfire_style: Folk}",
            "{x_campfire_start_of_style: label=\"Folk\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_style}",
            "",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_hidden}",
            "| Am . . . | C . . . |",
            "{end_of_grid}",
            "",
            "{x_campfire_over: label=\"Intro\"}",
            "[Am]Words [C]here",
            "",
            "{time: 3/4}",
            "{start_of_grid: label=\"Waltz\"}", "{x_campfire_style: Folk}",
            "| F . . | G . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        val expected = listOf(
            "{key: Am}",
            "{tempo: 96}",
            "{time: 4/4}",
            "",
            "{start_of_grid: label=\"Intro\"}",
            "| Am . . . | C . . . |",
            "{end_of_grid}",
            "",
            "{time: 3/4}",
            "{start_of_grid: label=\"Waltz\"}",
            "| F . . | G . . |",
            "{end_of_grid}",
            "",
        ).joinToString("\n")
        assertEquals(expected, chartOf(song))
    }

    @Test
    fun `a chart is named in the standard notation whatever the lyrics left behind say of the song’s own`() {
        val grid = "{start_of_grid}\n| B | F |\n{end_of_grid}\n"
        assertEquals("{start_of_grid}\n| Bb | F |\n{end_of_grid}\n", chartOf("[H]Words\n\n$grid"))
        assertEquals(grid, chartOf("[C]Words\n\n$grid"))
    }

    @Test
    fun `a chart is the one of the song converted to the standard notation whatever its chords are written in`() {
        val grid = "{start_of_grid}\n| B . | F#m . |\n{end_of_grid}"
        val songs = listOf(
            "{key: G}\n[G]Words [*Chorus] [Refrain]\n$grid",
            "[H7]Words\n$grid",
            "[C]Words\n{start_of_grid}\n| h . | C |\n{end_of_grid}",
            "{key: H}\n[C]Words\n$grid",
            "{meta: key Sol}\n[C]Words\n$grid",
            "{key: Sol mayor}\n$grid",
            "{define: Lam base-fret 1 frets x 0 2 2 1 0}\n$grid",
            "[Lam]Words [Fa]more\n$grid",
            "[C]Words\n{start_of_grid}\n| Do . | Sol |\n{end_of_grid}",
            "[C♯]Words\n$grid",
            "{start_of_tab}\nH|--0--|\n{end_of_tab}\n$grid",
            "# [H] in a source comment\n$grid",
        )
        songs.forEach { song ->
            assertEquals(chartOf(ChordProNotation.convertText(song, ChordNotation.STANDARD, ChordNotation.STANDARD)), chartOf(song), song)
        }
    }

    @Test
    fun `a song with no grid has no chart and a grid left open is closed`() {
        assertNull(chartOf("{title: A}\n[G]Words\n"))
        assertEquals("{start_of_grid}\n| G |\n{end_of_grid}\n", chartOf("{start_of_grid}\n| G |\n"))
    }

    @Test
    fun `a chart opens in the tempo and the time signature its first grid is played in wherever the song writes them`() {
        val grid = "{start_of_grid}\n| G |\n{end_of_grid}"
        val timings = listOf("", "{tempo: 96}", "{time: 3/4}", "{tempo: 96}\n{time: 3/4}", "{meta: tempo 120}", "{tempo: fast}", "{time: C}", "{tempo: 140}\n{time: 6/8}")
        timings.forEach { header ->
            timings.forEach { before ->
                timings.forEach { after ->
                    val song = listOf("{title: Song}", header, "[C]Words", before, grid, after, "[G]More", grid).filter { it.isNotEmpty() }.joinToString("\n")
                    val parsed = ChordProParser.parse(song)
                    val timing = ChordProGrids.gridsOf(parsed).first()
                    val expected = listOfNotNull(timing.tempo?.let { "{tempo: $it}" }, timing.time?.let { "{time: $it}" })
                    assertEquals(expected, chartOf(song)!!.lines().takeWhile { it.startsWith("{tempo") || it.startsWith("{time") }, song)
                    assertEquals(chartOf(song), ChordProChartCopy.chartOf(song, parsed.metadata), song)
                }
            }
        }
    }

    @Test
    fun `a chart whose first grid holds no bar still opens in the song’s tempo`() {
        assertEquals("{tempo: 96}", chartOf("{tempo: 96}\n{start_of_grid}\nwords\n{end_of_grid}\n{start_of_grid}\n| G |\n{end_of_grid}")!!.lines().first())
    }

    @Test
    fun `a tempo between two grids the first of which is left open is copied with the second`() {
        val chart = chartOf("{tempo: 100}\n{start_of_grid: A}\n| A . | D . |\n{tempo: 80}\n{start_of_grid: B}\n| C . | G . |\n{end_of_grid}")!!
        assertEquals(listOf("100", "80"), ChordProSectionTimings.timingsOf(chart).map { it.tempo }, chart)
    }

    /** The chart of [song] as a walk of a library reads it: with the metadata of the song's summary. */
    private fun chartOf(song: String) = ChordProChartCopy.chartOf(song, ChordProParser.summarize(song).metadata)

    @Test
    fun `only a text naming a grid may hold one`() {
        assertTrue(ChordProChartCopy.mayHoldGrid("{SOG: Intro}\n| G |"))
        assertTrue(ChordProChartCopy.mayHoldGrid("{Start_Of_Grid}"))
        assertFalse(ChordProChartCopy.mayHoldGrid("{title: Soggy}\n[G]Words"))
        assertFalse(ChordProChartCopy.mayHoldGrid("{comment: start_of_grid}\nstart_of_grid"))
    }

    @Test
    fun `a grid whose name stands apart from its brace is copied too`() {
        listOf("{ sog}", "{\tStart_of_grid: Intro}", "{\\\n  start_of_grid}").forEach { start ->
            val song = "{title: A}\n$start\n| G |\n{end_of_grid}"
            assertTrue(ChordProChartCopy.mayHoldGrid(song), start)
            assertNotNull(chartOf(song), start)
        }
    }
}
