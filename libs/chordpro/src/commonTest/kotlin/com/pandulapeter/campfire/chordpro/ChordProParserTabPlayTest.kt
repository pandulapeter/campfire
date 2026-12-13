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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A tab's environment number and the `{x_campfire_tab}` and style lines read into it. */
class ChordProParserTabPlayTest {

    private fun ChordProSong.tabLines() = blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>()

    @Test
    fun `tab environments are counted from 0 in the order written - one holding no line counting none`() {
        val song = ChordProParser.parse("{sot}\ne|-0-|\ne|-1-|\n{eot}\n{sot}\n{eot}\n{sov}\n[G]la\n{eov}\n{sot}\ne|-2-|\n{eot}")
        assertEquals(listOf(0, 0, 1), song.tabLines().map { it.environment })
    }

    @Test
    fun `the play and style lines of a tab are on every line of it - wherever in it they stand - and drawn nowhere`() {
        val text = "{start_of_tab: Riff}\ne|-0-|\n{x_campfire_tab: play=\"false\"}\nB|-1-|\n{x_campfire_style}\n{x_campfire_style: Folk strum}\n{x_campfire_style: rock}\n{end_of_tab}"
        val song = ChordProParser.parse(text)
        assertEquals(listOf("e|-0-|", "B|-1-|"), song.tabLines().map { it.text })
        assertTrue(song.tabLines().none { it.isPlayed })
        assertEquals(listOf("Folk strum", "Folk strum"), song.tabLines().map { it.style })
    }

    @Test
    fun `the lines are kept out of the custom metadata and the song’s style`() {
        val song = ChordProParser.parse("{x_campfire_tab: play=\"false\"}\n{sot}\n{x_campfire_tab: play=\"false\"}\n{x_campfire_style: folk}\ne|-0-|\n{eot}")
        assertTrue(song.metadata.custom.isEmpty())
        assertNull(ChordProBacking.styleNameOf(song))
        assertEquals(listOf(false), song.tabLines().map { it.isPlayed })
    }

    @Test
    fun `a tab plays unless a play line inside it says false - one outside a tab saying nothing`() {
        listOf("", "{x_campfire_tab}", "{x_campfire_tab: play=\"true\"}", "{x_campfire_tab: label=\"false\"}").forEach { line ->
            assertEquals(listOf(true), ChordProParser.parse("{sot}\n$line\ne|-0-|\n{eot}").tabLines().map { it.isPlayed })
        }
        assertEquals(listOf(false), ChordProParser.parse("{sot}\n{x_campfire_tab: play=FALSE}\ne|-0-|\n{eot}").tabLines().map { it.isPlayed })
        assertEquals(listOf(false), ChordProParser.parse("{sot}\n{x_campfire_tab: play=\"true\"}\n{x_campfire_tab: play=\"false\"}\ne|-0-|\n{eot}").tabLines().map { it.isPlayed })
        assertEquals(listOf(true, true), ChordProParser.parse("{x_campfire_tab: play=\"false\"}\n{sot}\ne|-0-|\n{eot}\n{x_campfire_tab: play=\"false\"}\n{sot}\ne|-0-|\n{eot}").tabLines().map { it.isPlayed })
    }

    @Test
    fun `what an empty tab says goes with it rather than to the next`() {
        val song = ChordProParser.parse("{sot}\n{x_campfire_tab: play=\"false\"}\n{x_campfire_style: folk}\n{eot}\n{sot}\ne|-0-|\n{eot}")
        assertEquals(listOf(true), song.tabLines().map { it.isPlayed })
        assertEquals(listOf(null), song.tabLines().map { it.style })
    }

    @Test
    fun `a tab cut by a comment keeps its number and its play line on both halves`() {
        val song = ChordProParser.parse("{sot}\n{x_campfire_tab: play=\"false\"}\ne|-0-|\n{c: Again}\ne|-1-|\n{eot}\n{sot}\ne|-2-|\n{eot}")
        assertEquals(listOf(0 to false, 0 to false, 1 to true), song.tabLines().map { it.environment to it.isPlayed })
    }

    @Test
    fun `a tab left out of the order or with a style survives serializing`() {
        listOf(
            "{start_of_tab: Riff}\n{x_campfire_tab: play=\"false\"}\n{x_campfire_style: folk}\ne|-0-|\n\ne|-1-|\n{end_of_tab}\n{sot}\ne|-2-|\n{eot}",
            "{sov}\n[G]la\n{sot}\n{x_campfire_style: folk}\ne|-0-|\n{c: Again}\ne|-1-|\n{eot}\n{eov}",
        ).forEach { text ->
            val parsed = ChordProParser.parse(text)
            assertEquals(parsed, ChordProParser.parse(ChordProSerializer.serialize(parsed)))
        }
    }
}
