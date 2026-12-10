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

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals

class SongGroovesTest {

    private val waltz = ChordProBacking.styleIn(
        listOf("{x_campfire_groove: name=\"Waltz\" time=\"3/4\"}", "{x_campfire_track: kick: x . .}").joinToString("\n"),
        "Waltz",
    )!!
    private val folk = ChordProBacking.styleIn(
        listOf("{x_campfire_groove: name=\"Folk\"}", "{x_campfire_track: kick: x . x .}").joinToString("\n"),
        "Folk",
    )!!
    private val builtIns: List<Pair<String, BackingStyle>> = listOf("folk" to folk, "waltz" to waltz)

    @Test
    fun `a song’s grooves are its blocks and the built-ins it names by id besides its own of the meter by name`() {
        val text = listOf(
            "{x_campfire_backing: Kick}",
            "{x_campfire_groove: name=\"Kick\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_groove: name=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_groove: name=\"Slow\" time=\"3/4\"}",
            "{x_campfire_track: pad: ~}",
            "{start_of_grid: label=\"Verse\" x_campfire_backing=\"folk\"}",
            "| C . . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        assertEquals(
            listOf(SongGroove(name = "folk", title = "Folk"), SongGroove(name = "Pad", title = "Pad")),
            songGroovesOf(text, builtIns, TimeSignature.COMMON_TIME),
        )
        assertEquals(listOf(SongGroove(name = "Slow", title = "Slow")), songGroovesOf(text, builtIns, TimeSignature(3, 4)))
    }

    @Test
    fun `the song’s own groove is named as the list names one and is none where the song plays the automatic style`() {
        assertEquals(SongGroove(name = "folk", title = "Folk"), songsGrooveOf("{x_campfire_backing: folk}\n", builtIns))
        assertEquals(null, songsGrooveOf("{title: Song}\n", builtIns))
    }

    @Test
    fun `a song with no groove of its own holds none to list`() {
        assertEquals(emptyList(), songGroovesOf("{start_of_grid}\n| C . . . |\n{end_of_grid}", builtIns, TimeSignature.COMMON_TIME))
    }

    @Test
    fun `a new groove takes its preset’s name unless the song holds one of it and else the first number free`() {
        assertEquals("Folk", numberedGrooveName("Folk", listOf("Rock")))
        assertEquals("Folk 2", numberedGrooveName("Folk", listOf("Folk")))
        assertEquals("Folk 4", numberedGrooveName("Folk", listOf("Folk", "Folk 2", "Folk 3")))
        assertEquals("Folk 2", numberedGrooveName("Folk", listOf("Folk", "Folk 3")))
    }
}
