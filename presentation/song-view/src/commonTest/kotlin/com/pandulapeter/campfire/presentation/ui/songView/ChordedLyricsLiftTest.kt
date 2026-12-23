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

    private fun lift(text: String, leading: Float = 4.6f) = chordedLyricsLift(text, fontSize = 16f, leading = leading)
}
