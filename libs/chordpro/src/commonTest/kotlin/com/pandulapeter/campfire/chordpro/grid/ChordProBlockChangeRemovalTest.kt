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
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change.Setting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockChangeRemovalTest {

    /** A verse of [lines], its start line standing before them. */
    private fun text(vararg lines: String) = lines.joinToString("\n", prefix = "{start_of_verse}\n", postfix = "\n{end_of_verse}\n")

    /** [text] without the change on the line [line] of its verse. */
    private fun removed(text: String, line: Int): String? {
        val change = ChordProSongBlocks.blocksOf(text).flatMap { it.contents }.filterIsInstance<Change>().single { it.line == line + 1 }
        return ChordProBlockChanges.withChangeRemoved(text, change)
    }

    @Test
    fun `a colour removed takes the end that gives back the colour before it`() {
        assertEquals(
            text("{chordcolour: red}", "And the [G]light", "{chordcolour}"),
            removed(text("{textcolour: green}", "{chordcolour: red}", "And the [G]light", "{chordcolour}", "{textcolour}"), line = 0),
        )
        assertEquals(
            text("{textcolour: blue}", "a", "b", "c"),
            removed(text("{textcolour: blue}", "a", "{textcolour: green}", "b", "{textcolour: blue}", "c"), line = 2),
        )
    }

    @Test
    fun `a colour written inside another and removed takes the end giving the outer one back`() {
        val song = text("{textcolour: green}", "a", "b", "c", "{textcolour}")
        val colored = ChordProBlockChanges.withLinesColored(song, 3..3, Setting.TEXT_COLOR, "red")!!.text
        assertEquals(text("{textcolour: green}", "a", "{textcolour: red}", "b", "{textcolour: green}", "c", "{textcolour}"), colored)
        assertEquals(song, removed(colored, line = 2))
        assertEquals(text("a", "{textcolour: red}", "b", "{textcolour: green}", "c", "{textcolour}"), removed(colored, line = 0))
    }

    @Test
    fun `a colour removed inside another keeps the end as the outer one’s`() {
        assertEquals(
            text("{textcolour: green}", "a", "b", "{textcolour}"),
            removed(text("{textcolour: green}", "a", "{textcolour: red}", "b", "{textcolour}"), line = 2),
        )
    }

    @Test
    fun `a colour’s end or a tempo removed takes its own line alone`() {
        val song = text("a", "{textcolour: green}", "b", "{textcolour}", "{tempo: 90}", "c", "{textcolour}", "{tempo: 100}")
        assertEquals(text("a", "{textcolour: green}", "b", "{tempo: 90}", "c", "{textcolour}", "{tempo: 100}"), removed(song, line = 3))
        assertEquals(text("a", "{textcolour: green}", "b", "{textcolour}", "c", "{textcolour}", "{tempo: 100}"), removed(song, line = 4))
    }

    @Test
    fun `a colour for an instrument is taken out alone and passed over on the way to an end`() {
        assertEquals(text("a", "{textcolour}", "b"), removed(text("{textcolour-guitar: green}", "a", "{textcolour}", "b"), line = 0))
        assertEquals(
            text("a", "{textcolour-guitar: blue}", "b", "c"),
            removed(text("{textcolour: green}", "a", "{textcolour-guitar: blue}", "b", "{textcolour}", "c"), line = 0),
        )
    }

    @Test
    fun `a line that is no such change is left alone`() {
        assertNull(ChordProBlockChanges.withChangeRemoved(text("a", "{textcolour: green}", "b"), Change(Setting.TEXT_COLOR, "green", 1, 1)))
    }
}
