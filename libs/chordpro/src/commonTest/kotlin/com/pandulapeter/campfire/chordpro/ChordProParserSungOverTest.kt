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

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.SungOver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProParserSungOverTest {

    private fun sections(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()

    private fun sungOver(text: String) = sections(text).map { it.sungOver }

    @Test
    fun `a directive inside a section is the section’s`() {
        assertEquals(listOf(SungOver("Intro", groove = null, ordinal = 0)), sungOver("{start_of_verse}\n{x_campfire_over: Intro}\n[D]Words\n{end_of_verse}"))
    }

    @Test
    fun `a directive heading an unnamed paragraph is the paragraph’s`() {
        assertEquals(listOf(null, SungOver("Intro", null, 0)), sungOver("[C]One\n\n{x_campfire_over: Intro}\n[D]Two"))
    }

    @Test
    fun `a directive standing among a paragraph’s lines is that paragraph’s and cuts nothing`() {
        val sections = sections("[C]One\n{x_campfire_over: Intro}\n[D]Two")
        assertEquals(1, sections.size)
        assertEquals(2, sections.single().lines.size)
        assertEquals("Intro", sections.single().sungOver?.name)
    }

    @Test
    fun `attributes name the grid and the groove`() {
        assertEquals(listOf(SungOver("Intro", groove = "folk", ordinal = 0)), sungOver("{x_campfire_over: name=\"Intro\" backing=\"folk\"}\n[D]Words"))
        assertEquals(listOf(SungOver("Rock = Pop", groove = null, ordinal = 0)), sungOver("{x_campfire_over: Rock = Pop}\n[D]Words"))
    }

    @Test
    fun `times says how many passes play - none where it says nothing readable - at least one and at most sixteen`() {
        fun times(value: String) = sungOver("{x_campfire_over: name=\"Intro\"$value}\n[D]Words").single()?.times
        assertEquals(4, times(" times=\"4\""))
        assertEquals(null, times(""))
        assertEquals(1, times(" times=\"0\""))
        assertEquals(null, times(" times=\"often\""))
        assertEquals(16, times(" times=\"99\""))
    }

    @Test
    fun `the ordinal counts the directives that took effect in file order`() {
        val text = "{x_campfire_over: A}\n[C]One\n\n{start_of_verse}\n{x_campfire_over: B}\n{start_of_grid}\n| C |\n{end_of_grid}\n{end_of_verse}\n\n" +
            "{x_campfire_over:}\n[D]Two\n\n{x_campfire_over: C}\n[E]Three"
        assertEquals(listOf(SungOver("A", null, 0), null, null, SungOver("C", null, 1)), sungOver(text))
    }

    @Test
    fun `the first directive of a section counts`() {
        assertEquals(listOf("A"), sungOver("{start_of_verse}\n{x_campfire_over: A}\n[C]One\n{x_campfire_over: B}\n{end_of_verse}").map { it?.name })
    }

    @Test
    fun `every piece of a cut section and a recall of its chorus carry its directive`() {
        val song = ChordProParser.parse("{start_of_chorus}\n[C]One\n{comment: louder}\n{x_campfire_over: Intro}\n[D]Two\n{end_of_chorus}\n{chorus}")
        val expected = SungOver("Intro", null, 0)
        assertEquals(listOf(expected, expected), song.blocks.filterIsInstance<ChordProBlock.Section>().map { it.sungOver })
        val recall = song.blocks.filterIsInstance<ChordProBlock.ChorusRecall>().single()
        assertEquals(listOf(expected, expected), recall.blocks.filterIsInstance<ChordProBlock.Section>().map { it.sungOver })
    }

    @Test
    fun `a directive is no custom metadata and does not start the body`() {
        val text = "{title: Song}\n{x_campfire_over: Intro}\n{transpose: 2}\n[G]Words"
        assertTrue(ChordProParser.parse(text).metadata.custom.isEmpty())
        assertTrue(ChordProParser.summarize(text).metadata.custom.isEmpty())
        assertEquals(2, ChordProParser.parse(text).metadata.transpose)
    }

    @Test
    fun `a hidden grid’s lines say so`() {
        val lines = sections("{start_of_grid: label=\"Intro\" x_campfire_hidden=\"true\"}\n| C |\n{end_of_grid}\n{start_of_grid: x_campfire_hidden=\"no\"}\n| D |\n{end_of_grid}")
            .flatMap { it.lines }.filterIsInstance<ChordProLine.Grid>()
        assertEquals(listOf(true to "Intro", false to null), lines.map { it.isHidden to it.label })
    }

    @Test
    fun `a song sung over grids survives the serializer’s round trip`() {
        val text = "{start_of_grid: label=\"Intro\" x_campfire_hidden=\"true\"}\n| C | G |\n{end_of_grid}\n\n{x_campfire_over: name=\"Intro\" backing=\"folk\"}\n[C]One [G]two\n\n" +
            "{start_of_chorus}\n{x_campfire_over: Intro}\n[C]Three\n{end_of_chorus}\n\n{chorus}"
        val song = ChordProParser.parse(text)
        assertEquals(song, ChordProParser.parse(ChordProSerializer.serialize(song)))
    }
}
