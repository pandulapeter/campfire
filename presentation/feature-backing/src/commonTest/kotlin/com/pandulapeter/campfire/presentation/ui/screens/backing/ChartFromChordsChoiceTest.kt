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

import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.presentation.ui.screens.backing.ChartFromChordsChoice.ChordPlace
import kotlin.test.Test
import kotlin.test.assertEquals

class ChartFromChordsChoiceTest {

    private val sections = listOf(
        SungSection(SectionType.Verse, "Verse", isRecall = false, lines = listOf(listOf("G", "C"), listOf("C"))),
        SungSection(SectionType.Chorus, null, isRecall = false, lines = listOf(listOf("D"))),
    )

    private fun bar(chord: String) = listOf(listOf(chord))

    @Test
    fun `every chord lasts the bars per chord with a row per line`() {
        val chart = ChartFromChordsChoice().withBarsPerChord(1).chartOf(sections) { listOf("Verse", "Chorus")[it] }
        assertEquals(
            listOf(
                NewGridSection("Verse", listOf(bar("G"), bar("C"), bar("C")), rows = listOf(2, 1)),
                NewGridSection("Chorus", listOf(bar("D")), rows = listOf(1)),
            ),
            chart,
        )
    }

    @Test
    fun `a stepped chord keeps its bars until the bars per chord changes and a section left out is not written`() {
        val stepped = ChartFromChordsChoice().withBarsPerChord(1).withBars(ChordPlace(0, 1, 0), 3).withSection(1, isIncluded = false)
        assertEquals(
            listOf(NewGridSection("Verse", listOf(bar("G"), bar("C"), bar("C"), bar("C"), bar("C")), rows = listOf(2, 3))),
            stepped.chartOf(sections) { null }.map { it.copy(label = "Verse") },
        )
        assertEquals(4, stepped.withBarsPerChord(4).barsOf(ChordPlace(0, 1, 0)))
        assertEquals(ChartFromChordsChoice.BAR_RANGE.last, stepped.withBars(ChordPlace(0, 0, 0), 99).barsOf(ChordPlace(0, 0, 0)))
        assertEquals(2, stepped.withSection(1, isIncluded = true).chartOf(sections) { null }.size)
    }

    @Test
    fun `a hidden chart is a grid per chord sequence charted from its first section and sung over by each of them`() {
        val repeated = sections + SungSection(SectionType.Verse, null, isRecall = false, lines = listOf(listOf("G"), listOf("C", "C")))
        val choice = ChartFromChordsChoice().withBarsPerChord(1)
        assertEquals(listOf(listOf(0, 2), listOf(1)), choice.sequencesOf(repeated))
        assertEquals(mapOf(2 to 0), choice.sharedWithOf(repeated))
        val chart = choice.hiddenChartOf(repeated) { listOf("Verse", "Chorus", "Verse 2")[it] }
        assertEquals(listOf("Verse", "Chorus"), chart.map { it.first.label })
        assertEquals(listOf(listOf(0, 2), listOf(1)), chart.map { it.second })
        assertEquals(listOf(listOf(1), listOf(2)), choice.withSection(0, isIncluded = false).sequencesOf(repeated))
    }
}
