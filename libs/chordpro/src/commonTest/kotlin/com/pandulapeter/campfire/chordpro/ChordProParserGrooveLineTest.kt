/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.SungOver
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Whose an `{x_campfire_groove}` line is: the section's it stands in, the one an over line heads, else the song's. */
class ChordProParserGrooveLineTest {

    private fun songGroove(text: String) = ChordProBacking.styleNameOf(ChordProParser.parse(text))

    private fun sections(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()

    @Test
    fun `a line in the header or between sections is the song’s - the first naming one counting`() {
        assertEquals("folk", songGroove("{title: Song}\n{x_campfire_groove: folk}\n\n[G]Words"))
        assertEquals("folk", songGroove("{title: Song}\n{x_campfire_groove}\n{x_campfire_groove: folk}\n{x_campfire_groove: rock}\n\n[G]Words"))
        assertEquals("folk", songGroove("{start_of_verse}\n[G]One\n{end_of_verse}\n\n{x_campfire_groove: folk}\n\n{start_of_verse}\n[G]Two\n{end_of_verse}"))
    }

    @Test
    fun `the song’s line is part of the header`() {
        val lines = listOf("{title: Song}", "{x_campfire_groove: folk}", "{artist: Someone}", "", "[G]Words")
        assertEquals(3, ChordProHeaderLayout.headerEndIndex(lines))
    }

    @Test
    fun `a line inside a section is the section’s - never the song’s - and is drawn nowhere`() {
        val text = "{start_of_verse}\n{x_campfire_over: Intro}\n[G]One\n{x_campfire_groove: folk}\n[C]Two\n{end_of_verse}"
        assertNull(songGroove(text))
        val verse = sections(text).single()
        assertEquals("folk", verse.sungOver?.groove)
        assertEquals(2, verse.lines.size)
    }

    @Test
    fun `a section’s first naming line counts`() {
        val text = "{start_of_verse}\n{x_campfire_over: Intro}\n{x_campfire_groove}\n{x_campfire_groove: folk}\n{x_campfire_groove: rock}\n[G]One\n{end_of_verse}"
        assertEquals("folk", sections(text).single().sungOver?.groove)
        assertEquals(listOf("folk"), ChordProSungSections.groovesOf(text))
    }

    @Test
    fun `a line directly after an over line heading a paragraph heads it too`() {
        val text = "{title: Song}\n{x_campfire_over: Intro}\n{x_campfire_groove: folk}\n[G]One\n\n{x_campfire_groove: rock}\n\n[C]Two"
        assertEquals(listOf(SungOver("Intro", groove = "folk", ordinal = 0), null), sections(text).map { it.sungOver })
        assertEquals("rock", songGroove(text))
    }

    private val introGrid = "{title: T}\n\n{start_of_grid: Intro}\n| G . . . |\n{end_of_grid}\n\n"

    private fun reading(text: String) = songGroove(text) to sections(text).last().sungOver

    @Test
    fun `a line after an over line heading a paragraph heads it whatever stands between them`() {
        assertEquals(null to SungOver("Intro", groove = "folk", ordinal = 0), reading(introGrid + "{x_campfire_over: Intro}\n\n{x_campfire_groove: folk}\n[G]Words"))
        val block = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_groove}"
        val text = introGrid + "{x_campfire_over: Intro}\n$block\n{x_campfire_groove: A}\n[G]Words"
        assertEquals(null to SungOver("Intro", groove = "A", ordinal = 0), reading(text))
        assertEquals(reading(text), reading(ChordProPrettifier.prettify(text)))
        val headed = introGrid + "{x_campfire_groove: rock}\n{x_campfire_over: Intro}\n{key: G}\n{x_campfire_groove: folk}\n\n[G]Words"
        assertEquals("rock" to SungOver("Intro", groove = "folk", ordinal = 0), reading(headed))
        assertEquals(reading(headed), reading(ChordProPrettifier.prettify(headed)))
    }

    @Test
    fun `a line between sections after the over line was used is the song’s to its writers too`() {
        val text = introGrid + "{x_campfire_over: Intro}\n[G]Words\n\n{x_campfire_groove: rock}\n\n[C]More"
        assertEquals("rock", songGroove(text))
        assertFalse("x_campfire_groove" in ChordProBacking.withStyleName(text, null))
        val renamed = ChordProBacking.withStyleName(text, "folk")
        assertEquals(text.replace("rock", "folk"), renamed)
    }

    @Test
    fun `a line in a grid - first - between bars - or last - is the grid’s - no bar - and cuts nothing`() {
        listOf(
            "{start_of_grid: Intro}\n{x_campfire_groove: folk}\n| G . . . |\n| C . . . |\n{end_of_grid}",
            "{start_of_grid: Intro}\n| G . . . |\n{x_campfire_groove: folk}\n| C . . . |\n{end_of_grid}",
            "{start_of_grid: Intro}\n| G . . . |\n| C . . . |\n{x_campfire_groove: folk}\n{end_of_grid}",
        ).forEach { text ->
            assertNull(songGroove(text), text)
            val section = sections(text).single()
            assertEquals(2, section.lines.count { it is ChordProLine.Grid }, text)
            assertEquals(listOf("folk"), ChordProGridSections.groovesOf(text), text)
        }
    }

    @Test
    fun `a lyric section’s groove line does not keep it from binding by its label`() {
        val text = "{start_of_grid: Chorus}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_chorus}\n{x_campfire_groove: folk}\n[G]One [C]two\n{end_of_chorus}"
        val chorus = sections(text).last()
        assertEquals(SungOver("Chorus", groove = "folk", ordinal = 0, isImplicit = true), chorus.sungOver)
    }

    @Test
    fun `the over line’s label attribute names the grid - and no other attribute does`() {
        val grid = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n\n"
        assertEquals("Intro", sections(grid + "{x_campfire_over: label=\"Intro\" times=\"2\"}\n[G]One").last().sungOver?.name)
        assertNull(sections(grid + "{x_campfire_over: name=\"Intro\"}\n[G]One").last().sungOver)
    }

    @Test
    fun `the old spellings name no groove`() {
        listOf(
            "{x_campfire_backing: folk}\n[G]One",
            "{meta: x_campfire_backing folk}\n[G]One",
            "{meta: x_campfire_groove folk}\n[G]One",
        ).forEach { text -> assertNull(songGroove(text), text) }
        val grid = "{start_of_grid: label=\"Intro\" x_campfire_backing=\"folk\"}\n| G |\n{end_of_grid}"
        assertEquals(listOf(null), ChordProGridSections.groovesOf(grid))
        val sung = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n\n{x_campfire_over: label=\"Intro\" backing=\"folk\"}\n[G]One"
        assertEquals(SungOver("Intro", groove = null, ordinal = 0), sections(sung).last().sungOver)
    }
}
