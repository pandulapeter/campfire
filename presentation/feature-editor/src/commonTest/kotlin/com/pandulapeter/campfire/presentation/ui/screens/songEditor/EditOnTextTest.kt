/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EditOnTextTest {

    @Test
    fun `a line starts after as many line breaks of any kind`() {
        val text = "{title: A}\r\n[G]One\rTwo\nThree"
        assertEquals(0, ChordProLineOffsets.lineStartOf(text, 0))
        assertEquals(12, ChordProLineOffsets.lineStartOf(text, 1))
        assertEquals(19, ChordProLineOffsets.lineStartOf(text, 2))
        assertEquals(23, ChordProLineOffsets.lineStartOf(text, 3))
    }

    @Test
    fun `a line of a draft holding a copy of a built in groove is the field’s line holding its id`() {
        val field = "{title: Riff}\n{x_campfire_groove: folk}\n\n{start_of_verse}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{end_of_verse}\n"
        val folk = BackingStyle(
            name = "Folk",
            tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false)))))),
        )
        val draft = SongBackingText.openedTextOf(field, listOf("folk" to folk), startingChart = emptyList())
        val tab = draft.lines().indexOf("{start_of_tab}")
        assertTrue(tab > 4, draft)
        assertEquals(4, fieldLineOf(draft, field, tab))
        assertEquals(4, fieldLineOf(field, field, 4))
    }

    @Test
    fun `a line past the text is its end`() {
        assertEquals(7, ChordProLineOffsets.lineStartOf("One\nTwo", 5))
    }
}
