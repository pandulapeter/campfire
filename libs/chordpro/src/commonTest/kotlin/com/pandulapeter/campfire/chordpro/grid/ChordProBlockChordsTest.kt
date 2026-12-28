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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockChordsTest {

    private fun song(vararg target: String) = listOf("{start_of_verse}", "[G]Amazing [C]grace how [G]swe[D]et", "", "[Em]The sound [C]that saved", "{end_of_verse}", "", "{start_of_verse}", *target, "{end_of_verse}", "{chorus}").joinToString("\n", postfix = "\n")

    private fun copied(vararg target: String, source: Int = 0, to: Int = 1) =
        ChordProBlockChords.withChordsCopied(song(*target), source, to)?.lines()?.subList(7, 7 + target.size)

    @Test
    fun `each chord starts on the word with the source’s word index and keeps its place inside it`() {
        assertEquals(listOf("[G]Twas [C]grace that [G]tau[D]ght", "", "[Em]And grace [C]my fears"), copied("Twas grace that taught", "", "And grace my fears"))
    }

    @Test
    fun `a chord one letter into a word keeps its place only over the same word`() {
        val text = "{start_of_verse}\nA[G]mazing g[C]race\n{end_of_verse}\n\n{start_of_verse}\nAmazing when\n{end_of_verse}\n"
        assertEquals("A[G]mazing [C]when", ChordProBlockChords.withChordsCopied(text, source = 0, target = 1)?.lines()?.get(5))
    }

    @Test
    fun `a target line’s chords are replaced but its annotations stay`() {
        assertEquals(listOf("[*Softly][G]Twas [C]grace that [G]tau[D]ght"), copied("[*Softly][A]Twas grace [B]that taught"))
        assertEquals("[G]One [C]two [*loud][G]thr[D]ee", copied("[E]One two [*loud]three")!![0])
    }

    @Test
    fun `a short word or a short line takes the chords on its start and its last word without two on one character`() {
        assertEquals(listOf("[G]Go [C]on [G]b[D]y"), copied("Go on by"))
        assertEquals(listOf("[G]Go [C]o[G]n[D]"), copied("Go on"))
    }

    @Test
    fun `lines past the source’s keep their chords and a continued line keeps its own`() {
        assertEquals(listOf("[G]Twas [C]g[G]ra[D]ce", "", "[Em]And grace [C]my", "[F]Still"), copied("Twas grace", "", "And grace my", "[F]Still"))
        assertNull(copied("[F]Once \\", "  more"))
    }

    @Test
    fun `chords are never copied from or to a recall the same block or nothing`() {
        assertNull(ChordProBlockChords.withChordsCopied(song("A"), source = 0, target = 2))
        assertNull(ChordProBlockChords.withChordsCopied(song("A"), source = 0, target = 0))
        assertNull(ChordProBlockChords.withChordsCopied(song("A"), source = 0, target = 5))
        assertNull(ChordProBlockChords.withChordsCopied(song("[G]Amazing [C]grace how [G]swe[D]et"), source = 0, target = 1))
    }

    /** The lines of a verse of [target] given the chords of one of [source]. */
    private fun given(source: List<String>, vararg target: String): List<String>? {
        val text = (listOf("{start_of_verse}") + source + listOf("{end_of_verse}", "", "{start_of_verse}") + target + "{end_of_verse}").joinToString("\n")
        return ChordProBlockChords.withChordsCopied(text, source = 0, target = 1)?.lines()?.drop(source.size + 4)
    }

    @Test
    fun `a chord row holding marks stays a row and every line below it gets its own chords`() {
        val source = listOf("[Am]Some [G]words", "[F]more [C]words")
        assertEquals(listOf("| [Am] [G] . . . |", "[F]Sing [C]this line", "and that line", "{end_of_verse}"), given(source, "| [D] . . . |", "Sing this line", "and that line"))
        assertEquals(listOf("[F]Sing this line", "| [*riff] [Am] . [G] |", "{end_of_verse}"), given(listOf("[F]One", "[Am]Some [G]words"), "Sing this line", "| [*riff] [D] . [E] [A] |"))
        assertEquals(listOf("[Am]Sing [G]this", "| [D] . |", "{end_of_verse}"), given(listOf("[Am]Some [G]words", "no chords"), "Sing this", "| [D] . |"))
    }

    @Test
    fun `a row of chords alone keeps its strokes and is never left blank`() {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0 9 9\"}"
        assertEquals(listOf(stroke, "[F] [C]", "Sing", "{end_of_verse}"), given(listOf("[F]more [C]words"), stroke, "[Am] [G]", "Sing"))
        assertEquals(listOf(stroke, "[Am] [G]", "[F]Sing", "{end_of_verse}"), given(listOf("no chords", "[F]more"), stroke, "[Am] [G]", "Sing"))
    }
}
