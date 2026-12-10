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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A groove is a block: a start line, its track and fill lines, and an end line, which every writer writes. */
class GrooveBlockTest {

    private val start = "{x_campfire_start_of_groove: label=\"A\"}"
    private val kick = "{x_campfire_track: kick: x . x .}"
    private val hat = "{x_campfire_track: hat: x x x x}"
    private val end = "{x_campfire_end_of_groove}"

    private fun lines(vararg lines: String) = lines.joinToString("\n")

    @Test
    fun `a new groove is written with its end line`() {
        val style = BackingStyle("A", listOf(BackingTrack(null, "kick", BackingPattern.Steps(listOf(listOf(BackingStep.Hit(false), BackingStep.Rest))))))
        assertEquals(listOf(start.replace("}", " time=\"4/4\"}"), "{x_campfire_track: kick: x .}", end), ChordProBacking.linesOf(style))
        assertEquals(ChordProBacking.linesOf(style).joinToString("\n") + "\n[G]Words", ChordProBacking.withStyle("[G]Words", style))
    }

    @Test
    fun `a track line after the end line belongs to no groove and stays where it is`() {
        val text = lines(start, kick, end, hat)
        assertEquals(listOf("kick"), ChordProBacking.stylesIn(text).single().tracks.map { it.instrument })
        assertEquals(listOf(hat), ChordProBacking.linesBesideStyles(text))
        val edited = ChordProBacking.stylesIn(text).single().let { it.copy(tracks = it.tracks + it.tracks.single().copy(instrument = "snare")) }
        assertEquals(lines(start, kick, "{x_campfire_track: snare: x . x .}", end, hat), ChordProBacking.withStyle(text, edited))
    }

    @Test
    fun `a block left open ends at the next start line or the text’s end and is rewritten left open`() {
        val text = lines(start, kick, "{x_campfire_start_of_groove: B}", hat)
        assertEquals(listOf(listOf("kick"), listOf("hat")), ChordProBacking.stylesIn(text).map { style -> style.tracks.map { it.instrument } })
        val style = ChordProBacking.styleIn(text, "B")!!
        assertEquals(text, ChordProBacking.withStyle(text, style))
        val written = ChordProBacking.withStyle(text, style.copy(beats = 3))
        assertEquals(lines(start, kick, "{x_campfire_start_of_groove: label=\"B\" time=\"3/4\"}", hat), written)
        assertEquals(written, ChordProBacking.withStyle(written, style.copy(beats = 3)))
    }

    @Test
    fun `an end line with no block open is kept and means nothing`() {
        val text = lines(end, start, kick, end, end, hat)
        assertEquals(listOf("kick"), ChordProBacking.stylesIn(text).single().tracks.map { it.instrument })
        assertEquals(listOf(end, end, hat), ChordProBacking.linesBesideStyles(text))
        assertEquals(lines(end, end, hat), ChordProBacking.withoutStyle(text, "A"))
    }

    @Test
    fun `a groove moved into another wherever it played takes its end line along`() {
        val text = lines("{x_campfire_backing: A}", start, kick, end, "", "[G]Words")
        val other = BackingStyle("B", listOf(BackingTrack(null, "hat", BackingPattern.Steps(listOf(List(4) { BackingStep.Hit(false) })))))
        val replaced = ChordProBacking.withStyleReplaced(text, "A", other)
        assertEquals(lines("{x_campfire_backing: B}", "{x_campfire_start_of_groove: label=\"B\" time=\"4/4\"}", hat, end, "", "[G]Words"), replaced)
        assertEquals(lines("{x_campfire_backing: folk}", "", "[G]Words"), ChordProBacking.withStyleReferenced(text, "A", "folk"))
    }

    @Test
    fun `a groove read only carries its end line and one left open is given one`() {
        val requires = "{x_campfire_start_of_groove: label=\"A\" requires=\"tuplets\"}"
        assertEquals(listOf(requires, kick, end), ChordProBacking.stylesIn(lines(requires, kick, end)).single().writtenLines)
        val open = ChordProBacking.stylesIn(lines(requires, kick)).single()
        assertEquals(listOf(requires, kick, end), open.writtenLines)
        assertEquals(listOf(requires, kick, end), ChordProBacking.linesOf(open))
    }

    @Test
    fun `the spellings before the block are no groove`() {
        listOf(
            "{x_campfire_groove: name=\"A\"}\n$kick",
            "{x_campfire_style: name=\"A\"}\n$kick",
        ).forEach { text ->
            assertEquals(emptyList(), ChordProBacking.stylesIn(text))
            assertFalse(ChordProBacking.mayDefineStyles(text))
        }
        val named = ChordProBacking.stylesIn("{x_campfire_start_of_groove: name=\"A\" time=\"3/4\"}\n$kick\n$end").single()
        assertEquals("" to listOf("name=\"A\""), named.name to named.attributes)
        assertTrue(ChordProBacking.mayDefineStyles(lines(start, kick, end)))
    }
}
