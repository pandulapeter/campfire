/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ChordProBackingStyleNameTest {

    private val song = "{title: Song}\n{x_campfire_backing: Driving rock}\n\n[G]Words"

    private fun styleNameOf(text: String) = ChordProBacking.styleNameOf(ChordProParser.parse(text).metadata)

    @Test
    fun `the directive names the style the song plays`() {
        assertEquals("Driving rock", styleNameOf(song))
        assertNull(styleNameOf("{x_campfire_backing: }"))
        assertEquals("Old", styleNameOf("{meta: x_campfire_backing Old}"))
    }

    @Test
    fun `the name is rewritten in place added into the header or taken out`() {
        assertEquals(song.replace("Driving rock", "waltz"), ChordProBacking.withStyleName(song, "waltz"))
        assertEquals(song, ChordProBacking.withStyleName(song, " Driving rock "))
        assertEquals("{title: A}\n{x_campfire_backing: waltz}\n[G]Words", ChordProBacking.withStyleName("{title: A}\n[G]Words", "waltz"))
        assertEquals("{title: A}\n[G]Words", ChordProBacking.withStyleName("{title: A}\n{x_campfire_backing: waltz}\n[G]Words", null))
        assertEquals("{title: A}\n[G]Words", ChordProBacking.withStyleName("{title: A}\n{x_campfire_backing: waltz}\n[G]Words", "  "))
    }

    @Test
    fun `a meta line and a line written over several are found as the reader finds them`() {
        listOf(
            "{title: A}\n{meta: x_campfire_backing Old}\n[G]Words",
            "{title: A}\n{x_campfire_backing: \\\n  Old}\n[G]Words",
            "{title: A}\n{meta: x_campfire_backing Old}\n{x_campfire_backing: Other}\n[G]Words",
        ).forEach { text ->
            assertEquals("Old", styleNameOf(text))
            val renamed = ChordProBacking.withStyleName(text, "New")
            assertEquals("{title: A}\n{x_campfire_backing: New}\n[G]Words", renamed)
            assertEquals("New", styleNameOf(renamed))
            assertEquals("{title: A}\n[G]Words", ChordProBacking.withStyleName(text, null))
            assertNull(styleNameOf(ChordProBacking.withStyleName(text, null)))
        }
    }

    @Test
    fun `a name that already reads as the one asked for is kept as written`() {
        val text = "{title: A}\n{meta: x_campfire_backing Old}\n[G]Words"
        assertEquals(text, ChordProBacking.withStyleName(text, "Old"))
    }

    @Test
    fun `a name is written as a style’s name is`() {
        val style = BackingStyle(" [A] {b}", emptyList())
        val written = ChordProBacking.withStyleName(ChordProBacking.withStyle("{title: A}", style), style.name)
        assertEquals(ChordProBacking.stylesIn(written).single().name, styleNameOf(written))
    }

    @Test
    fun `a source comment is no name`() {
        val text = "{title: A}\n# {x_campfire_backing: Old}"
        assertNull(styleNameOf(text))
        assertEquals("{title: A}\n{x_campfire_backing: New}\n# {x_campfire_backing: Old}", ChordProBacking.withStyleName(text, "New"))
    }

    @Test
    fun `a line naming nothing is passed over for the next that does`() {
        assertEquals("rock", styleNameOf("{x_campfire_backing:}\n{x_campfire_backing: rock}"))
    }

    @Test
    fun `a section’s groove survives the song’s style name and follows a rename or a removal of its style`() {
        val start = "{start_of_grid: label=\"Chorus\" x_campfire_backing=\"Funk\"}"
        val text = listOf(
            "{x_campfire_backing: Funk}",
            "{x_campfire_start_of_groove: label=\"Funk\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_groove}",
            start,
            "| G |",
            "{end_of_grid}",
        ).joinToString("\n")
        listOf(
            ChordProBacking.withStyleName(text, "Rock"),
            ChordProBacking.withStyleName(text, null),
        ).forEach { edited -> assertEquals(listOf(start, "| G |", "{end_of_grid}"), edited.lines().takeLast(3)) }
        assertEquals("{start_of_grid: label=\"Chorus\" x_campfire_backing=\"Soul\"}", ChordProBacking.withStyleRenamed(text, "Funk", "Soul").lines()[4])
        assertEquals("{start_of_grid: label=\"Chorus\"}", ChordProBacking.withoutStyle(text, "Funk").lines()[0])
    }

    @Test
    fun `a style line typed by hand is found and edited by the name it is read back with`() {
        val text = listOf(
            "{x_campfire_backing: Rock [live]}",
            "{x_campfire_start_of_groove: label=\"Rock [live]\"}",
            "{x_campfire_track: kick: x . x .}",
            "{x_campfire_end_of_groove}",
        ).joinToString("\n")
        val style = assertNotNull(ChordProBacking.styleIn(text, "Rock [live]"))
        val edited = ChordProBacking.withStyle(text, style.copy(tracks = style.tracks + BackingTrack(name = null, instrument = "snare", pattern = style.tracks.single().pattern)))
        assertEquals(1, ChordProBacking.stylesIn(edited).size)
        assertEquals(listOf("kick", "snare"), ChordProBacking.styleIn(edited, "Rock [live]")?.tracks?.map { it.instrument })
        assertEquals("{x_campfire_backing: New}", ChordProBacking.withStyleRenamed(text, "Rock [live]", "New").lines().first())
        assertEquals("", ChordProBacking.withoutStyle(text, "Rock [live]"))
    }
}
