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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProEmptyBlocksTest {

    private val newSong = "{title: Song}\n{artist: }\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_verse}\n\n{end_of_verse}\n"

    @Test
    fun `a new song’s empty verse is a block of no line`() {
        val block = ChordProSongBlocks.blocksOf(newSong).single()
        assertEquals(listOf(7, 7, 9), listOf(block.leadLine, block.firstLine, block.lastLine))
        assertEquals("verse", block.environment)
        assertEquals(SectionType.Verse, block.type)
        assertEquals(emptyList(), block.lines)
        assertEquals(emptyList(), block.pieces)
        assertNull(block.section)
        assertNull(block.recall)
        assertTrue(block.isLyricSection)
    }

    @Test
    fun `an empty section takes its place among the others and the parser still reads none of it`() {
        val text = "{start_of_verse}\nOne\n{end_of_verse}\n\n{start_of_chorus: Refrain}\n{end_of_chorus}\n\n{chorus}\n\n{start_of_bridge}\n\n\n" +
            "{start_of_verse}\nTwo\n{end_of_verse}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        assertEquals(listOf(0, null, null, null, 1), blocks.map { it.section })
        assertEquals(listOf(0, 4, 7, 9, 12), blocks.map { it.firstLine })
        assertEquals(listOf(2, 5, 7, 9, 14), blocks.map { it.lastLine })
        assertEquals("Refrain", blocks[1].label)
        assertEquals(blocks[2].recall, ChordProParser.parse(text).blocks.indexOfFirst { it is ChordProBlock.ChorusRecall })
        assertEquals(2, ChordProParser.parse(text).blocks.count { it is ChordProBlock.Section })
    }

    @Test
    fun `an environment holding only a comment or a tempo is an empty block too and one holding a recall is not`() {
        val text = "{start_of_verse}\n{comment: Soft}\n{tempo: 90}\n{end_of_verse}\n\n{start_of_chorus}\n{chorus}\n{end_of_chorus}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        assertEquals(listOf(0 to 3, 6 to 6), blocks.map { it.firstLine to it.lastLine })
        assertEquals(listOf(null, blocks[1].recall), listOf(blocks[0].recall, blocks[1].recall))
    }

    @Test
    fun `an empty environment left open ends at its last line that is not blank`() {
        val text = "{start_of_verse}\n\n{start_of_chorus}\nSing\n{end_of_chorus}"
        assertEquals(listOf(0 to 0, 2 to 4), ChordProSongBlocks.blocksOf(text).map { it.firstLine to it.lastLine })
        val moved = ChordProSongBlocks.withBlockMoved(text, block = 0, offset = 1)
        assertEquals("{start_of_chorus}\nSing\n{end_of_chorus}\n\n{start_of_verse}\n{end_of_verse}", moved)
    }

    @Test
    fun `an empty section is renamed duplicated moved and removed as any other`() {
        val text = "{title: S}\n\n{start_of_verse}\n\n{end_of_verse}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n"
        assertEquals(
            "{title: S}\n\n{start_of_bridge: Middle}\n\n{end_of_bridge}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n",
            ChordProSongBlocks.withBlockRenamed(text, block = 0, environment = "bridge", label = "Middle"),
        )
        assertEquals(
            "{title: S}\n\n{start_of_verse}\n\n{end_of_verse}\n\n{start_of_verse}\n\n{end_of_verse}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n",
            ChordProSongBlocks.withBlockDuplicated(text, block = 0),
        )
        assertEquals(
            "{title: S}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n\n{start_of_verse}\n\n{end_of_verse}\n",
            ChordProSongBlocks.withBlockMoved(text, block = 0, offset = 1),
        )
        assertEquals("{title: S}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n", ChordProSongBlocks.withBlockRemoved(text, block = 0))
    }

    @Test
    fun `an empty section holding an empty grid or tab ends at its own end line`() = listOf(
        "{start_of_grid}\n{end_of_grid}",
        "{start_of_tab-guitar}\n{end_of_tab}",
    ).forEach { inside ->
        val text = "{title: S}\n\n{start_of_verse}\n$inside\n{end_of_verse}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n"
        assertEquals(listOf(2 to 5, 7 to 9), ChordProSongBlocks.blocksOf(text).map { it.firstLine to it.lastLine })
        assertEquals("{title: S}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n", ChordProSongBlocks.withBlockRemoved(text, block = 0))
        assertEquals(
            "{title: S}\n\n{start_of_chorus}\nSing\n{end_of_chorus}\n\n{start_of_verse}\n$inside\n{end_of_verse}\n",
            ChordProSongBlocks.withBlockMoved(text, block = 0, offset = 1),
        )
    }

    @Test
    fun `a file written with CRLF reads its empty sections alike`() {
        assertEquals(listOf(7 to 9), ChordProSongBlocks.blocksOf(newSong.replace("\n", "\r\n")).map { it.firstLine to it.lastLine })
        assertEquals(listOf(7 to 9), ChordProSongBlocks.blocksOf(newSong.trimEnd()).map { it.firstLine to it.lastLine })
    }

    @Test
    fun `an empty song has no block`() {
        assertEquals(emptyList(), ChordProSongBlocks.blocksOf(""))
        assertEquals(emptyList(), ChordProSongBlocks.blocksOf("{title: Song}\n"))
    }

    @Test
    fun `a note in an environment with no lyric line is among its contents`() {
        val text = "{start_of_verse}\nOne\n{end_of_verse}\n\n{start_of_chorus}\n{comment: Sing it twice}\n{end_of_chorus}\n"
        val chorus = ChordProSongBlocks.blocksOf(text).last()
        assertEquals(listOf("Sing it twice"), chorus.contents.filterIsInstance<SongBlockContent.Comment>().map { it.text })
    }
}
