/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem.Kind
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlaybackTest
import com.pandulapeter.campfire.chordpro.tabs.RealTabs
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals

class TabProblemsTest {

    /** Each problem with the line it stands on and the text it covers there. */
    private fun problems(text: String): List<Triple<Kind, Int, String>> {
        val lines = text.split("\n")
        val starts = lines.runningFold(0) { start, line -> start + line.length + 1 }
        return ChordProProblems.of(text, tabPlayer = ChordProTabPlaybackTest.PLAYER).map { problem ->
            val line = starts.indexOfLast { it <= problem.range.first }
            Triple(problem.kind, line, text.substring(problem.range))
        }
    }

    private fun tab(vararg lines: String) = (listOf("{start_of_tab}") + lines + "{end_of_tab}").joinToString("\n")

    /** A riff of two bars of eighths in 4/4 and a last bar of one chord, five columns wide, which no lattice settles. */
    private val riff = tab(
        "e|-----------------|-----------------|--7--|",
        "B|-----------------|-----------------|--7--|",
        "G|-----------------|-----------------|--7--|",
        "D|-----------------|-----------------|--7--|",
        "A|-----------------|-----------------|--5--|",
        "E|-5-5-7-7-5-5-7-7-|-5-5-7-7-5-5-8-8-|--5--|",
    )

    @Test
    fun `an unreadable last bar is marked on every staff line between its bar lines`() {
        assertEquals((1..6).map { Triple(Kind.UNREADABLE_TAB_BAR, it, if (it <= 4) "--7--" else "--5--") }, problems(riff))
    }

    @Test
    fun `tabs are not checked without a tab player`() {
        assertEquals(emptyList(), ChordProProblems.of(riff))
    }

    @Test
    fun `a tab that plays nothing is no problem unless its file names its style`() {
        val chord = tab("e|--7--|", "B|--7--|", "G|--7--|", "D|--7--|", "A|--5--|", "E|--5--|")
        assertEquals(emptyList(), problems(chord))
        val played = chord.replace("{start_of_tab}", "{start_of_tab}\n{x_campfire_tab: play=\"true\"}")
        assertEquals(emptyList(), problems(played))
        val styled = chord.replace("{start_of_tab}", "{start_of_tab}\n{x_campfire_style: folk}")
        assertEquals(6, problems(styled).count { it.first == Kind.UNREADABLE_TAB_BAR })
    }

    @Test
    fun `a staff of a number of strings no instrument has is marked on its first line`() {
        assertEquals(listOf(Triple(Kind.UNSETTLED_TAB_TUNING, 1, "|-1-2-3-4-|")), problems(tab("|-1-2-3-4-|", "|---------|", "|---------|")))
    }

    @Test
    fun `a repeat sign without its pair and a volta are marked as plain bar lines`() {
        val open = tab("G|:-1-2-3-4-|-1-2-3-4-|", "D|:---------|---------|", "A|:---------|---------|", "E|:---------|---------|")
        assertEquals((1..4).map { Triple(Kind.PLAIN_TAB_REPEAT, it, "|:") }, problems(open))
        val closed = tab("G|-1-2-3-4-:|", "D|---------:|", "A|---------:|", "E|---------:|")
        assertEquals((1..4).map { Triple(Kind.PLAIN_TAB_REPEAT, it, ":|") }, problems(closed))
        val bars = listOf("G|-1-2-3-4-|-1-2-3-4-|-5-6-7-8-|") + List(3) { "D|---------|---------|---------|" }
        val volta = tab("            1.         2.", *bars.toTypedArray())
        assertEquals(listOf(Triple(Kind.PLAIN_TAB_REPEAT, 1, "1."), Triple(Kind.PLAIN_TAB_REPEAT, 1, "2.")), problems(volta))
    }

    @Test
    fun `a repeat Campfire plays and a count after the last bar line are no problem`() {
        assertEquals(emptyList(), problems(tab("G|:-1-2-3-4-:|-1-2-3-4-| x2", "D|:---------:|---------|", "A|:---------:|---------|", "E|:---------:|---------|")))
    }

    @Test
    fun `the real tabs that play as written have no problem`() {
        listOf(RealTabs.AMAZING_GRACE, RealTabs.HOUSE_OF_THE_RISING_SUN).forEach { song ->
            assertEquals(emptyList(), problems(song).filter { it.first in TAB_KINDS }, song.lineSequence().first())
        }
    }

    @Test
    fun `each reason a tab is silent is said of the bars or the staves it holds for`() {
        assertEquals(listOf(TabProblem(Kind.UNREADABLE_TAB_BAR, bars = listOf(3))), silences(riff))
        val unclosed = List(6) { "EADGBe"[5 - it] + "|--0-----2-----3-----0-----2-----3--" }
        assertEquals(listOf(TabProblem(Kind.TAB_WITHOUT_BAR_LINES)), silences(tab(*unclosed.toTypedArray())))
        val uneven = listOf("G|-1-2-3-4-|-1-2-3-4-|", "D|----------|--------|", "A|---------|---------|", "E|---------|---------|")
        assertEquals(listOf(TabProblem(Kind.UNEVEN_TAB_BAR_LINES)), silences(tab(*uneven.toTypedArray())))
        assertEquals(listOf(TabProblem(Kind.UNSETTLED_TAB_TUNING)), silences(tab("|-1-2-3-4-|", "|---------|", "|---------|")))
        val bass = arrayOf("G|-1-2-3-4-|", "D|---------|", "A|---------|", "E|---------|")
        assertEquals(listOf(TabProblem(Kind.UNSETTLED_TAB_TUNING, systems = listOf(2))), silences(tab(*bass, "", "|-1-2-3-4-|", "|---------|", "|---------|")))
        assertEquals(emptyMap(), TabProblem.problemsIn(ChordProParser.parse(tab(*bass)), ChordProTabPlaybackTest.PLAYER))
    }

    /** The problems of the only tab of [text]. */
    private fun silences(text: String) = TabProblem.problemsIn(ChordProParser.parse(text), ChordProTabPlaybackTest.PLAYER).values.single()

    @Test
    fun `a text of many tabs is read in time proportional to its length`() {
        fun text(size: Int) = (0 until size).joinToString("\n\n") { riff }
        assertTakesTimeInProportion(wholeSize = 1_024, inputOf = ::text) { ChordProProblems.of(it, tabPlayer = ChordProTabPlaybackTest.PLAYER) }
    }

    @Test
    fun `a system of thousands of bars every other one silent is marked and explained in time in proportion to its width`() {
        fun text(bars: Int) = "{time: 4/4}\n" + tab(*listOf("e", "B", "G", "D", "A", "E").map { "$it|" + "1---|1-11-1--1|".repeat(bars / 2) }.toTypedArray())
        assertEquals(2_048, problems(text(4_096)).count { it.first == Kind.UNREADABLE_TAB_BAR } / 6)
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::text) { ChordProProblems.of(it, tabPlayer = ChordProTabPlaybackTest.PLAYER) }
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = { ChordProParser.parse(text(it)) }) { TabProblem.problemsIn(it, ChordProTabPlaybackTest.PLAYER) }
    }

    private companion object {
        val TAB_KINDS = setOf(Kind.UNREADABLE_TAB_BAR, Kind.UNSETTLED_TAB_TUNING, Kind.PLAIN_TAB_REPEAT, Kind.TAB_WITHOUT_BAR_LINES, Kind.UNEVEN_TAB_BAR_LINES, Kind.UNNAMED_TAB_STRINGS)
    }
}
