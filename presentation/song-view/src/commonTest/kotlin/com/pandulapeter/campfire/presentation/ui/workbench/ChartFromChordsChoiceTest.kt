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

import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.workbench.ChartFromChordsChoice.ChordPlace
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
        val chart = ChartFromChordsChoice(beatsPerBar = 4).withBeatsPerChord(4).chartOf(sections) { listOf("Verse", "Chorus")[it] }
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
        val stepped = ChartFromChordsChoice(beatsPerBar = 4).withBeatsPerChord(4).withStepped(ChordPlace(0, 1, 0), 2).withSection(1, isIncluded = false)
        assertEquals(
            listOf(NewGridSection("Verse", listOf(bar("G"), bar("C"), bar("C"), bar("C"), bar("C")), rows = listOf(2, 3))),
            stepped.chartOf(sections) { null }.map { it.copy(label = "Verse") },
        )
        assertEquals(16, stepped.withBeatsPerChord(16).beatsOf(ChordPlace(0, 1, 0)))
        assertEquals(32, stepped.withStepped(ChordPlace(0, 0, 0), 99).beatsOf(ChordPlace(0, 0, 0)))
        assertEquals(2, stepped.withSection(1, isIncluded = true).chartOf(sections) { null }.size)
    }

    @Test
    fun `a hidden chart is a grid per chord sequence charted from its first section and sung over by each of them`() {
        val repeated = sections + SungSection(SectionType.Verse, null, isRecall = false, lines = listOf(listOf("G"), listOf("C", "C")))
        val choice = ChartFromChordsChoice(beatsPerBar = 4).withBeatsPerChord(4)
        assertEquals(listOf(listOf(0, 2), listOf(1)), choice.sequencesOf(repeated))
        assertEquals(mapOf(2 to 0), choice.sharedWithOf(repeated))
        val chart = choice.hiddenChartOf(repeated) { listOf("Verse", "Chorus", "Verse 2")[it] }
        assertEquals(listOf("Verse", "Chorus"), chart.map { it.first.label })
        assertEquals(listOf(listOf(0, 2), listOf(1)), chart.map { it.second })
        assertEquals(listOf(listOf(1), listOf(2)), choice.withSection(0, isIncluded = false).sequencesOf(repeated))
    }

    @Test
    fun `a chord steps through each beat short of a bar before the whole bars and two chords of half a bar share one`() {
        val choice = ChartFromChordsChoice(beatsPerBar = 4).withBeatsPerChord(2)
        assertEquals(listOf(NewGridSection("Verse", listOf(listOf(listOf("G"), listOf("C")), bar("C")), rows = listOf(1, 1))), choice.chartOf(sections.take(1)) { "Verse" })
        val place = ChordPlace(0, 0, 0)
        assertEquals(listOf(3, 4, 8), (1..3).map { choice.withStepped(place, it).beatsOf(place) })
        assertEquals(1, choice.withStepped(place, -5).beatsOf(place))
        assertEquals(false, choice.withStepped(place, -1).canShorten(place))
    }

    @Test
    fun `the starting lengths offer a beat and half a bar where the meter has them`() {
        fun choicesOf(beats: Int, unit: Int) =
            ChartFromChordsChoice(ChartFromChordsChoice.beatsPerBarOf(TimeSignature(beats, unit))).let { choice ->
                choice.beatsPerChordChoices.map { chordLengthTextOf(it, choice.beatsPerBar) }
            }
        assertEquals(listOf("¼", "½", "1", "2", "4"), choicesOf(4, 4))
        assertEquals(listOf("1⁄3", "1", "2", "4"), choicesOf(3, 4))
        assertEquals(listOf("½", "1", "2", "4"), choicesOf(6, 8))
        assertEquals(listOf("¼", "½", "1", "2", "4"), choicesOf(12, 8))
        assertEquals(listOf("1", "2", "4"), choicesOf(1, 4))
        assertEquals("¾", chordLengthTextOf(3, 4))
        assertEquals("2⁄3", chordLengthTextOf(2, 3))
    }
}
