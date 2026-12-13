/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditorPlayersTest {

    private val song = "{title: Song}\n{comment-guitar!: Softly}\n{start_of_verse-ukulele}\n[C]Words\n{end_of_verse}\nLoose words"

    @Test
    fun `the menu acts on the directive at the caret with the selector it has`() {
        assertEquals(PlayersLine(line = 1, selector = "guitar!"), playersLineAt(song, song.indexOf("Softly")))
        assertEquals(PlayersLine(line = 0, selector = null), playersLineAt(song, 0))
    }

    @Test
    fun `the menu acts on the start of the section the caret stands in`() {
        assertEquals(PlayersLine(line = 2, selector = "ukulele"), playersLineAt(song, song.indexOf("Words")))
        assertEquals(PlayersLine(line = 2, selector = "ukulele"), playersLineAt(song, song.indexOf("{end_of_verse}")))
    }

    @Test
    fun `the menu acts on nothing outside a section`() {
        assertNull(playersLineAt(song, song.length))
        assertNull(playersWritten(song, song.length, "guitar"))
    }

    @Test
    fun `a pick replaces the selector written and any instrument takes it off`() {
        assertEquals(song.replace("{comment-guitar!:", "{comment-ukulele:"), playersWritten(song, song.indexOf("Softly"), "ukulele"))
        assertEquals(song.replace("{start_of_verse-ukulele}", "{start_of_verse}"), playersWritten(song, song.indexOf("Words"), null))
    }
}
