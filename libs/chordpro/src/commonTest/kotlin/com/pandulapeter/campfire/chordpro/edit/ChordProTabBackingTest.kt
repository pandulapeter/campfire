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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlaybackTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProTabBackingTest {

    private val riff = "{title: Song}\r\n\r\n{start_of_tab: Riff}\r\ne|-0-2-|\r\nB|-1-3-|\r\n{end_of_tab}\r\n"

    private fun tabsOf(text: String) = ChordProTabPlayback.tabsOf(ChordProParser.parse(text), ChordProTabPlaybackTest.PLAYER)

    @Test
    fun `a tab left out is written its play line as its first line and making it again changes nothing`() {
        val leftOut = ChordProTabBacking.withTabPlayed(riff, environment = 0, isPlayed = false)
        assertEquals(riff.replace("{start_of_tab: Riff}\r\n", "{start_of_tab: Riff}\r\n{x_campfire_tab: play=\"false\"}\r\n"), leftOut)
        assertEquals(leftOut, ChordProTabBacking.withTabPlayed(leftOut, environment = 0, isPlayed = false))
        assertFalse(tabsOf(leftOut).single().isPlayed)
        assertEquals(riff, ChordProTabBacking.withTabPlayed(leftOut, environment = 0, isPlayed = true))
        assertEquals(riff, ChordProTabBacking.withTabPlayed(riff, environment = 0, isPlayed = true))
        assertTrue(tabsOf(riff).single().isPlayed)
    }

    @Test
    fun `a tab played takes out a play line saying true which says what nothing says`() {
        val text = riff.replace("{start_of_tab: Riff}\r\n", "{start_of_tab: Riff}\r\n{x_campfire_tab: play=\"true\"}\r\n")
        assertEquals(riff, ChordProTabBacking.withTabPlayed(text, environment = 0, isPlayed = true))
        assertEquals(
            riff.replace("{start_of_tab: Riff}\r\n", "{start_of_tab: Riff}\r\n{x_campfire_tab: play=\"false\"}\r\n"),
            ChordProTabBacking.withTabPlayed(text, environment = 0, isPlayed = false),
        )
    }

    @Test
    fun `a style goes after the play line and none takes it out`() {
        val styled = ChordProTabBacking.withTabStyle(ChordProTabBacking.withTabPlayed(riff, 0, isPlayed = false), 0, " Folk ")
        assertEquals(
            riff.replace("{start_of_tab: Riff}\r\n", "{start_of_tab: Riff}\r\n{x_campfire_tab: play=\"false\"}\r\n{x_campfire_style: Folk}\r\n"),
            styled,
        )
        assertEquals(styled, ChordProTabBacking.withTabStyle(styled, 0, "Folk"))
        assertEquals("Folk", tabsOf(styled).single().style)
        val unstyled = ChordProTabBacking.withTabStyle(styled, 0, null)
        assertNull(tabsOf(unstyled).single().style)
        assertEquals(riff, ChordProTabBacking.withTabPlayed(unstyled, 0, isPlayed = true))
        assertEquals(
            riff.replace("{start_of_tab: Riff}\r\n", "{start_of_tab: Riff}\r\n{x_campfire_style: Folk}\r\n"),
            ChordProTabBacking.withTabStyle(riff, 0, "Folk"),
        )
    }

    @Test
    fun `a style written in a tab is rewritten where it stands and a second one goes`() {
        val text = "{start_of_tab}\ne|-0-|\n  {x_campfire_style: Rock}\n{x_campfire_style: Funk}\n{end_of_tab}"
        assertEquals("{start_of_tab}\ne|-0-|\n  {x_campfire_style: Folk}\n{end_of_tab}", ChordProTabBacking.withTabStyle(text, 0, "Folk"))
        assertEquals("{start_of_tab}\ne|-0-|\n{end_of_tab}", ChordProTabBacking.withTabStyle(text, 0, ""))
    }

    @Test
    fun `the play line keeps what else it writes and a second one goes`() {
        val text = "{start_of_tab}\n{x_campfire_tab: later=\"yes\"}\ne|-0-|\n{x_campfire_tab: play=\"false\"}\n{end_of_tab}"
        assertEquals(text, ChordProTabBacking.withTabPlayed(text, 0, isPlayed = false))
        val played = "{start_of_tab}\n{x_campfire_tab: later=\"yes\"}\ne|-0-|\n{end_of_tab}"
        assertEquals(
            "{start_of_tab}\n{x_campfire_tab: play=\"false\" later=\"yes\"}\ne|-0-|\n{end_of_tab}",
            ChordProTabBacking.withTabPlayed(played, 0, isPlayed = false),
        )
        assertEquals(played, ChordProTabBacking.withTabPlayed(text, 0, isPlayed = true))
    }

    @Test
    fun `a tab inside a verse is written inside the tab and the verse plays as it did`() {
        val text = "{start_of_verse: Verse}\n[G]La la\n{start_of_tab}\ne|-0-2-|\n{end_of_tab}\n[C]Lo lo\n{end_of_verse}"
        val written = ChordProTabBacking.withTabStyle(ChordProTabBacking.withTabPlayed(text, 0, isPlayed = false), 0, "Folk")
        assertEquals(
            "{start_of_verse: Verse}\n[G]La la\n{start_of_tab}\n{x_campfire_tab: play=\"false\"}\n{x_campfire_style: Folk}\ne|-0-2-|\n{end_of_tab}\n[C]Lo lo\n{end_of_verse}",
            written,
        )
        val tab = tabsOf(written).single()
        assertFalse(tab.isPlayed)
        assertEquals("Folk", tab.style)
        assertEquals(emptyList(), ChordProSungSections.stylesOf(written))
        val verse = ChordProParser.parse(written).blocks.filterIsInstance<ChordProBlock.Section>()
        assertEquals(listOf("La la", "Lo lo"), verse.flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().map { it.text })
    }

    @Test
    fun `a tab is named by the parser’s count that leaves out a tab of no line`() {
        val text = "{start_of_tab}\n{end_of_tab}\n{start_of_tab-bass}\nG|-0-|\n{eot}\n{start_of_tab}\ne|-0-|\n{end_of_tab}"
        val written = ChordProTabBacking.withTabPlayed(text, environment = 1, isPlayed = false)
        assertEquals(text.replace("{start_of_tab}\ne|", "{start_of_tab}\n{x_campfire_tab: play=\"false\"}\ne|"), written)
        assertEquals(listOf(true, false), tabsOf(written).map { it.isPlayed })
        assertEquals(text, ChordProTabBacking.withTabPlayed(text, environment = 2, isPlayed = false))
    }

    @Test
    fun `a style renamed or removed reaches a tab’s style line`() {
        val style = "{x_campfire_start_of_style: label=\"Folk\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_style}\n"
        val text = style + ChordProTabBacking.withTabStyle(riff, 0, "Folk")
        val renamed = ChordProBacking.withStyleRenamed(text, "Folk", "Ballad")
        assertEquals("Ballad", tabsOf(renamed).single().style)
        val removed = ChordProBacking.withoutStyle(text, "Folk")
        assertNull(tabsOf(removed).single().style)
        assertFalse("x_campfire_style" in removed)
    }
}
