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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongGroovesTest {

    private val waltz = ChordProBacking.styleIn(
        listOf("{x_campfire_start_of_groove: label=\"Waltz\" time=\"3/4\"}", "{x_campfire_track: kick: x . .}").joinToString("\n"),
        "Waltz",
    )!!
    private val folk = ChordProBacking.styleIn(
        listOf("{x_campfire_start_of_groove: label=\"Folk\"}", "{x_campfire_track: kick: x . x .}").joinToString("\n"),
        "Folk",
    )!!
    private val builtIns: List<Pair<String, BackingStyle>> = listOf("folk" to folk, "waltz" to waltz)

    @Test
    fun `a song’s grooves are its blocks and the built-ins it names by id besides its own of the meter by name`() {
        val text = listOf(
            "{x_campfire_groove: Kick}",
            "{x_campfire_start_of_groove: label=\"Kick\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_groove}",
            "{x_campfire_start_of_groove: label=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_groove}",
            "{x_campfire_start_of_groove: label=\"Slow\" time=\"3/4\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_groove}",
            "{start_of_grid: label=\"Verse\"}", "{x_campfire_groove: folk}",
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
        assertEquals(SongGroove(name = "folk", title = "Folk"), songsGrooveOf("{x_campfire_groove: folk}\n", builtIns))
        assertEquals(null, songsGrooveOf("{title: Song}\n", builtIns))
    }

    @Test
    fun `a song with no groove of its own holds none to list`() {
        assertEquals(emptyList(), songGroovesOf("{start_of_grid}\n| C . . . |\n{end_of_grid}", builtIns, TimeSignature.COMMON_TIME))
    }

    @Test
    fun `a new groove takes its starting point’s name unless the song holds one of it and else the first number free`() {
        assertEquals("Folk", numberedGrooveName("Folk", listOf("Rock")))
        assertEquals("Folk 2", numberedGrooveName("Folk", listOf("Folk")))
        assertEquals("Folk 4", numberedGrooveName("Folk", listOf("Folk", "Folk 2", "Folk 3")))
        assertEquals("Folk 2", numberedGrooveName("Folk", listOf("Folk", "Folk 3")))
        assertEquals("None 2", numberedGrooveName("None", emptyList()))
    }

    @Test
    fun `a groove renamed is renamed in its block and every grid and sung section naming it`() {
        val text = listOf(
            "{x_campfire_groove: Pad}",
            "{x_campfire_start_of_groove: label=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_groove}",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_groove: Pad}",
            "| C . . . |",
            "{end_of_grid}",
            "{x_campfire_over: label=\"Intro\"}", "{x_campfire_groove: Pad}",
            "[C]Words",
        ).joinToString("\n")
        val renamed = withGrooveRenamed(text, from = "Pad", name = "Strings", builtIns = builtIns)
        assertEquals(setOf("Strings"), BackingDraftReading(renamed).referencedGrooves)
        assertEquals("Strings", ChordProBacking.stylesIn(renamed).single().name)
        assertFalse("Pad" in renamed)
    }

    @Test
    fun `a groove cannot take a blank name or one another groove of the song holds`() {
        val text = listOf(
            "{x_campfire_groove: Pad}",
            "{x_campfire_start_of_groove: label=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_groove}",
            "{x_campfire_start_of_groove: label=\"Kick\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_groove}",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_groove: folk}",
            "| C . . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        assertFalse(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = " ", builtIns = builtIns))
        assertFalse(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = "none", builtIns = emptyList()))
        assertFalse(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = "Kick", builtIns = builtIns))
        assertFalse(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = "folk", builtIns = builtIns))
        assertTrue(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = "Pad", builtIns = builtIns))
        assertTrue(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = "kick", builtIns = builtIns))
        // The section's built-in is shown as Folk, its title.
        assertFalse(isGrooveNameFree(BackingDraftReading(text), from = "Pad", name = "Folk", builtIns = builtIns))
        assertEquals(text, withGrooveRenamed(text, from = "Pad", name = "Kick", builtIns = builtIns))
    }

    @Test
    fun `a built in the song names by id alone becomes a block of its own once renamed`() {
        val text = listOf("{x_campfire_groove: folk}", "{start_of_grid}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val renamed = withGrooveRenamed(text, from = "folk", name = "My folk", builtIns = builtIns)
        assertEquals("My folk", BackingDraftReading(renamed).style?.name)
        assertEquals(folk.tracks, ChordProBacking.styleIn(renamed, "My folk")?.tracks)
    }
}
