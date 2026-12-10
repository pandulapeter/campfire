/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import kotlin.test.Test
import kotlin.test.assertEquals

class GroovePlayersTest {

    @Test
    fun `the lyric sections played over a hidden grid are named once each in the order they play`() {
        assertEquals(
            listOf(GroovePlayer("Verse 1", 0), GroovePlayer("Chorus", 0)),
            groovePlayersOf(BackingDraftReading(SONG), groove = PAD, builtIns = emptyList()),
        )
    }

    @Test
    fun `an unlabelled grid playing the song’s groove is named by its number among the grids`() {
        assertEquals(listOf(GroovePlayer(null, 2)), groovePlayersOf(BackingDraftReading(SONG), groove = "Song groove", builtIns = emptyList()))
    }

    @Test
    fun `a groove no part plays names none`() {
        assertEquals(emptyList(), groovePlayersOf(BackingDraftReading(SONG), groove = "Unplayed", builtIns = emptyList()))
    }

    private companion object {
        const val PAD = "Pad"
        val SONG = """
            {title: Players}
            {x_campfire_groove: Song groove}
            {x_campfire_start_of_groove: label="Song groove"}
            {x_campfire_track: bass: R . . .}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="$PAD"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="Unplayed"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_groove}

            {start_of_grid: label="Verse"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: Verse 1}
            {x_campfire_over: Verse}
            {x_campfire_groove: $PAD}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}

            {start_of_chorus: Chorus}
            {x_campfire_over: Verse}
            {x_campfire_groove: $PAD}
            [G]That saved a [C]wretch like me
            {end_of_chorus}

            {chorus}

            {start_of_grid}
            | D . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
