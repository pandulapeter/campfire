/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProLyricEditsTest {

    private val song = "{title: Song}\n\n{start_of_verse}\n[G]Words go [C]here\n{end_of_verse}\n\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n"
    private val lyricLine = song.indexOf("[G]Words")

    /** [edits] following [song] typed into once at [at], so that the line there is the one its next edit is told in. */
    private fun followingAfterOneEdit(at: Int, edits: ChordProLyricEdits = ChordProLyricEdits()) = edits.apply {
        follow(song)
        follow(song.replaceRange(at, at, "x"))
    }

    private fun typed(at: Int, text: String) = song.replaceRange(at, at, "x").replaceRange(at + 1, at + 1, text)

    @Test
    fun `letters typed into a lyric line are lyric edits of that line after its first`() {
        val at = song.indexOf("go") + 2
        assertEquals(lyricLine, followingAfterOneEdit(at).follow(typed(at, "y")))
    }

    @Test
    fun `the first text and an unchanged text are no lyric edits`() {
        val edits = ChordProLyricEdits()
        assertNull(edits.follow(song))
        assertNull(edits.follow(song))
    }

    @Test
    fun `syntax typed into a lyric line is no lyric edit`() {
        val at = song.indexOf("go") + 2
        listOf("[", "]", "{", "#", "|", "\\", "-", "/", "\n").forEach { typed ->
            assertNull(followingAfterOneEdit(at).follow(typed(at, typed)), "Typing $typed was taken for a lyric edit.")
        }
    }

    @Test
    fun `typing inside a chord or a grid is no lyric edit`() {
        val chord = song.indexOf("[C]") + 1
        assertNull(followingAfterOneEdit(chord).follow(typed(chord, "m")))
        val bar = song.indexOf("| G") + 3
        assertNull(followingAfterOneEdit(bar).follow(typed(bar, "7")))
    }

    @Test
    fun `an edit leaving the line ending in a backslash or reaching another line is no lyric edit`() {
        val end = song.indexOf("here") + 4
        assertNull(followingAfterOneEdit(end).follow(typed(end, "\\")))
        val other = song.indexOf("{end_of_verse}")
        assertNull(followingAfterOneEdit(song.indexOf("go")).follow(typed(song.indexOf("go"), "").replaceRange(other + 1, other + 1, "y")))
    }
}
