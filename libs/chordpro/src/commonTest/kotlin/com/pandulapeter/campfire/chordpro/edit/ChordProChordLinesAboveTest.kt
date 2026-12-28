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
    fun `a chord whose bracket stands over a word’s first letter goes before the word`() {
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

    private fun stroke(places: String) = "{x_campfire_mark: tool=\"pen\" color=\"red\" $places path=\"0 0\"}"

    @Test
    fun `strokes on the chords and on the words both stand above the line they are set into`() {
        val lyric = stroke("at=\"8\"")
        val later = "{x_campfire_mark: tool=\"stamp\" at=\"6\"}"
        val row = listOf(stroke("at=\"6\""), later, stroke("at=\"6\" to=\"13\" span=\"400\""), stroke("at=\"8\""), stroke("at=\"0\""), stroke("at=\"90\""))
        // Over the C at column 6 and the G at 16, which goes past the end of the words.
        val text = (listOf("One") + row + "      [C]       [G]" + lyric + "Hello <b>wor</b>" + "Two").joinToString("\n")
        val expected = listOf("One", stroke("at=\"6\""), later, stroke("at=\"6\" to=\"10\" span=\"400\""), stroke("at=\"8\""), stroke("at=\"0\""), stroke("at=\"10\""), lyric, "Hello [C]<b>wor</b> [G]", "Two")
        assertTrue(ChordProChordLinesAbove.hasChordLinesAbove(text))
        assertEquals(expected.joinToString("\n"), ChordProChordLinesAbove.merged(text))
        assertEquals(text.replace("\n", "\r\n").let(ChordProChordLinesAbove::merged), expected.joinToString("\r\n"))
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
    fun `a combining accent stays with its letter`() {
        assertEquals(
            "A\u0301rvi\u0301[Am]ztu\u030Bro\u030B tu\u0308ko\u0308[Dm]rfu\u0301ro\u0301ge\u0301p [E]",
            ChordProChordLinesAbove.merged("   [Am]      [Dm]     [E]\nA\u0301rvi\u0301ztu\u030Bro\u030B tu\u0308ko\u0308rfu\u0301ro\u0301ge\u0301p"),
        )
    }

    @Test
    fun `a niqqud takes no column of its own`() {
        assertEquals(
            "\u05E9\u05B8\u05C1\u05DC\u05D5\u05B9[Am]\u05DD \u05E2\u05B2\u05DC\u05B5\u05D9\u05DB\u05B6\u05DD [E]",
            ChordProChordLinesAbove.merged(
                "  [Am]   [E]\n\u05E9\u05B8\u05C1\u05DC\u05D5\u05B9\u05DD \u05E2\u05B2\u05DC\u05B5\u05D9\u05DB\u05B6\u05DD",
            ),
        )
    }

    @Test
    fun `an emoji takes two columns and is never split`() {
        assertEquals("ab[G]\uD83D\uDE00c", ChordProChordLinesAbove.merged("  [G]\nab\uD83D\uDE00c"))
        assertEquals("ab\uD83D\uDE00[G]c", ChordProChordLinesAbove.merged("   [G]\nab\uD83D\uDE00c"))
        assertEquals(
            "I \uD83D\uDE00 love[G] the sun[C] today",
            ChordProChordLinesAbove.merged("        [G]     [C]\nI \uD83D\uDE00 love the sun today"),
        )
        assertEquals("Hi \uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67 [G]there", ChordProChordLinesAbove.merged("      [G]\nHi \uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67 there"))
    }

    @Test
    fun `a syllable of any script takes the columns of its letters and is never split`() {
        assertEquals("[C]\u0924\u0941\u092E \u0939\u0940 \u0939\u094B [D]\u0926\u093F\u0932", ChordProChordLinesAbove.merged("[C]     [D]\n\u0924\u0941\u092E \u0939\u0940 \u0939\u094B \u0926\u093F\u0932"))
        assertEquals("\u0928\u092E[G]\u0938\u094D\u0924\u0947", ChordProChordLinesAbove.merged("  [G]\n\u0928\u092E\u0938\u094D\u0924\u0947"))
        assertEquals("\u6211[G]\u7231\u4F60", ChordProChordLinesAbove.merged("  [G]\n\u6211\u7231\u4F60"))
        assertEquals("\u0E23\u0E31\u0E01[G]\u0E40\u0E18\u0E2D", ChordProChordLinesAbove.merged(" [G]\n\u0E23\u0E31\u0E01\u0E40\u0E18\u0E2D"))
        // Thai's sara am is a spacing vowel a monospace display draws in a column of its own.
        assertEquals(
            "\u0E19\u0E49\u0E33\u0E43\u0E08[G]\u0E02\u0E2D\u0E07\u0E40\u0E18\u0E2D",
            ChordProChordLinesAbove.merged("   [G]\n\u0E19\u0E49\u0E33\u0E43\u0E08\u0E02\u0E2D\u0E07\u0E40\u0E18\u0E2D"),
        )
    }

    @Test
    fun `a chord never lands inside a markup tag`() {
        assertEquals("<b>Hello[G]</b> world", ChordProChordLinesAbove.merged("         [G]\n<b>Hello</b> world"))
        assertEquals("[G]<b>Hello[C]</b> world", ChordProChordLinesAbove.merged("   [G]   [C]\n<b>Hello</b> world"))
        assertEquals("[G]<b>Hel[C]lo</b> world", ChordProChordLinesAbove.merged("[G]  [C]\n<b>Hello</b> world"))
        assertEquals(
            "I [D]<span weight=\"bold\">wal[A]k</span> the line",
            ChordProChordLinesAbove.merged("  [D]                   [A]\nI <span weight=\"bold\">walk</span> the line"),
        )
    }

    @Test
    fun `a chord over a one-letter word in bold goes before its tag`() {
        assertEquals("[G]<b>I</b> love", ChordProChordLinesAbove.merged("   [G]\n<b>I</b> love"))
    }

    @Test
    fun `a chord never lands inside a character reference`() {
        assertEquals("Tom [G]&amp; Jerry", ChordProChordLinesAbove.merged("     [G]\nTom &amp; Jerry"))
    }

    @Test
    fun `an angle bracket that is no tag is counted as lyrics`() {
        assertEquals("<int[G]ro> [C]one", ChordProChordLinesAbove.merged("   [G]  [C]\n<intro> one"))
    }

    @Test
    fun `a tab is one column as the field draws it`() {
        assertEquals(
            "Th[C]ere [G]is a house in New Orleans",
            ChordProChordLinesAbove.merged("\t[C]\t\t[G]\nThere is a house in New Orleans"),
        )
        assertFalse(ChordProChordLinesAbove.hasChordLinesAbove("[Am]\t[F]\nThere is a house in New Orleans"))
    }

    @Test
    fun `every other byte of the text is kept`() {
        assertEquals("a\r\nHello [G]world\r\nb\r\n", ChordProChordLinesAbove.merged("a\r\n      [G]\r\nHello world\r\nb\r\n"))
    }

    @Test
    fun `a lyric going on in the next line or part of the one above keeps its chords above it`() {
        assertNull(ChordProChordLinesAbove.merged(" [Am]    [G]\nSing \\\n  the rest"))
        assertNull(ChordProChordLinesAbove.merged("Sing \\\n [Am]    [G]\nthe rest"))
    }

    @Test
    fun `a bracket the lyric leaves open stays one of its words`() {
        val merged = ChordProChordLinesAbove.merged("  [Am]     [G]\na [not closed")!!
        assertEquals("a [Am]&#91;not close[G]d", merged)
        val line = ChordProParser.parseLyrics(merged)
        assertEquals("a [not closed" to listOf("Am", "G"), line.text to line.chords.map { it.name })
    }
}
