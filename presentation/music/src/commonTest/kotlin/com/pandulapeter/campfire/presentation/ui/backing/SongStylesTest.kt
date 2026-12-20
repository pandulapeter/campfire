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

class SongStylesTest {

    private val waltz = ChordProBacking.styleIn(
        listOf("{x_campfire_start_of_style: label=\"Waltz\" time=\"3/4\"}", "{x_campfire_track: kick: x . .}").joinToString("\n"),
        "Waltz",
    )!!
    private val folk = ChordProBacking.styleIn(
        listOf("{x_campfire_start_of_style: label=\"Folk\"}", "{x_campfire_track: kick: x . x .}").joinToString("\n"),
        "Folk",
    )!!
    private val builtIns: List<Pair<String, BackingStyle>> = listOf("folk" to folk, "waltz" to waltz)

    @Test
    fun `a song’s styles are its blocks and the built-ins it names by id besides its own of the meter by name`() {
        val text = listOf(
            "{x_campfire_style: Kick}",
            "{x_campfire_start_of_style: label=\"Kick\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_style}",
            "{x_campfire_start_of_style: label=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_style}",
            "{x_campfire_start_of_style: label=\"Slow\" time=\"3/4\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: label=\"Verse\"}", "{x_campfire_style: folk}",
            "| C . . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        assertEquals(
            listOf(SongStyle(name = "folk", title = "Folk"), SongStyle(name = "Pad", title = "Pad")),
            songStylesOf(text, builtIns, TimeSignature.COMMON_TIME),
        )
        assertEquals(listOf(SongStyle(name = "Slow", title = "Slow")), songStylesOf(text, builtIns, TimeSignature(3, 4)))
    }

    @Test
    fun `the song’s own style is named as the list names one and is none where the song plays the automatic style`() {
        assertEquals(SongStyle(name = "folk", title = "Folk"), songsStyleOf("{x_campfire_style: folk}\n", builtIns))
        assertEquals(null, songsStyleOf("{title: Song}\n", builtIns))
    }

    @Test
    fun `a song with no style of its own holds none to list`() {
        assertEquals(emptyList(), songStylesOf("{start_of_grid}\n| C . . . |\n{end_of_grid}", builtIns, TimeSignature.COMMON_TIME))
    }

    @Test
    fun `a new style takes its starting point’s name unless the song holds one of it and else the first number free`() {
        assertEquals("Folk", numberedStyleName("Folk", listOf("Rock")))
        assertEquals("Folk 2", numberedStyleName("Folk", listOf("Folk")))
        assertEquals("Folk 4", numberedStyleName("Folk", listOf("Folk", "Folk 2", "Folk 3")))
        assertEquals("Folk 2", numberedStyleName("Folk", listOf("Folk", "Folk 3")))
        assertEquals("None 2", numberedStyleName("None", emptyList()))
    }

    @Test
    fun `a copy of a style numbered apart from another counts on from that one`() {
        assertEquals("Ballad 2", duplicateStyleNameOf("Ballad", listOf("Ballad")))
        assertEquals("Ballad 3", duplicateStyleNameOf("Ballad", listOf("Ballad", "Ballad 2")))
        assertEquals("Ballad 3", duplicateStyleNameOf("Ballad 2", listOf("Ballad", "Ballad 2")))
        // A number that is part of the name, with no style of the name before it, stays part of it.
        assertEquals("Funk 70 2", duplicateStyleNameOf("Funk 70", listOf("Funk 70")))
        assertEquals("Take 1 2", duplicateStyleNameOf("Take 1", listOf("Take", "Take 1")))
        val long = "A".repeat(200)
        assertEquals("$long 2", duplicateStyleNameOf(long, listOf(long)))
    }

    @Test
    fun `a style renamed is renamed in its block and every grid and sung section naming it`() {
        val text = listOf(
            "{x_campfire_style: Pad}",
            "{x_campfire_start_of_style: label=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_style: Pad}",
            "| C . . . |",
            "{end_of_grid}",
            "{x_campfire_over: label=\"Intro\"}", "{x_campfire_style: Pad}",
            "[C]Words",
        ).joinToString("\n")
        val renamed = withStyleRenamed(text, from = "Pad", name = "Strings", builtIns = builtIns)
        assertEquals(setOf("Strings"), BackingDraftReading(renamed).referencedStyles)
        assertEquals("Strings", ChordProBacking.stylesIn(renamed).single().name)
        assertFalse("Pad" in renamed)
    }

    @Test
    fun `a style cannot take a blank name or one another style of the song holds`() {
        val text = listOf(
            "{x_campfire_style: Pad}",
            "{x_campfire_start_of_style: label=\"Pad\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_style}",
            "{x_campfire_start_of_style: label=\"Kick\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_style: folk}",
            "| C . . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        assertFalse(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = " ", builtIns = builtIns))
        assertFalse(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = "none", builtIns = emptyList()))
        assertFalse(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = "Kick", builtIns = builtIns))
        assertFalse(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = "folk", builtIns = builtIns))
        assertTrue(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = "Pad", builtIns = builtIns))
        assertTrue(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = "kick", builtIns = builtIns))
        // The section's built-in is shown as Folk, its title.
        assertFalse(isStyleNameFree(BackingDraftReading(text), from = "Pad", name = "Folk", builtIns = builtIns))
        assertEquals(text, withStyleRenamed(text, from = "Pad", name = "Kick", builtIns = builtIns))
    }

    @Test
    fun `a built in the song names by id alone becomes a block of its own once renamed`() {
        val text = listOf("{x_campfire_style: folk}", "{start_of_grid}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val renamed = withStyleRenamed(text, from = "folk", name = "My folk", builtIns = builtIns)
        assertEquals("My folk", BackingDraftReading(renamed).style?.name)
        assertEquals(folk.tracks, ChordProBacking.styleIn(renamed, "My folk")?.tracks)
    }
}
