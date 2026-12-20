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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProTypedEditTest {

    /** [raw] with each of [typed] put in at [start], each after the one before it, checked to be the line the field then draws. */
    private fun typed(raw: String, start: Int, vararg typed: String): String {
        var written = raw
        var drawn = ChordProParser.parseLyrics(raw)
        var place = ChordProTypingPlace(position = start, chordsBefore = 0, bracketAt = null)
        typed.forEach { words ->
            val change = ChordProTypedEdit.of(drawn, place.position, place.position, words, place) { name -> name.takeIf { ChordProChords.parse(it) != null } }
            written = ChordProLyricWords.withWordsEdited(written, line = 0, change.edit)
            drawn = ChordProLyricWords.lyricsEdited(drawn, change.edit)
            place = change.place
            assertEquals(ChordProParser.parseLyrics(written), drawn, written)
        }
        return written
    }

    @Test
    fun `brackets around no chord are left out`() {
        assertEquals("[G]Paper my boat", typed("[G]Paper boat", 6, "[my] "))
        assertEquals("[G]Paper my boat", typed("[G]Paper boat", 6, "[]m]y", "[ "))
    }

    @Test
    fun `a chord is made whichever of its letters come with a bracket`() {
        listOf(arrayOf("[Am7]"), arrayOf("[", "A", "m7", "]"), arrayOf("[A", "m7]"), arrayOf("[[Am7", "]")).forEach {
            assertEquals("[G]Paper [Am7]boat", typed("[G]Paper boat", 6, *it))
        }
    }

    @Test
    fun `chords typed at one place keep the order they were typed in`() {
        assertEquals("[C][Am]my [G]boat", typed("[G]boat", 0, "[C]", "[A", "m]", "my "))
        assertEquals("[C]a[Am]b[D][G]boat", typed("[G]boat", 0, "[C]a[Am]b[D]"))
    }

    @Test
    fun `a chord typed after a bracket nothing closes leaves it one of the words`() {
        assertEquals("Oh &#91;my [Am]boat", typed("Oh [my boat", 7, "[Am]"))
    }

    @Test
    fun `characters written as references keep the chords typed among them in place`() {
        assertEquals("&lt;b>[Am]&amp;amp;[C]x", typed("x", 0, "<b>[Am]&amp;[C]"))
    }
}
