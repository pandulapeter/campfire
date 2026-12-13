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
import com.pandulapeter.campfire.chordpro.edit.ChordProSectionStarts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SungOverNoneTest {

    private val hiddenChorus = "{start_of_grid: label=\"Chorus\"}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n"
    private val chorus = "{start_of_chorus}\n[G]One [C]two\n{end_of_chorus}"

    private fun sungPlaysOf(text: String) = ChordProPlays.playsOf(ChordProParser.parse(text), player = null).mapNotNull { it.sung }

    @Test
    fun `a section sung over none plays nothing and is not bound by its label`() {
        listOf("none", " NONE ", "name=\"None\"").forEach { value ->
            val text = hiddenChorus + chorus.replace("{start_of_chorus}\n", "{start_of_chorus}\n{x_campfire_over: $value}\n")
            val section = ChordProSungSections.sectionsOf(text).single()
            assertEquals(null, section.sungOver, value)
            assertEquals(null, section.grid, value)
            assertEquals(emptyList(), sungPlaysOf(text), value)
        }
    }

    @Test
    fun `none counts as a section’s first readable directive`() {
        val text = hiddenChorus + "{x_campfire_over: none}\n{x_campfire_over: Chorus}\n[G]One [C]two"
        assertEquals(null, ChordProSungSections.sectionsOf(text).single().grid)
    }

    @Test
    fun `a section sung over none takes no ordinal from the directives after it`() {
        val text = hiddenChorus + "{x_campfire_over: none}\n[G]One\n\n{x_campfire_over: Chorus}\n[G]Two [C]three"
        assertEquals(listOf(null, 0), ChordProSungSections.sectionsOf(text).map { it.sungOver?.ordinal })
    }

    @Test
    fun `no backing writes none on a section bound by its label`() {
        val text = hiddenChorus + chorus
        val written = ChordProSungSections.withoutBacking(text, section = 1)
        assertEquals(hiddenChorus + chorus.replace("{start_of_chorus}\n", "{start_of_chorus}\n{x_campfire_over: none}\n"), written)
        assertEquals(null, ChordProSungSections.sectionsOf(written).single().grid)
        assertEquals(written, ChordProSungSections.withoutBacking(written, section = 1))
    }

    @Test
    fun `no backing takes the directive away where no label would bind the section`() {
        val text = "{start_of_grid: Intro}\n| G | C |\n{end_of_grid}\n\n{start_of_verse}\n{x_campfire_over: Intro}\n[G]One\n{end_of_verse}"
        assertEquals(text.replace("{x_campfire_over: Intro}\n", ""), ChordProSungSections.withoutBacking(text, section = 1))
    }

    @Test
    fun `no backing replaces a directive naming a grid with none where the label would bind the section`() {
        val text = hiddenChorus + "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n\n" +
            chorus.replace("{start_of_chorus}\n", "{start_of_chorus}\n{x_campfire_over: Intro}\n")
        assertEquals(text.replace("{x_campfire_over: Intro}", "{x_campfire_over: none}"), ChordProSungSections.withoutBacking(text, section = 2))
    }

    @Test
    fun `picking a grid replaces a none line`() {
        val text = hiddenChorus + chorus.replace("{start_of_chorus}\n", "{start_of_chorus}\n{x_campfire_over: none}\n")
        val written = ChordProSungSections.withSungOver(text, section = 1, name = "Chorus", styleName = null, times = 2)
        assertEquals(text.replace("{x_campfire_over: none}", "{x_campfire_over: label=\"Chorus\" times=\"2\"}"), written)
        assertEquals(0, ChordProSungSections.sectionsOf(written).single().grid)
    }

    @Test
    fun `relabelling or removing a grid keeps every none line`() {
        val text = hiddenChorus + "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n\n{x_campfire_over: none}\n[G]One\n\n{x_campfire_over: Intro}\n[G]Two"
        val relabelled = ChordProGridSections.withLabel(text, environment = 1, label = "Opening")
        assertEquals(text.replace("Intro", "Opening"), relabelled)
        val removed = ChordProGridSections.withSectionRemoved(text, 1)
        assertTrue("{x_campfire_over: none}" in removed, removed)
        assertFalse("{x_campfire_over: Intro}" in removed, removed)
    }

    @Test
    fun `a grid labelled none plays at its own place and is never found or bound by that name`() {
        val text = "{start_of_grid: None}\n| G | C |\n{end_of_grid}\n\n{x_campfire_over: label=\"none\" times=\"2\"}\n[G]One [C]two\n\n" +
            "{start_of_grid: label=\"N-one\"}\n{x_campfire_hidden}\n| D |\n{end_of_grid}\n\n{start_of_verse: None}\n[D]Three\n{end_of_verse}"
        assertEquals(listOf(0 to null), ChordProPlays.playsOf(ChordProParser.parse(text), player = null).map { it.source.environment to it.sung })
        assertEquals(emptyMap(), ChordProSungSections.gridNamesOf(text))
        assertEquals(listOf(null, null), ChordProSungSections.sectionsOf(text).map { it.grid })
    }

    @Test
    fun `a reserved name is never written as a label and a hidden grid of that name is numbered`() {
        assertEquals("{start_of_grid: None 2}", ChordProSectionStarts.startOf("grid", "None"))
        assertEquals("{start_of_verse: label=\"none 2\"}", ChordProSectionStarts.startOf("verse", "none"))
        val written = ChordProOwnGrids.withOwnGrids("[G]One [C]two", listOf(OwnGrid(NewGridSection(label = "none", bars = listOf(listOf(listOf("G")))), listOf(0))))
        assertEquals(listOf("none 2"), ChordProGridSections.sectionsOf(written).map { it.label })
        assertEquals(listOf(0), ChordProSungSections.sectionsOf(written).map { it.grid })
    }

    @Test
    fun `none is reserved in any case and spacing`() {
        listOf("none", "None", " NONE ", "No-ne", "n_o n e").forEach { assertTrue(ChordProSungSections.isReservedName(it), it) }
        listOf(null, "", "Nonet", "No one", "Verse").forEach { assertFalse(ChordProSungSections.isReservedName(it), it.toString()) }
    }
}
