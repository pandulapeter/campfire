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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NewGrooveTest {

    private val builtIn = ChordProBacking.stylesIn("{x_campfire_start_of_groove: label=\"Folk\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}").single()

    @Test
    fun `a song naming no groove gets the built-in as its own groove and names it`() {
        val written = newGrooveWritten("{title: Song}\n\nWords\n", builtIn)
        assertEquals(listOf("Folk"), ChordProBacking.stylesIn(written.text).map { it.name })
        assertTrue("x_campfire_backing: Folk" in written.text, written.text)
        assertEquals('\n', written.text[written.selectionStart])
        assertTrue(written.text.lastIndexOf('{', written.selectionStart).let { written.text.startsWith("{x_campfire_start_of_groove", it) })
    }

    @Test
    fun `a song that has the name already gets a new block under a free name and its own groove kept`() {
        val song = "{title: Song}\n{x_campfire_backing: Folk}\n{x_campfire_start_of_groove: label=\"Folk\" time=\"4/4\"}\n{x_campfire_track: bass: R . . .}\n\nWords\n"
        val written = newGrooveWritten(song, builtIn)
        val styles = ChordProBacking.stylesIn(written.text)
        assertEquals(setOf("Folk", "Folk 2"), styles.map { it.name }.toSet())
        assertEquals("bass", styles.single { it.name == "Folk" }.tracks.single().kind?.id)
        assertTrue("{x_campfire_backing: Folk}" in written.text)
    }
}
