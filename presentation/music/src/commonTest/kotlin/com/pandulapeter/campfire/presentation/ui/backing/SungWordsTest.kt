/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SungWordsTest {

    private val lines = listOf("One and two", "and three four", "(hum)", "five")

    private val text = listOf(
        "{title: Song}",
        "{start_of_intro}", "{start_of_grid}", "| C . . . | G . . . | Am . F . | C . . . |", "{end_of_grid}", "{end_of_intro}", "",
        "{start_of_verse}", "{x_campfire_over: Intro}", "[C]One and [G]two", "and [Am]three [F]four", "(hum)", "[C]five", "{end_of_verse}", "",
        "{start_of_chorus}", "{x_campfire_over: Intro}", "[D]Nothing alike", "{end_of_chorus}",
    ).joinToString("\n")

    /** The words heard at [beat] of the loop's bar [loopBar] of [text], in 4/4. */
    private fun wordsAt(loopBar: Int, beat: Int, text: String = this.text): SungWords? {
        val backing = songGridBackingOf(ChordProParser.parse(text), text, builtIns = emptyList(), tabs = null)!!
        return backing.sungLines.heardAt(backing.heardAt(loopBar)!!, beatFractionOf(beat, beats = 4))?.words
    }

    /** What [words] light of each of the verse's lines, as text. */
    private fun litOf(words: SungWords?) = lines.mapIndexed { index, line -> words?.rangeOn(index, line.length)?.let(line::substring) }

    @Test
    fun `the words heard run from the chord heard to the next one`() {
        assertEquals(listOf("One and ", null, null, null), litOf(wordsAt(loopBar = 4, beat = 0)))
    }

    @Test
    fun `a line’s words before its first chord go with the chord before`() {
        assertEquals(listOf("two", "and ", null, null), litOf(wordsAt(loopBar = 5, beat = 1)))
    }

    @Test
    fun `a line with no chord is sung over the chord before`() {
        assertEquals(listOf(null, "four", "(hum)", null), litOf(wordsAt(loopBar = 6, beat = 2)))
        assertEquals(listOf(null, null, null, "five"), litOf(wordsAt(loopBar = 7, beat = 0)))
    }

    @Test
    fun `a section whose chords do not match its grid lights no words`() {
        assertNull(wordsAt(loopBar = 8, beat = 0))
    }

    @Test
    fun `a chord the grid does not state again is sung over by the chord before it`() {
        val text = listOf(
            "{start_of_intro}", "{start_of_grid}", "| C . . . | G . . . |", "{end_of_grid}", "{end_of_intro}", "",
            "{start_of_verse}", "{x_campfire_over: Intro}", "[C]one [C]more [G]then", "{end_of_verse}",
        ).joinToString("\n")
        val words = wordsAt(loopBar = 2, beat = 0, text = text)!!
        assertEquals("one more ", words.rangeOn(line = 0, length = 13)?.let("one more then"::substring))
    }

    @Test
    fun `a drawing that moves the chords places the words with them`() {
        val words = SungWords(from = SungWordPlace(line = 0, chord = 1, position = 8), until = SungWordPlace(line = 1, chord = 0, position = 4), color = null)
        assertEquals(10 until 20, words.rangeOn(line = 0, length = 20) { it.position + 2 })
        assertEquals(0 until 6, words.rangeOn(line = 1, length = 20) { it.position + 2 })
        assertNull(words.rangeOn(line = 2, length = 20))
    }
}
