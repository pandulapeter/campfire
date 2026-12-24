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
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProSectionTimingsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    /** A chart of sections A, B, and C, B in 3/4 at 90 by lines of its own, the song at 120 in 4/4. */
    private val chart = text(
        "{title: Song}",
        "{tempo: 120}",
        "{time: 4/4}",
        "",
        "{start_of_grid: A}",
        "| G |",
        "{end_of_grid}",
        "",
        "{tempo: 90}",
        "{time: 3/4}",
        "{start_of_grid: B}",
        "| C |",
        "{end_of_grid}",
        "",
        "{tempo: 120}",
        "{time: 4/4}",
        "{start_of_grid: C}",
        "| D |",
        "{end_of_grid}",
    )

    /** Each grid's label with the tempo and the meter it plays in, as the song is read. */
    private fun played(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { grid ->
        "${grid.label} ${ChordProTempo.parse(grid.tempo)} ${ChordProTime.parse(grid.time)?.let { "${it.first}/${it.second}" }}"
    }

    @Test
    fun `a section’s own tempo and time are the lines standing directly before its start line`() {
        val timings = ChordProSectionTimings.timingsOf(chart)
        assertEquals(listOf("90", "3/4"), listOf(timings[1].tempo, timings[1].time))
        assertEquals(listOf(false, true, true), timings.map { it.hasOwnTempo })
        assertEquals(listOf(true, false, false), timings.map { it.isOpening })
        assertEquals(listOf("A 120 4/4", "B 90 3/4", "C 120 4/4"), played(chart))
    }

    @Test
    fun `a section moved takes its tempo and time with it and every other section keeps its own`() {
        val moved = ChordProGridSections.withSectionMoved(chart, 1, 1)
        assertEquals(listOf("A 120 4/4", "C 120 4/4", "B 90 3/4"), played(moved))
        assertEquals(chart, ChordProGridSections.withSectionMoved(moved, 2, -1))
    }

    @Test
    fun `a section moved to the song’s opening brings its tempo and time into the header`() {
        val moved = ChordProGridSections.withSectionMoved(chart, 1, -1)
        assertEquals(listOf("B 90 3/4", "A 120 4/4", "C 120 4/4"), played(moved))
        assertEquals(1, moved.lines().count { it == "{tempo: 90}" })
        assertEquals("{tempo: 90}", moved.lines()[1])
        assertEquals(listOf(true, false, false), ChordProSectionTimings.timingsOf(moved).map { it.isOpening })
    }

    @Test
    fun `a section duplicated copies its tempo and time with it`() {
        val duplicated = ChordProGridSections.withSectionDuplicated(chart, 1)
        assertEquals(listOf("A 120 4/4", "B 90 3/4", "B 90 3/4", "C 120 4/4"), played(duplicated))
        assertEquals(2, duplicated.lines().count { it == "{time: 3/4}" })
    }

    @Test
    fun `a section removed takes its tempo and time with it`() {
        val removed = ChordProGridSections.withSectionRemoved(chart, 1)
        assertEquals(listOf("A 120 4/4", "C 120 4/4"), played(removed))
        assertEquals(0, removed.lines().count { it == "{tempo: 90}" || it == "{time: 3/4}" })
    }

    @Test
    fun `a section removed leaves the one after it in the tempo it played in`() {
        val text = text("{tempo: 120}", "", "{sog: A}", "| G |", "{eog}", "", "{tempo: 90}", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}")
        val removed = ChordProGridSections.withSectionRemoved(text, 1)
        assertEquals(listOf("A 120 null", "C 90 null"), played(removed))
    }

    @Test
    fun `a section’s tempo set is written before it and the section after it keeps its own`() {
        val text = text("{tempo: 120}", "{time: 4/4}", "", "{sog: A}", "| G |", "{eog}", "", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}")
        val set = ChordProSectionTimings.withTempo(text, 1, "90", songTempo = "120")
        assertEquals(listOf("A 120 4/4", "B 90 4/4", "C 120 4/4"), played(set))
        assertEquals(text("{tempo: 120}", "{time: 4/4}", "", "{sog: A}", "| G |", "{eog}", "", "{tempo: 90}", "{sog: B}", "| C |", "{eog}", "", "{tempo: 120}", "{sog: C}", "| D |", "{eog}"), set)
        val timed = ChordProSectionTimings.withTime(set, 1, "3/4", songTime = "4/4")
        assertEquals(listOf("A 120 4/4", "B 90 3/4", "C 120 4/4"), played(timed))
        assertEquals(timed, ChordProSectionTimings.withTime(timed, 1, "3/4", songTime = "4/4"))
    }

    @Test
    fun `a section’s tempo set and cleared gives the chart back`() {
        val text = text("{tempo: 120}", "{time: 4/4}", "", "{sog: A}", "| G |", "{eog}", "", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}")
        val set = ChordProSectionTimings.withTempo(text, 1, "90", songTempo = "120")
        assertEquals(text, ChordProSectionTimings.withTempo(set, 1, null, songTempo = "120"))
    }

    @Test
    fun `a section’s tempo set back to the one before it takes its line away`() {
        val set = ChordProSectionTimings.withTempo(chart, 1, "120", songTempo = "120")
        assertEquals(listOf("A 120 4/4", "B 120 3/4", "C 120 4/4"), played(set))
        assertEquals(0, set.lines().count { it == "{tempo: 90}" })
        assertEquals(listOf(false, false, true), ChordProSectionTimings.timingsOf(set).map { it.hasOwnTempo })
        val cleared = ChordProSectionTimings.withTime(set, 1, null, songTime = "4/4")
        assertEquals(listOf("A 120 4/4", "B 120 4/4", "C 120 4/4"), played(cleared))
    }

    @Test
    fun `the opening section’s tempo is the song’s and the sections after it keep theirs`() {
        val text = text("{title: Song}", "{tempo: 120}", "", "{sog: A}", "| G |", "{eog}", "", "{sog: B}", "| C |", "{eog}")
        val set = ChordProSectionTimings.withTempo(text, 0, "100", songTempo = "120")
        assertEquals(listOf("A 100 null", "B 120 null"), played(set))
        assertEquals("{tempo: 100}", set.lines()[1])
    }

    @Test
    fun `a song naming no tempo is given one before a section gets its own`() {
        val text = text("{title: Song}", "", "{sog: A}", "| G |", "{eog}", "", "{sog: B}", "| C |", "{eog}")
        val set = ChordProSectionTimings.withTempo(text, 1, "90", songTempo = "120")
        assertEquals(listOf("A 120 null", "B 90 null"), played(set))
    }

    @Test
    fun `a sung section plays at the tempo in force at its own place`() {
        val song = text(
            "{tempo: 120}",
            "{start_of_grid: Intro}", "| G | C |", "{end_of_grid}",
            "", "{tempo: 80}",
            "{start_of_verse}", "{x_campfire_over: Intro}", "[G]Words", "{end_of_verse}",
        )
        val plays = ChordProPlays.playsOf(ChordProParser.parse(song), player = null)
        assertEquals(listOf("120", "80"), plays.map { it.tempo })
        assertEquals(listOf(null, 0), plays.map { it.sung })
    }

    @Test
    fun `a section moved in a long chart keeps every timing in time growing with its length`() {
        fun chartOf(sections: Int) = "{title: Song}\n{tempo: 100}\n{time: 3/4}\n" +
            (0 until sections).joinToString("\n") { "\n{start_of_grid: label=\"S$it\"}\n| G . . | C . . |\n{end_of_grid}" }
        // Each section's timing read from the chart split again takes time growing with the square of the sections.
        assertTakesTimeInProportion(wholeSize = 1_024, inputOf = ::chartOf) { ChordProGridSections.withSectionMoved(it, environment = 0, offset = 1) }
    }

    @Test
    fun `a hidden grid’s time signature is read and set at the first part sung over it`() {
        val text = ChordProPlaysTest.WALTZ_CHORUS.replace("{start_of_chorus}", "{time: 3/4}\n{start_of_chorus}")
        assertEquals("3/4", ChordProSectionTimings.timingsOf(text).single().time)
        assertEquals(true, ChordProSectionTimings.timingsOf(text).single().hasOwnTime)
        val set = ChordProSectionTimings.withTime(text, environment = 0, time = "6/8", songTime = "4/4")
        assertEquals("6/8", ChordProPlays.playsOf(ChordProParser.parse(set), player = null).single { it.sung != null }.time)
        assertEquals("6/8", ChordProSectionTimings.timingsOf(set).single().time)
        val cleared = ChordProSectionTimings.withTime(set, environment = 0, time = null, songTime = "4/4")
        assertEquals(ChordProPlaysTest.WALTZ_CHORUS, cleared)
    }

    /** Three sections under a header whose tempo and time signature are words the parser reads past. */
    private val worded = text(
        "{title: Song}", "{tempo: Moderato}", "{time: free}", "",
        "{sog: A}", "| G |", "{eog}", "", "{sog: B}", "| C |", "{eog}", "", "{sog: C}", "| D |", "{eog}",
    )

    /** Each grid's label with the tempo and the meter it is heard in, 120 and 4/4 where none is in force. */
    private fun heard(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { grid ->
        "${grid.label} ${ChordProTempo.parse(grid.tempo) ?: 120} ${(ChordProTime.parse(grid.time) ?: (4 to 4)).let { "${it.first}/${it.second}" }}"
    }

    @Test
    fun `a section moved under a header the parser cannot read is given no line of it`() {
        val moved = ChordProGridSections.withSectionMoved(worded, 2, -1)
        assertEquals(worded.lines().sorted(), moved.lines().sorted())
        assertEquals(listOf("A 120 4/4", "C 120 4/4", "B 120 4/4"), heard(moved))
    }

    @Test
    fun `a section set under a header the parser cannot read leaves the others as they were heard`() {
        val set = ChordProSectionTimings.withTime(ChordProSectionTimings.withTempo(worded, 1, "100", songTempo = "120"), 1, "3/4", songTime = "4/4")
        assertEquals(listOf("A 120 4/4", "B 100 3/4", "C 120 4/4"), heard(set))
        assertEquals(1, set.lines().count { it == "{tempo: Moderato}" })
        assertEquals(1, set.lines().count { it == "{time: free}" })
        val cleared = ChordProSectionTimings.withTime(ChordProSectionTimings.withTempo(set, 1, null, songTempo = "120"), 1, null, songTime = "4/4")
        assertEquals(worded, cleared)
    }

    @Test
    fun `a section brought to the opening keeps the header’s own words beside its tempo`() {
        val set = ChordProSectionTimings.withTempo(worded, 1, "100", songTempo = "120")
        val moved = ChordProGridSections.withSectionMoved(set, 1, -1)
        assertEquals(listOf("B 100 4/4", "A 120 4/4", "C 120 4/4"), heard(moved))
        assertEquals(1, moved.lines().count { it == "{tempo: Moderato}" })
        val back = ChordProGridSections.withSectionMoved(moved, 0, 1)
        assertEquals(listOf("A 120 4/4", "B 100 4/4", "C 120 4/4"), heard(back))
        assertEquals(1, back.lines().count { it == "{tempo: Moderato}" })
    }

    @Test
    fun `a tempo in words before a section stays when the section before it is given its own`() {
        val text = text("{tempo: 120}", "", "{sog: A}", "| G |", "{eog}", "", "{sog: B}", "| C |", "{eog}", "", "{tempo: slower}", "{sog: C}", "| D |", "{eog}")
        val set = ChordProSectionTimings.withTempo(text, 1, "90", songTempo = "120")
        assertEquals(listOf("A 120 4/4", "B 90 4/4", "C 120 4/4"), heard(set))
        assertEquals(1, set.lines().count { it == "{tempo: slower}" })
    }
}
