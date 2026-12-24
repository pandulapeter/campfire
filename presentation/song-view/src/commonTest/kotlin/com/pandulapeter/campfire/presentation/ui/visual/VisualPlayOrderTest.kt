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

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VisualPlayOrderTest {

    @Test
    fun `a tab the backing plays at its place is lit while its bars are heard and dimmed once the loop is past them`() {
        val text = """
            {time: 6/8}
            {start_of_tab: Picking pattern}
            e|-------------|-------------|
            B|-------1-----|-------1-----|
            G|-----2---2---|-----0---0---|
            D|---2-------2-|---2-------2-|
            A|-0-----------|-3-----------|
            E|-------------|-------------|
            {end_of_tab}

            {start_of_grid: Intro}
            | Am | C |
            {end_of_grid}
        """.trimIndent()
        // The tab's two bars, then the Intro's two.
        val heard = List(2) { SongHeardBar(environment = 0, line = 0, bar = it, isTab = true) } + List(2) { SongHeardBar(environment = 0, line = 0, bar = it) }
        val (order, parts) = orderOf(text, heard)
        val tab = parts.first { it.songBlock.contents.isNotEmpty() && it !is SongPart.Grids }.block
        val intro = parts.single { it is SongPart.Grids }.block
        assertFalse(order.isSectionPlayed(tab, at = 0, sung = null), "The tab was dimmed at its first beat.")
        assertFalse(order.isSectionPlayed(tab, at = 1, sung = null), "The tab was dimmed while it was heard.")
        assertTrue(order.isSectionPlayed(tab, at = 2, sung = null))
        assertFalse(order.isSectionPlayed(intro, at = 2, sung = null))
    }

    @Test
    fun `a section of several tabs is dimmed only once the loop is past the last of them`() {
        val text = "{start_of_intro: Intro}\n{start_of_tab}\ne|-0-|\n{end_of_tab}\n\n{start_of_tab}\ne|-1-|\n{end_of_tab}\n{end_of_intro}\n\n" +
            "{start_of_grid: Verse}\n| Am | C |\n{end_of_grid}"
        val heard = List(2) { SongHeardBar(environment = it, line = 0, bar = 0, isTab = true) } + List(2) { SongHeardBar(environment = 0, line = 0, bar = it) }
        val (order, parts) = orderOf(text, heard)
        val intro = parts.single { it !is SongPart.Grids }.block
        assertFalse(order.isSectionPlayed(intro, at = 1, sung = null), "The intro was dimmed while its second tab was heard.")
        assertTrue(order.isSectionPlayed(intro, at = 2, sung = null))
    }

    @Test
    fun `a tune the backing plays at its place is lit while its bars are heard`() {
        val text = listOf(
            "{start_of_abc}", "X:1", "T:Theme", "M:4/4", "K:C", "C4|D4|]", "{end_of_abc}", "",
            "{start_of_grid: Intro}", "| Am | C |", "{end_of_grid}",
        ).joinToString("\n")
        val heard = List(2) { SongHeardBar(environment = 0, line = 0, bar = it, isTune = true) } + List(2) { SongHeardBar(environment = 0, line = 0, bar = it) }
        val (order, parts) = orderOf(text, heard)
        val tune = parts.first { it !is SongPart.Grids }.block
        assertFalse(order.isSectionPlayed(tune, at = 1, sung = null), "The tune was dimmed while it was heard.")
        assertTrue(order.isSectionPlayed(tune, at = 2, sung = null))
        assertEquals(2, parts.size)
    }

    /** The order the Visual pane dims [text] by while [heard] is played, as `rememberPlayOrder` builds it, and its parts. */
    private fun orderOf(text: String, heard: List<SongHeardBar>): Pair<SongPlayOrder, List<SongPart>> {
        val reading = BackingDraftReading(text)
        val lane = checkNotNull(chordLaneOf(text))
        val parts = songChartPartsOf(reading.blocks, lane, reading.lyricSections, reading.song, LABELS, emptyList(), reading.gridNames, reading.tuneNames)
        val drawnContents = visualDrawnContentsOf(text, parts.parts.map { it.songBlock }, title = "Song", selectors = null)
        val places = visualPlayedPlacesOf(parts.parts, lane, reading.song, parts.tuneNames, drawnContents)
        val order = SongPlayOrder(gridLineSections = places.gridLines, sungLineSections = places.sungLines, heard = heard, tabSections = places.tabs, tuneSections = places.tunes)
        return order to parts.parts
    }

    private companion object {
        val LABELS = DefaultSectionLabels(
            verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
            intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro",
        )
    }
}
