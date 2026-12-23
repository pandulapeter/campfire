/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordedLyricsLiftTest {

    @Test
    fun `words are lifted towards their chords at every line spacing`() {
        listOf(0f, 4.6f, 14f).forEach { leading -> assertTrue(lift("Amazing grace", leading) > 0f) }
    }

    @Test
    fun `words in the Arabic script are lifted more than others`() {
        listOf("هر روز میبینم", "Oh هر روز").forEach { assertTrue(lift(it) > lift("Amazing grace")) }
        assertEquals(lift("Amazing grace"), lift("שלום"))
    }

    @Test
    fun `a wider line spacing lifts the words more but still sets them further from their chords`() {
        val growth = lift("Amazing grace", leading = 14f) - lift("Amazing grace", leading = 4f)
        assertTrue(growth > 0f)
        // Half of what the leading grows by is between a chord and its words.
        assertTrue(growth < 5f)
    }

    @Test
    fun `words are never pushed away from their chords`() = assertEquals(0f, lift("Amazing grace", leading = -100f))

    @Test
    fun `the light behind the words never reaches the names of the chords over them`() {
        listOf("Amazing grace", "هر روز میبینم").forEach { text ->
            listOf(0f, 4.6f, 14f).forEach { leading ->
                listOf(0f, 5f).forEach { distance ->
                    val lift = lift(text, leading)
                    val textHeight = 19f
                    val chordRow = textHeight + leading
                    val row = sungWordsRow(top = 100f, bottom = 100f + chordRow + distance + textHeight + leading, chordLineHeight = chordRow, lyricsLineHeight = textHeight + leading, lyricsLeading = leading, lift = lift)
                    assertTrue(row.start >= 100f + chordRow - leading / 2)
                    // The words themselves, from the top of their capitals down to their descenders, are in the light.
                    val words = 100f + chordRow + distance - lift
                    assertTrue(row.start <= words + 4f && row.endInclusive >= words + textHeight)
                }
            }
        }
    }

    private fun lift(text: String, leading: Float = 4.6f) = chordedLyricsLift(text, fontSize = 16f, leading = leading)
}
