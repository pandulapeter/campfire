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

import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuiltInChartsTest {

    @Test
    fun `every progression reads as one section of its name in its key tempo and meter`() = runTest {
        val charts = BuiltInCharts.readAll()
        assertEquals(BuiltInCharts.ids, charts.map { it.fileName })
        charts.forEach { chart ->
            assertTrue(chart.title.isNotBlank(), chart.fileName)
            assertFalse("{title" in chart.chart, "${chart.fileName} would write its title into the draft.")
            assertEquals(1, chart.sectionCount, chart.fileName)
            assertEquals(chart.title, ChordProGridSections.sectionsOf(chart.chart).single().label, chart.fileName)
            assertEquals(1, chart.meters.size, chart.fileName)
            assertTrue(BackingDraftReading(chart.chart).namedKey in setOf("C", "Am"), chart.fileName)
            assertTrue(ChordProGridSections.sectionsOf(chart.chart).single().bars.all { bar -> bar.cells.flatten().isNotEmpty() }, chart.fileName)
        }
        val blues = charts.first { it.fileName == "twelve-bar-blues" }
        assertEquals(12, ChordProGridSections.sectionsOf(blues.chart).single().bars.size)
        assertEquals(100, blues.tempo)
        assertEquals(setOf(TimeSignature(3, 4)), charts.first { it.fileName == "waltz" }.meters)
    }

    @Test
    fun `a progression taken moves to the draft’s tonic keeping its mode`() = runTest {
        val charts = BuiltInCharts.readAll()
        val blues = chartSongInKeyOf(charts.first { it.fileName == "twelve-bar-blues" }, "G")
        assertEquals("G", BackingDraftReading(blues.chart).namedKey)
        assertEquals(listOf("G7", "C7", "D7"), chordsOf(blues).distinct())
        val minor = chartSongInKeyOf(charts.first { it.fileName == "minor-blues" }, "Bb")
        assertEquals("Bbm", BackingDraftReading(minor.chart).namedKey)
        assertEquals("Bbm7", chordsOf(minor).first())
        val minorFromMinor = chartSongInKeyOf(charts.first { it.fileName == "andalusian-cadence" }, "Em")
        assertEquals(listOf("Em", "D", "C", "B"), chordsOf(minorFromMinor))
    }

    @Test
    fun `a progression with a chord written in Latin moves it with the rest`() {
        val chart = chartSongOf(fileName = "latin", title = "Latin", artist = "", chart = "{key: C}\n{start_of_grid}\n| C . . . | Fa . . . | G . . . | Do . . . |\n{end_of_grid}\n")
        assertEquals(listOf("D", "G", "A", "D"), chordsOf(chartSongInKeyOf(chart, "D")).filter { it != "." })
    }

    @Test
    fun `a progression stays as written where the draft names no key`() = runTest {
        val blues = BuiltInCharts.readAll().first { it.fileName == "twelve-bar-blues" }
        assertEquals(blues.chart, chartSongInKeyOf(blues, null).chart)
        assertEquals(blues.chart, chartSongInKeyOf(blues, "C").chart)
    }

    @Test
    fun `a progression taken sets the draft’s tempo key and grid named after it`() = runTest {
        val blues = chartSongInKeyOf(BuiltInCharts.readAll().first { it.fileName == "twelve-bar-blues" }, "G")
        val taken = BackingDraftReading(BackingDraftText.withChart(BackingDraftText.of(bpm = 120, style = null), blues.chart))
        assertEquals(100, taken.tempo)
        assertEquals("G", taken.namedKey)
        val section = ChordProGridSections.sectionsOf(taken.text).single()
        assertEquals(12, section.bars.size)
        assertEquals(blues.title, section.label)
    }

    private fun chordsOf(chart: ChartSong) = ChordProGridSections.sectionsOf(chart.chart).single().bars.flatMap { it.cells }.flatten()
}
