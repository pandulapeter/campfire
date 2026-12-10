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

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Comment
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Kind
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Line
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Other
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProBlockContentsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{start_of_verse: One}", // 0
        "[G]First", // 1
        "{ci: Softly}", // 2
        "{start_of_tab}", // 3
        "e|--0--|", // 4
        "", // 5
        "B|--1--|", // 6
        "{end_of_tab}", // 7
        "{start_of_abc}", // 8
        "X:1", // 9
        "{end_of_abc}", // 10
        "{image: a.png}", // 11
        "{define: X base-fret 1 frets 0 0 0 0 0 0}", // 12
        "{transpose: 2}", // 13
        "", // 14
        "[C]Second \\", // 15
        "  part", // 16
        "{end_of_verse}", // 17
        "{tempo: 90}", // 18
        "{comment: Chorus}", // 19
        "Sing", // 20
        "{cb: Loud}", // 21
        "{start_of_grid}", // 22
        "| G |", // 23
        "{end_of_grid}", // 24
        "{chorus}", // 25
    )

    @Test
    fun `a block names everything it holds in order with its lines kept apart`() {
        val blocks = ChordProSongBlocks.blocksOf(song)
        assertEquals(
            listOf(
                Line(0, 1, 1),
                Comment("Softly", CommentStyle.ITALIC, 2, 2),
                Other(Kind.TAB, 3, 7),
                Other(Kind.SHEET_MUSIC, 8, 10),
                Other(Kind.PICTURE, 11, 11),
                Other(Kind.OTHER, 12, 13),
                Line(1, 14, 14),
                Line(2, 15, 16),
            ),
            blocks[0].contents,
        )
        assertEquals(listOf("First", null, "Second part"), blocks[0].lines.map { it.lyrics?.text })
        assertEquals(listOf(Line(0, 20, 20), Comment("Loud", CommentStyle.BOX, 21, 21), Other(Kind.GRID, 22, 24)), blocks[1].contents)
        assertEquals(emptyList(), blocks[2].contents)
    }

    @Test
    fun `a paragraph names its comments and a block of notation names its lines alone`() {
        assertEquals(listOf(Line(0, 0, 0), Comment("Note", CommentStyle.PLAIN, 1, 1), Line(1, 2, 2)), ChordProSongBlocks.blocksOf(text("One", "{highlight: Note}", "Two")).single().contents)
        assertEquals(listOf(Other(Kind.SHEET_MUSIC, 1, 1)), ChordProSongBlocks.blocksOf(text("{start_of_abc}", "X:1", "{end_of_abc}")).single().contents)
    }

    @Test
    fun `a line is never joined across what the block holds`() {
        assertEquals(song, ChordProLyricWords.withLineJoined(song, line = 3))
        assertEquals(song, ChordProLyricWords.withLineJoined(song, line = 15))
    }

    @Test
    fun `a section’s own sung-over and groove lines are never among what it holds`() {
        val inside = ChordProSongBlocks.blocksOf(text("{start_of_verse}", "{x_campfire_over: Verse 1}", "{x_campfire_groove: Folk}", "[G]Words", "{end_of_verse}"))
        assertEquals(listOf(Line(0, 3, 3)), inside.single().contents)
        val heading = ChordProSongBlocks.blocksOf(text("{x_campfire_over: Verse 1}", "{x_campfire_groove: Folk}", "{start_of_verse}", "[G]Words", "{end_of_verse}"))
        assertEquals(listOf(Line(0, 3, 3)), heading.single().contents)
        val other = ChordProSongBlocks.blocksOf(text("{start_of_verse}", "{x_foo: bar}", "[G]Words", "{end_of_verse}"))
        assertEquals(listOf(Other(Kind.OTHER, 1, 1), Line(0, 2, 2)), other.single().contents)
    }
}
