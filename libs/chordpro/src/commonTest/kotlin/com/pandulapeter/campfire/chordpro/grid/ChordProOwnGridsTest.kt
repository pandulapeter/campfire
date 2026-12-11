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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProOwnGridsTest {

    private val song = "{title: Song}\n\n{start_of_verse}\n[G]One [C]two\n{end_of_verse}\n\n{x_campfire_over: label=\"Gone\"}\n{x_campfire_style: folk}\n" +
        "[G]Three\n[C]four\n\n{start_of_chorus}\n[D]Five\n{end_of_chorus}"

    private fun verseBars(label: String = "Verse") = NewGridSection(label = label, bars = listOf(listOf(listOf("G")), listOf(listOf("C"))))

    @Test
    fun `the sections sharing a section’s chords are those with no backing whatever their line breaks`() {
        val sections = ChordProSungSections.sectionsOf(song)
        assertEquals(listOf(0, 1), ChordProOwnGrids.sharingChordsWith(sections, sections[0]))
        assertEquals(listOf(2), ChordProOwnGrids.sharingChordsWith(sections, sections[2]))
        val sung = ChordProSungSections.sectionsOf("{start_of_grid: A}\n| G | C |\n{end_of_grid}\n\n{x_campfire_over: A}\n[G]One [C]two\n\n[G]Three [C]four")
        assertEquals(listOf(2), ChordProOwnGrids.sharingChordsWith(sung, sung[1]))
        assertEquals(emptyList(), ChordProOwnGrids.sharingChordsWith(ChordProSungSections.sectionsOf("No chords"), ChordProSungSections.sectionsOf("No chords")[0]))
    }

    @Test
    fun `a hidden grid is written before the first of its sections and each of them is sung over it`() {
        val written = ChordProOwnGrids.withOwnGrids(song, listOf(OwnGrid(verseBars(), sections = listOf(0, 1))))
        val grid = ChordProGridSections.sectionsOf(written).single()
        assertEquals("Verse", grid.label)
        assertTrue(grid.isHidden, written)
        val sections = ChordProSungSections.sectionsOf(written)
        assertEquals(listOf("Verse", "Verse", null), sections.map { it.sungOver?.name })
        assertEquals(listOf(null, "folk", null), sections.map { it.sungOver?.styleName })
        assertEquals(listOf(0, 0, null), sections.map { it.grid })
        assertEquals(listOf(1, 1, 1), sections.map { it.gridsBefore })
        val lines = written.lines()
        assertTrue(lines.indexOf("{end_of_grid}") < lines.indexOf("{start_of_verse}"), written)
        assertTrue(lines.indexOf("{title: Song}") < lines.indexOfFirst { it.startsWith("{start_of_grid") }, written)
    }

    @Test
    fun `a hidden grid goes before the directive heading a paragraph and its name is made unique`() {
        val text = "{start_of_grid: Verse}\n| D |\n{end_of_grid}\n\n{x_campfire_over: Nothing}\n[G]One [C]two"
        val written = ChordProOwnGrids.withOwnGrids(text, listOf(OwnGrid(verseBars(), sections = listOf(1))))
        assertEquals(listOf("Verse", "Verse 2"), ChordProGridSections.sectionsOf(written).map { it.label })
        val lines = written.lines()
        assertTrue(lines.lastIndexOf("{end_of_grid}") < lines.indexOfFirst { it.startsWith("{x_campfire_over") }, written)
        assertEquals(listOf(1), ChordProSungSections.sectionsOf(written).map { it.grid })
    }

    @Test
    fun `several hidden grids are written at once each before its own sections`() {
        val chorus = NewGridSection(label = "Chorus", bars = listOf(listOf(listOf("D"))))
        val written = ChordProOwnGrids.withOwnGrids(song, listOf(OwnGrid(verseBars(), listOf(0, 1)), OwnGrid(chorus, listOf(2))))
        assertEquals(listOf("Verse", "Chorus"), ChordProGridSections.sectionsOf(written).map { it.label })
        assertEquals(listOf(0, 0, 1), ChordProSungSections.sectionsOf(written).map { it.grid })
    }

    @Test
    fun `a grid of no name or no section is not written`() {
        assertEquals(song, ChordProOwnGrids.withOwnGrids(song, listOf(OwnGrid(verseBars(" "), listOf(0)), OwnGrid(verseBars(), emptyList()))))
    }
}
