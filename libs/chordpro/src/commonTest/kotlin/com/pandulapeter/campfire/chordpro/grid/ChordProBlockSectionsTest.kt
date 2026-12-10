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
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockSectionsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}",
        "{tempo: 100}",
        "",
        "{start_of_verse}",
        "[G]One",
        "{end_of_verse}",
        "",
        "{tempo: 80}",
        "{start_of_chorus}",
        "[C]Two",
        "{end_of_chorus}",
    )

    /** The tempo each block of [text] starts in, as the song is read line by line. */
    private fun tempos(text: String): List<Int?> {
        val lines = text.lines()
        var tempo = ChordProParser.parse(text).metadata.tempo
        var read = ChordProHeaderLayout.bodyStartIndex(lines)
        return ChordProSongBlocks.blocksOf(text).map { block ->
            while (read < block.firstLine) {
                if (ChordProSectionTimings.kindOf(lines[read]) == ChordProSectionTimings.Field.TEMPO) ChordProSectionTimings.valueOf(lines[read])?.let { tempo = it }
                read++
            }
            ChordProTempo.parse(tempo)
        }
    }

    @Test
    fun `a section inserted after a block lands before the next one’s tempo and leaves every tempo as it was`() {
        val inserted = ChordProBlockSections.withSectionInserted(song, after = 0, environment = "bridge", label = "Middle")!!
        assertEquals(
            text("{title: Song}", "{tempo: 100}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{start_of_bridge: Middle}", "{end_of_bridge}", "", "{tempo: 80}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}"),
            inserted.text,
        )
        assertEquals(listOf(1), inserted.blocks)
        assertEquals("Middle", ChordProSongBlocks.blocksOf(inserted.text)[1].label)
        assertEquals(listOf(100, 100, 80), tempos(inserted.text))
    }

    @Test
    fun `a section inserted after the last block ends the song`() {
        val inserted = ChordProBlockSections.withSectionInserted(song, after = 1, environment = "Outro", label = null)!!
        assertEquals(song + text("", "{start_of_outro}", "{end_of_outro}"), inserted.text)
        assertEquals(listOf(2), inserted.blocks)
        assertEquals(song.trimEnd() + "\n\n{start_of_outro}\n{end_of_outro}", ChordProBlockSections.withSectionInserted(song.trimEnd(), after = 1, environment = "outro", label = null)?.text)
    }

    @Test
    fun `a section inserted first opens the song’s body`() {
        val inserted = ChordProBlockSections.withSectionInserted(song, after = null, environment = "intro", label = null)!!
        assertEquals(text("{title: Song}", "{tempo: 100}", "", "{start_of_intro}", "{end_of_intro}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{tempo: 80}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}"), inserted.text)
        assertEquals(listOf(0), inserted.blocks)
        val tight = "{title: Song}\r\n[G]Paragraph line\r\n"
        assertEquals("{title: Song}\r\n\r\n{start_of_verse}\r\n{end_of_verse}\r\n\r\n[G]Paragraph line\r\n", ChordProBlockSections.withSectionInserted(tight, after = null, environment = "verse", label = null)?.text)
    }

    @Test
    fun `a section inserted after a paragraph is kept apart from what follows it`() {
        val paragraphs = text("Line A", "{comment: Chorus}", "Line B")
        assertEquals(text("Line A", "", "{start_of_verse}", "{end_of_verse}", "", "{comment: Chorus}", "Line B"), ChordProBlockSections.withSectionInserted(paragraphs, after = 0, environment = "verse", label = null)?.text)
    }

    @Test
    fun `a section inserted into a song with none follows its header`() {
        assertEquals("{start_of_verse}\n{end_of_verse}", ChordProBlockSections.withSectionInserted("", after = null, environment = "verse", label = null)?.text)
        assertEquals("{title: Song}\n\n{start_of_verse}\n{end_of_verse}\n", ChordProBlockSections.withSectionInserted("{title: Song}\n\n", after = null, environment = "verse", label = null)?.text)
        assertEquals(1, ChordProSongBlocks.blocksOf(ChordProBlockSections.withSectionInserted("{title: Song}\n", after = null, environment = "verse", label = null)!!.text).size)
    }

    @Test
    fun `an insertion naming no block or no environment does nothing`() {
        assertNull(ChordProBlockSections.withSectionInserted(song, after = 2, environment = "verse", label = null))
        assertNull(ChordProBlockSections.withSectionInserted(song, after = 0, environment = " {} ", label = null))
    }
}
