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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ChordProParserBackingTest {

    private val style = """
        {x_campfire_start_of_groove: label="Am groove" time="3/4"}
        {x_campfire_track: kick: x . .}
        {x_campfire_track: bass: R . 5 .}
        {x_campfire_track: pad:  ~}
        {x_campfire_end_of_groove}
    """.trimIndent()

    @Test
    fun `a backing style puts nothing into the song`() {
        val song = ChordProParser.parse("{title: Song}\n{x_campfire_groove: Am groove}\n$style\n[G]Words")

        assertEquals(listOf(listOf(ChordProLine.Lyrics("Words", listOf(ChordProLine.Lyrics.Chord(0, "G", isAnnotation = false))))), song.blocks.map { (it as ChordProBlock.Section).lines })
        assertEquals("Song", song.metadata.title)
    }

    @Test
    fun `a backing style inside a section leaves the section whole`() {
        val song = ChordProParser.parse("{start_of_verse}\n[C]One\n$style\n[D]Two\n{end_of_verse}\n[E]Three\n$style\n[F]Four")

        assertEquals(listOf(listOf("One", "Two"), listOf("Three", "Four")), song.blocks.map { block -> (block as ChordProBlock.Section).lines.map { (it as ChordProLine.Lyrics).text } })
    }

    @Test
    fun `a backing style has no chords to summarize`() {
        assertFalse(ChordProParser.summarize(style).hasChords)
    }

    @Test
    fun `only the song’s groove line is custom metadata - and only where the song is read whole`() {
        val text = "{x_campfire_groove: boom-chuck}\n$style\n{start_of_verse}\n{x_campfire_groove: folk}\nWords\n{end_of_verse}"
        assertEquals(mapOf("x_campfire_groove" to listOf("boom-chuck")), ChordProParser.parse(text).metadata.custom)
        // A summary reads no sections, so it cannot tell the song's line from a section's.
        assertEquals(emptyMap(), ChordProParser.summarize(text).metadata.custom)
    }

    @Test
    fun `a backing style in the header does not start the body for any reader`() {
        val text = "{title: Song}\n$style\n{transpose: 2}\n[G]Words"

        assertEquals(2, ChordProParser.parse(text).metadata.transpose)
        assertEquals(2, ChordProParser.summarize(text).metadata.transpose)
        assertEquals(2, ChordProParser.parseMetadata(text).transpose)
    }

    @Test
    fun `transposition and notation conversion leave a backing style as written`() {
        val text = "{x_campfire_groove: Am groove}\n$style\n[Am]Words"

        assertEquals("{x_campfire_groove: Am groove}\n$style\n[Bm]Words", ChordProTransposer.transposeText(text, 2))
        assertEquals("{x_campfire_groove: Am groove}\n$style\n[Lam]Words", ChordProNotation.convertText(text, ChordNotation.STANDARD, ChordNotation.LATIN))
    }

    @Test
    fun `prettify moves a backing style written in a paragraph to the top and closes the paragraph around it`() {
        val text = "{title: Song}\n{x_campfire_groove: Am groove}\n$style\n\n[C]One\n$style\n[D]Two\n"

        assertEquals("{title: Song}\n{x_campfire_groove: Am groove}\n\n$style\n\n$style\n\n[C]One\n[D]Two\n", ChordProPrettifier.prettify(text))
        assertEquals(1, ChordProParser.parse(ChordProPrettifier.prettify(text)).blocks.size)
    }
}
