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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProChordLinesAboveTest {

    /** A line of [chords], each `name to column`: the column its name starts over, as the eye lines it up. */
    private fun over(vararg chords: Pair<String, Int>) = buildString {
        chords.forEach { (name, column) ->
            append(" ".repeat(column - 1 - length))
            append("[$name]")
        }
    }

    @Test
    fun `chords spaced out over a lyric are set into it at their columns`() {
        val text = listOf(
            "{title: Belleza de cantina}",
            "",
            over("fa" to 10),
            "No te preocupes mi amor",
            over("lam" to 14),
            "Es verdad, la voy a ver",
            over("sib" to 33),
            "Es verdad que ella fue toda mi vida",
        ).joinToString("\n")

        assertTrue(ChordProChordLinesAbove.hasChordLinesAbove(text))
        assertEquals(
            "{title: Belleza de cantina}\n\nNo te preo[fa]cupes mi amor\nEs verdad, la [lam]voy a ver\nEs verdad que ella fue toda mi vi[sib]da",
            ChordProChordLinesAbove.merged(text),
        )
    }

    @Test
    fun `a chord whose bracket stands over a word's first letter goes before the word`() {
        assertEquals("[G]Hello [C]world", ChordProChordLinesAbove.merged("[G]  [C]\nHello world"))
        assertEquals("Hello [C]world", ChordProChordLinesAbove.merged("      [C]\nHello world"))
    }

    @Test
    fun `a chord whose bracket stands over a word of one letter goes before it`() {
        assertEquals("[G]I love yo[C]u so", ChordProChordLinesAbove.merged("[G]     [C]\nI love you so"))
        assertEquals("Yo [Am]y a mi amor", ChordProChordLinesAbove.merged("   [Am]\nYo y a mi amor"))
    }

    @Test
    fun `chords past the end of the lyric follow it a space apart`() {
        assertEquals("Hello [G] [C]", ChordProChordLinesAbove.merged("        [G]  [C]\nHello"))
    }

    @Test
    fun `several chords over one lyric keep their order`() {
        assertEquals("[G]Amazing [D]grace, how [G]sweet", ChordProChordLinesAbove.merged(over("G" to 1, "D" to 8, "G" to 19) + "\nAmazing grace, how sweet"))
    }

    @Test
    fun `an instrumental row of chords stays where it is`() {
        listOf(
            "[Am] [G]\nHello world",
            "[Am]\nHello world",
            "    [Am]\n\nHello world",
            "    [Am]\n{c: Chorus}",
            "    [Chorus]\nHello world",
            "    [Am] la\nHello world",
            "    [Am]\nHello [G]world",
            "{start_of_tab}\n    [Am]\ne|---0---|\n{end_of_tab}",
        ).forEach { text ->
            assertNull(ChordProChordLinesAbove.merged(text), text)
            assertFalse(ChordProChordLinesAbove.hasChordLinesAbove(text), text)
        }
    }

    @Test
    fun `every other byte of the text is kept`() {
        assertEquals("a\r\nHello [G]world\r\nb\r\n", ChordProChordLinesAbove.merged("a\r\n      [G]\r\nHello world\r\nb\r\n"))
    }
}
