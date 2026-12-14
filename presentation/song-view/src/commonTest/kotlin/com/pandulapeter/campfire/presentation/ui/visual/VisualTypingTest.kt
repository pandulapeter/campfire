/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisualTypingTest {

    @Test
    fun `a letter typed into a run of the same letter is placed where the caret says`() {
        assertEquals(TypedEdit(0, 0, "a"), typedEditOf("aa", "aaa", caret = 1))
        assertEquals(TypedEdit(2, 2, "a"), typedEditOf("aa", "aaa", caret = 3))
    }

    @Test
    fun `a character taken is found by the caret`() {
        assertEquals(TypedEdit(0, 1, ""), typedEditOf("aab", "ab", caret = 0))
        assertEquals(TypedEdit(1, 2, ""), typedEditOf("abc", "ac", caret = 1))
    }

    @Test
    fun `a replacement is the range between what both texts start and end with`() {
        assertEquals(TypedEdit(6, 10, "ship"), typedEditOf("Paper boat here", "Paper ship here", caret = 10))
    }

    @Test
    fun `letters typed one after another and characters taken one after another are one run`() {
        assertTrue(continuesTyping(TypedEdit(3, 3, "a"), TypedEdit(4, 4, "b")))
        assertFalse(continuesTyping(TypedEdit(3, 3, "a"), TypedEdit(9, 9, "b")))
        assertTrue(continuesTyping(TypedEdit(4, 5, ""), TypedEdit(3, 4, "")))
        assertTrue(continuesTyping(TypedEdit(4, 5, ""), TypedEdit(4, 5, "")))
        assertFalse(continuesTyping(TypedEdit(3, 3, "a"), TypedEdit(3, 4, "")))
        assertFalse(continuesTyping(TypedEdit(3, 5, "xy"), TypedEdit(5, 5, "z")))
    }

    @Test
    fun `a line joins the lyric line or the stanza gap right above it only`() {
        val words = ChordProLine.Lyrics(text = "Words", chords = emptyList())
        val lines = listOf(SongBlockLine(3, words), SongBlockLine(4, words), SongBlockLine(5, null), SongBlockLine(6, words), SongBlockLine(8, words))
        assertNull(joinedLineOf(lines, 0))
        assertEquals(lines[0], joinedLineOf(lines, 1))
        assertEquals(lines[2], joinedLineOf(lines, 3))
        assertNull(joinedLineOf(lines, 4))
        val continued = SongBlockLine(2, words, isContinued = true, lastLine = 3)
        assertEquals(continued, joinedLineOf(listOf(continued, SongBlockLine(4, words)), 1))
    }
}
