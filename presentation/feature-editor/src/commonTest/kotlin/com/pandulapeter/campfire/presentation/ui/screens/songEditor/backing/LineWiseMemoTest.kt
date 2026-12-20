/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import kotlin.test.Test
import kotlin.test.assertEquals

class LineWiseMemoTest {

    private val song = "{title: Song}\n{x_campfire_style: folk}\n\n{start_of_verse}\n[G]Words go here\nMore words\n{end_of_verse}\n"

    /** A rewrite like a built-in opened as a copy: its header's style line replaced, every other line kept. */
    private fun opened(text: String) = text.replace("{x_campfire_style: folk}", "{x_campfire_start_of_style: label=\"Folk\"}\n{x_campfire_end_of_style}")

    @Test
    fun `letters typed into a lyric line are rewritten once and answered as the rewrite would`() {
        var rewrites = 0
        val memo = LineWiseMemo { rewrites++; opened(it) }
        memo.of(song)
        listOf("t", "ty", "typ", "type", "typed").forEach { typed ->
            val text = song.replace("here", "here$typed")
            assertEquals(opened(text), memo.of(text))
        }
        // The first letter in a line finds which line its edits are in; the rest are answered from it.
        assertEquals(2, rewrites)
    }

    @Test
    fun `an edit of a directive or of the line the rewrite changes is rewritten again`() {
        var rewrites = 0
        val memo = LineWiseMemo { rewrites++; opened(it) }
        memo.of(song)
        val typed = song.replace("here", "heres")
        memo.of(typed)
        memo.of(typed.replace("heres", "heresy"))
        val directive = typed.replace("{title: Song}", "{title: Songs}")
        assertEquals(opened(directive), memo.of(directive))
        assertEquals(3, rewrites)
    }

    @Test
    fun `a rewrite that changes the line typed into is never answered from the last one`() {
        var rewrites = 0
        val upper = LineWiseMemo { rewrites++; it.uppercase() }
        upper.of(song)
        listOf("a", "ab").forEach { typed ->
            val text = song.replace("More words", "More words$typed")
            assertEquals(text.uppercase(), upper.of(text))
        }
        assertEquals(3, rewrites)
    }

    @Test
    fun `a new key is rewritten again`() {
        var rewrites = 0
        val memo = LineWiseMemo { rewrites++; opened(it) }
        memo.of(song, key = 1)
        memo.of(song, key = 2)
        assertEquals(2, rewrites)
    }

    @Test
    fun `an accidental sign typed into a lyric line and taken out again is answered as the file conversion would`() {
        val renderer = testSongRenderer()
        val toFile = { text: String -> renderer.fileTextOf(text, UserPreferences.Notation.STANDARD) }
        val memo = LineWiseMemo(toFile)
        val song = "{title: Mixed}\r\n{x_campfire_style: folk}\r\n[G]Line one\nLine [C]two B\r\nLine three\n"
        val sharp = song.replace("two B", "two B♯")
        listOf(song, song.replace("two B", "two Ba"), sharp, song).forEach { text ->
            // Whether a song spells its chords with signs is read from all of it, so a sign typed anywhere counts.
            assertEquals(toFile(text), memo.of(text), "Answered wrongly for:\n$text")
        }
    }
}
