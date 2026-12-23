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

import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Comment
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Kind
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Other
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A song of no section and no recall: what its body holds is one block, so that the Visual pane shows and edits it. */
class ChordProLooseBlockTest {

    private val picture = "{title: Song}\n\n{image: src=\"page.jpg\"}\n"
    private val several = "{title: Song}\n\n{comment: Slowly}\n{image: src=\"one.jpg\"}\n\n{image: src=\"two.jpg\"}\n"

    @Test
    fun `a picture alone in its song is a block holding it`() {
        val block = ChordProSongBlocks.blocksOf(picture).single()
        assertTrue(block.isLoose)
        assertEquals(listOf(2, 2, 2), listOf(block.leadLine, block.firstLine, block.lastLine))
        assertEquals(Kind.PICTURE, (block.contents.single() as Other).kind)
    }

    @Test
    fun `everything a song of no part holds is in its one block in order`() {
        val text = several + "\n{new_page}\n{tempo: 90}\n# mine\n{start_of_tab}\n{end_of_tab}\n"
        val contents = ChordProSongBlocks.blocksOf(text).single().contents
        assertEquals("Slowly", (contents[0] as Comment).text)
        assertEquals(listOf(Kind.PICTURE, Kind.PICTURE, Kind.OTHER), contents.subList(1, 4).map { (it as Other).kind })
        assertEquals("90", (contents[4] as Change).value)
        assertEquals(listOf(Kind.OTHER, Kind.TAB), contents.subList(5, 7).map { (it as Other).kind })
    }

    @Test
    fun `an empty grid or tab or tune alone in its song is a block and one of words or bars is its section`() {
        listOf("grid", "tab", "abc").forEach { environment ->
            val block = ChordProSongBlocks.blocksOf("{title: Song}\n\n{start_of_$environment}\n{end_of_$environment}\n").single()
            assertEquals(1, block.contents.size, environment)
        }
        listOf("grid" to "| C . . . |", "tab" to "e|--0--|", "abc" to "X:1\nK:C\nCDEF|").forEach { (environment, lines) ->
            val block = ChordProSongBlocks.blocksOf("{title: Song}\n\n{start_of_$environment}\n$lines\n{end_of_$environment}\n").single()
            assertEquals(0, block.section, environment)
        }
    }

    @Test
    fun `a song of a backing style alone has no block and one holding a picture too has it alone`() {
        val style = "{title: Song}\n\n{x_campfire_style: Mine}\n{x_campfire_track: drums | x... |}\n"
        assertEquals(emptyList(), ChordProSongBlocks.blocksOf(style))
        assertEquals(1, ChordProSongBlocks.blocksOf(style + "\n{image: src=\"page.jpg\"}\n").single().contents.size)
    }

    @Test
    fun `a chord diagram and a note for some players right under the header are shown alone and before a section`() {
        val lines = listOf("{chord: Am}", "{comment-guitar: Capo 2}")
        val header = "{title: Song}\n{key: C}\n"
        (lines.map { listOf(it) } + listOf(lines)).forEach { shown ->
            val alone = header + shown.joinToString("\n")
            assertEquals(shown.size, ChordProSongBlocks.blocksOf(alone).single().contents.size, alone)
            val led = ChordProSongBlocks.blocksOf("$alone\n{start_of_verse}\nOne\n{end_of_verse}\n").single()
            assertEquals(listOf(2, 2 + shown.size), listOf(led.leadLine, led.firstLine), alone)
            assertEquals(shown.size + 1, led.contents.size, alone)
        }
        assertEquals(1, ChordProSongBlocks.blocksOf("{chord: Am}\n{key: C}\n{start_of_verse}\nOne\n{end_of_verse}\n").single().contents.size)
    }

    @Test
    fun `a loose block is none once the song has a part which then holds what it held`() {
        val verse = "$picture\n{start_of_verse}\nOne\n{end_of_verse}\n"
        assertEquals(2, ChordProSongBlocks.blocksOf(verse).single().leadLine)
    }

    @Test
    fun `a section added after a picture alone in its song is the block it says it added`() {
        val added = assertNotNull(ChordProBlockSections.withSectionInserted(picture, after = 0, environment = "verse", label = null))
        assertEquals("$picture\n{start_of_verse}\n{end_of_verse}\n", added.text)
        assertEquals(listOf(0), added.blocks)
        assertEquals("verse", ChordProSongBlocks.blocksOf(added.text).single().environment)
    }

    @Test
    fun `a section added before a picture alone in its song is the block it says it added`() {
        val added = assertNotNull(ChordProBlockSections.withSectionInserted(picture, after = null, environment = "verse", label = null))
        assertEquals("{title: Song}\n\n{start_of_verse}\n{end_of_verse}\n\n{image: src=\"page.jpg\"}\n", added.text)
        assertEquals(listOf(0), added.blocks)
        assertEquals(Kind.PICTURE, (ChordProSongBlocks.blocksOf(added.text).single().contents.single() as Other).kind)
    }

    @Test
    fun `a line is typed beside what a song of no part holds and never inside it`() {
        assertEquals("$picture\nWords".replace("\n\nWords", "\nWords\n"), ChordProBlockLines.withLinesAdded(picture, block = 0, before = 3, lines = listOf("Words"), isChordPro = false)?.text)
        val tab = "{title: Song}\n\n{start_of_tab}\n{end_of_tab}\n"
        assertNull(ChordProBlockLines.withLinesAdded(tab, block = 0, before = 3, lines = listOf("Words"), isChordPro = false))
    }

    @Test
    fun `what a song of no part holds moves past what stands beside it and is removed alone`() {
        val moved = assertNotNull(ChordProBlockItems.withItemMoved(several, 5..5, isUp = true))
        assertEquals("{title: Song}\n\n{comment: Slowly}\n{image: src=\"two.jpg\"}\n{image: src=\"one.jpg\"}\n", moved.text)
        assertEquals("{title: Song}\n\n{comment: Slowly}\n\n{image: src=\"two.jpg\"}\n", ChordProBlockItems.withItemRemoved(several, 3..3))
        assertEquals(emptyList(), ChordProSongBlocks.blocksOf(assertNotNull(ChordProBlockItems.withItemRemoved(picture, 2..2))))
    }

    @Test
    fun `a pasted text of a note alone adds no section`() {
        assertNull(ChordProBlockSections.withFragmentAdded("{title: Song}\n\nOne\n", after = 0, fragment = "{comment: Slowly}"))
    }
}
