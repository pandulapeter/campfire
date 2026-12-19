/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordLaneTest {

    private val draft = BackingDraftText.of(bpm = 120, style = null)

    private fun gridOf(vararg lines: String) = "{start_of_grid}\n${lines.joinToString("\n")}\n{end_of_grid}\n"

    private fun cellsOf(text: String) = chordLaneOf(text)!!.bars.map { it.cells }

    @Test
    fun `the lane of the starting draft is its four bars as written`() {
        assertEquals(listOf(listOf("G"), emptyList(), emptyList(), emptyList()), cellsOf(draft).first())
        assertEquals(listOf("G", "C", "D", "G"), cellsOf(draft).map { it.first().single() })
    }

    @Test
    fun `the bar lit is the bar heard as the loop comes round the grid`() {
        val lane = chordLaneOf(draft)!!
        assertEquals(listOf(0, 1, 2, 3, 0, 1), (0..5).map { lane.litBarOf(it) })
    }

    @Test
    fun `a repeated line lights its written bars on every pass`() {
        val lane = chordLaneOf(gridOf("|: C . | G . :|", "| F . |"))!!
        assertEquals(listOf(0, 1, 0, 1, 2), (0..4).map { lane.litBarOf(it) })
    }

    @Test
    fun `a bar a sign plays again lights the sign’s bar`() {
        val lane = chordLaneOf(gridOf("| C . | % | G . |"))!!
        assertEquals(listOf(0, 1, 2), (0..2).map { lane.litBarOf(it) })
        assertEquals(listOf("%"), laneBarTextsOf(lane.bars[1], ChordNotation.STANDARD))
    }

    @Test
    fun `a grid where nothing sounds is still a lane`() {
        val lane = chordLaneOf(gridOf("| . . | . . |"))!!
        assertEquals(2, lane.bars.size)
        assertEquals(0, lane.litBarOf(0))
    }

    @Test
    fun `a silent intro lights its bars before the verse’s`() {
        val lane = chordLaneOf(gridOf("| . . | . . |") + gridOf("| C . | G . |"))!!
        assertEquals(listOf(0, 1, 2), (0..2).map { lane.litBarOf(it) })
        assertEquals(listOf(0, 0, 1), (0..2).map { lane.sectionOf(lane.litBarOf(it)!!) })
    }

    @Test
    fun `a section sung over a grid lights nothing on the lane while it is heard`() {
        val text = "{start_of_grid: Intro}\n| C . | G . |\n{end_of_grid}\n\n{x_campfire_over: Intro}\n[C]Words\n"
        val lane = chordLaneOf(text)!!
        assertEquals(listOf(0, 1, null, null, 0), (0..4).map { lane.litBarOf(it) })
        assertEquals(null, lane.litPassOf(2))
    }

    @Test
    fun `a hidden grid lights its bars fills and is played while a section sung over it is heard`() {
        val text = "{start_of_grid: Verse}\n{x_campfire_hidden}\n| C . | G . |\n{end_of_grid}\n\n" +
            "{x_campfire_over: Verse}\n[C]Words\n\n{x_campfire_over: Verse}\n[C]More words\n"
        val lane = chordLaneOf(text)!!
        assertEquals(listOf(0, 1, 0, 1), (0..3).map { lane.litBarOf(it) })
        assertEquals(listOf(0.25f, 0.5f, 0.75f, 1f), (0..3).map { lane.progressOf(0, it) })
        // Its first bar is played for the last time once the second section has played over it.
        assertEquals(listOf(false, false, false, true), (0..3).map { lane.isBarPlayed(0, it) })
    }

    @Test
    fun `the page follows a grid only where its bars are heard at their own place and never under a part played over it`() {
        val text = "{start_of_grid: Intro}\n| C . | G . |\n{end_of_grid}\n\n{start_of_grid: Verse}\n{x_campfire_hidden}\n| D . |\n{end_of_grid}\n\n" +
            "{x_campfire_over: Intro}\n[C]Words\n\n{x_campfire_over: Verse}\n[D]More words\n"
        val lane = chordLaneOf(text)!!
        // The intro at its place, the first part over the intro's bars, then the second over the hidden verse's, lit there.
        assertEquals(listOf(0, 1, null, null, 2), (0..4).map { lane.litBarOf(it) })
        assertEquals(listOf(true, true, false, false, false), (0..4).map { lane.isFollowedAt(it) })
    }

    /** A grid of a strum row alone, which has no written bar, so the lane leaves it out. */
    private val strumOnly = "{start_of_grid}\n|S d u d u |\n{end_of_grid}"

    /** An Intro, a grid the lane does not show, and a Verse: the Verse is the lane's second section but the third grid. */
    private val hiddenGridChart = chartOf("Intro" to "| A |") + "\n" + strumOnly + "\n" + chartOf("Verse" to "| D |")

    @Test
    fun `a section moves past a grid the lane does not show`() {
        val text = hiddenGridChart
        val lane = chordLaneOf(text)!!
        listOf(lane.withSectionMoved(text, 0, 1), lane.withSectionMoved(text, 1, -1)).forEach { moved ->
            assertEquals(listOf("Verse", "Intro"), chordLaneOf(moved)!!.sections.map { it.label })
            assertEquals(1, moved.split(strumOnly).size - 1)
        }
    }

    @Test
    fun `a section past a grid the lane does not show is the one duplicated`() {
        val duplicated = chordLaneOf(hiddenGridChart)!!.withSectionDuplicated(hiddenGridChart, 1)
        assertEquals(
            chartOf("Intro" to "| A |") + "\n" + strumOnly + "\n" + chartOf("Verse" to "| D |") + "\n" + chartOf("Verse" to "| D |"),
            duplicated,
        )
    }

    @Test
    fun `a section past a grid the lane does not show is the one repeated`() {
        val repeated = chordLaneOf(hiddenGridChart)!!.withPasses(hiddenGridChart, 1, 2)
        assertEquals(chartOf("Intro" to "| A |") + "\n" + strumOnly + "\n" + chartOf("Verse" to "|: D :|"), repeated)
    }

    @Test
    fun `a section past a grid the lane does not show is the one renamed`() {
        val renamed = chordLaneOf(hiddenGridChart)!!.withLabel(hiddenGridChart, 1, "Chorus")
        assertEquals(chartOf("Intro" to "| A |") + "\n" + strumOnly + "\n" + chartOf("Chorus" to "| D |"), renamed)
    }

    @Test
    fun `a text with no grid has no lane`() {
        assertNull(chordLaneOf("{title: Nothing}\nWords only\n"))
    }

    @Test
    fun `a bar picked for writes its cells into the draft and keeps every other line`() {
        val lane = chordLaneOf(draft)!!
        val edited = lane.withBar(draft, 1, listOf(listOf("Am"), listOf("F", "G")))
        assertEquals(listOf(listOf("Am"), listOf("F", "G")), cellsOf(edited)[1])
        assertEquals(draft.lines().filterNot { "|" in it }, edited.lines().filterNot { "|" in it })
    }

    @Test
    fun `a repeated bar is a copy of it after it`() {
        val edited = chordLaneOf(draft)!!.withBarRepeated(draft, 1)
        assertEquals(5, cellsOf(edited).size)
        assertEquals(cellsOf(draft)[1], cellsOf(edited)[2])
    }

    @Test
    fun `an added bar comes after the last and holds the chord the lane ends on`() {
        val edited = chordLaneOf(draft)!!.withBarAdded(draft)
        assertEquals(listOf(listOf("G")), cellsOf(edited).last().take(1))
        assertEquals(5, cellsOf(edited).size)
    }

    @Test
    fun `a removed bar is gone but the last one stays`() {
        val oneBar = gridOf("| C . . . |")
        assertEquals(3, cellsOf(chordLaneOf(draft)!!.withBarRemoved(draft, 0)).size)
        assertEquals(oneBar, chordLaneOf(oneBar)!!.withBarRemoved(oneBar, 0))
    }

    @Test
    fun `a chord in the lane is drawn in the reader’s notation`() {
        assertEquals("B♭m~E", laneCellTextOf(listOf("Bbm", "E"), ChordNotation.STANDARD))
        assertEquals("H7", laneCellTextOf(listOf("B7"), ChordNotation.GERMAN))
        assertEquals(HOLD_MARK, laneCellTextOf(emptyList(), ChordNotation.STANDARD))
    }

    @Test
    fun `a chord’s label by itself reads left to right in any interface`() {
        assertEquals("\u2066E♭m7\u2069", chordLabelOf("Ebm7", ChordNotation.STANDARD))
    }

    @Test
    fun `a key moved keeps every cell and half and hold and sign of the lane`() {
        val text = "{key: C}\n" + gridOf("|: C~G . Am7 Fsus4 | Bbmaj7 . . Ebm~Abm :| % | C#dim7~F#m7b5 . |")
        val shapeOf = { moved: String -> chordLaneOf(moved)!!.bars.map { bar -> bar.cells.map { it.size } to bar.written.repeatedBars } }
        (-11..11).forEach { semitones ->
            assertEquals(shapeOf(text), shapeOf(BackingDraftText.withKeyMoved(text, semitones)), "Moved by $semitones")
        }
    }

    private fun chartOf(vararg sections: Pair<String, String>) = sections.joinToString("\n") { (label, row) ->
        "{start_of_grid: label=\"$label\"}\n$row\n{end_of_grid}"
    } + "\n"

    @Test
    fun `the lane is every section’s bars one after another lit as each is heard`() {
        val lane = chordLaneOf(chartOf("Verse" to "| C . | G . |", "Chorus" to "| F . |"))!!
        assertEquals(listOf("Verse", "Chorus"), lane.sections.map { it.label })
        assertEquals(listOf(0, 0, 1), lane.bars.indices.map { lane.sectionOf(it) })
        assertEquals(listOf(0, 1, 2, 0), (0..3).map { lane.litBarOf(it) })
    }

    @Test
    fun `a repeated section counts the pass heard and one played once counts none`() {
        val lane = chordLaneOf(chartOf("Verse" to "|: C . | G . :| x3", "Chorus" to "| F . |"))!!
        assertEquals(listOf(0, 1, 0, 1, 0, 1, 2), (0..6).map { lane.litBarOf(it) })
        assertEquals(listOf(1, 1, 2, 2, 3, 3, null), (0..6).map { lane.litPassOf(it) })
    }

    @Test
    fun `what the loop has played is played until it comes round again`() {
        val lane = chordLaneOf(chartOf("Verse" to "| C . | G . |", "Chorus" to "| F . |"))!!
        assertEquals(listOf(false, true, true, false), (0..3).map { lane.isBarPlayed(0, it) })
        assertEquals(listOf(false, false, true, false), (0..3).map { lane.isSectionPlayed(0, it) })
        assertEquals(listOf(false, false, false, false), (0..3).map { lane.isSectionPlayed(1, it) })
    }

    @Test
    fun `a bar a later pass plays again is not played until its last pass`() {
        val lane = chordLaneOf(chartOf("Verse" to "|: C . | G . :| x3", "Chorus" to "| F . |"))!!
        assertEquals(listOf(false, false, false, false, false, true, true), (0..6).map { lane.isBarPlayed(0, it) })
        assertEquals(listOf(false, false, false, false, false, false, true), (0..6).map { lane.isSectionPlayed(0, it) })
    }

    @Test
    fun `a section’s progress counts its bars heard over every pass and is none while another plays`() {
        val lane = chordLaneOf(chartOf("Verse" to "|: C . | G . :| x3", "Chorus" to "| F . |"))!!
        assertEquals(listOf(1, 2, 3, 4, 5, 6).map { it / 6f } + null, (0..6).map { lane.progressOf(0, it) })
        assertEquals(listOf(null, 1f), listOf(0, 6).map { lane.progressOf(1, it) })
    }

    @Test
    fun `a section’s progress moves through the bar heard by how much of it is filled`() {
        val lane = chordLaneOf(chartOf("Verse" to "| C . | G . |", "Chorus" to "| F . |"))!!
        assertEquals(listOf(0f, 0.25f, 0.5f), listOf(0f, 0.5f, 1f).map { lane.progressOf(0, 0, barFraction = it) })
        assertEquals(listOf(0.5f, 0.75f, 1f), listOf(0f, 0.5f, 1f).map { lane.progressOf(0, 1, barFraction = it) })
        assertEquals(null, lane.progressOf(1, 0, barFraction = 0.5f))
    }

    @Test
    fun `a bar is added to its own section and a section added holds the chord the lane ends on`() {
        val text = chartOf("Verse" to "| C . | G . |", "Chorus" to "| F . |")
        val lane = chordLaneOf(text)!!
        assertEquals(listOf(3, 1), chordLaneOf(lane.withBarAdded(text, 0))!!.sections.map { it.bars.size })
        val added = chordLaneOf(lane.withSectionAdded(text, at = 2, label = "Bridge"))!!
        assertEquals(listOf("Verse", "Chorus", "Bridge"), added.sections.map { it.label })
        assertEquals(List(4) { listOf(listOf("F")) }, added.sections.last().bars.map { it.cells })
    }

    @Test
    fun `a section added between two holds the chord sounding there and one added first the chord the lane opens on`() {
        val text = chartOf("Verse" to "| C . | G . |", "Chorus" to "| F . |")
        val lane = chordLaneOf(text)!!
        val between = chordLaneOf(lane.withSectionAdded(text, at = 1, label = "Bridge"))!!
        assertEquals(listOf("Verse", "Bridge", "Chorus"), between.sections.map { it.label })
        assertEquals(List(4) { listOf(listOf("G")) }, between.sections[1].bars.map { it.cells })
        val first = chordLaneOf(lane.withSectionAdded(text, at = 0, label = "Intro"))!!
        assertEquals(listOf("Intro", "Verse", "Chorus"), first.sections.map { it.label })
        assertEquals(List(4) { listOf(listOf("C")) }, first.sections[0].bars.map { it.cells })
    }

    @Test
    fun `removing the last bar of a section removes the section but never the lane’s last`() {
        val text = chartOf("Verse" to "| C . | G . |", "Chorus" to "| F . |")
        val lane = chordLaneOf(text)!!
        assertEquals(listOf("Verse"), chordLaneOf(lane.withBarRemoved(text, 2))!!.sections.map { it.label })
        val single = chartOf("Verse" to "| C . |")
        assertEquals(single, chordLaneOf(single)!!.withBarRemoved(single, 0))
    }

    @Test
    fun `a section moved into a meter its style is not of plays the song’s style again`() {
        val waltz = "{x_campfire_start_of_style: label=\"Waltz\" time=\"3/4\"}\n{x_campfire_track: kick: x . .}\n"
        val text = waltz + "{start_of_grid: label=\"Verse\"}\n| C . |\n{end_of_grid}\n" +
            "{time: 3/4}\n{start_of_grid: label=\"Chorus\"}\n{x_campfire_style: Waltz}\n| F . . |\n{end_of_grid}\n"
        val lane = chordLaneOf(text)!!
        val common = lane.withTimeSignature(text, 1, TimeSignature.COMMON_TIME) { null }
        assertNull(chordLaneOf(common)!!.sections[1].styleName)
        val sixEight = lane.withTimeSignature(text, 1, TimeSignature(6, 8)) { null }
        assertNull(chordLaneOf(sixEight)!!.sections[1].styleName)
    }

    @Test
    fun `a section’s style of the new meter or one that names nothing stays with it`() {
        val text = "{start_of_grid: label=\"Verse\"}\n| C . |\n{end_of_grid}\n" +
            "{start_of_grid: label=\"Chorus\"}\n{x_campfire_style: waltz}\n| F . |\n{end_of_grid}\n"
        val lane = chordLaneOf(text)!!
        val builtIn = BackingStyle(name = "Waltz", tracks = emptyList(), beats = 3, unit = 4)
        assertEquals("waltz", chordLaneOf(lane.withTimeSignature(text, 1, TimeSignature(3, 4)) { builtIn.takeIf { _ -> it == "waltz" } })!!.sections[1].styleName)
        assertEquals("waltz", chordLaneOf(lane.withTimeSignature(text, 1, TimeSignature(6, 8)) { null })!!.sections[1].styleName)
        assertNull(chordLaneOf(lane.withTimeSignature(text, 1, TimeSignature(6, 8)) { builtIn })!!.sections[1].styleName)
    }

    @Test
    fun `a tab played between two grids is heard in their order and lights none of the lane’s bars`() {
        val tab = "{start_of_tab: Riff}\n" +
            (listOf("e|-0-0-0-0-|") + listOf("B", "G", "D", "A", "E").map { "$it|---------|" }).joinToString("\n") + "\n{end_of_tab}\n"
        val text = chartOf("Verse" to "| C . |") + tab + chartOf("Chorus" to "| F . |")
        val lane = chordLaneOf(BackingDraftReading(text), tabs = GUITAR)!!
        assertEquals(listOf(0, null, 1), (0..2).map(lane::litBarOf))
        // Without the reader the loop plays no tab, and the lane hears the grids alone.
        assertEquals(listOf(0, 1), (0..1).map(chordLaneOf(text)!!::litBarOf))
    }

    private companion object {
        val GUITAR = TabPlayer(
            selectors = listOf("guitar"),
            tuning = null,
            hidesTabs = false,
            assumedTuning = { notes, _ -> TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)).takeIf { it.strings.size == notes.size } },
            stringName = { it.toString() },
            notation = ChordNotation.STANDARD,
        )
    }
}
