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

import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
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
        val text = lines("{x_campfire_groove: A}", start, kick, end, "", "[G]Words")
        val other = BackingStyle("B", listOf(BackingTrack(null, "hat", BackingPattern.Steps(listOf(List(4) { BackingStep.Hit(false) })))))
        val replaced = ChordProBacking.withStyleReplaced(text, "A", other)
        assertEquals(lines("{x_campfire_groove: B}", "{x_campfire_start_of_groove: label=\"B\" time=\"4/4\"}", hat, end, "", "[G]Words"), replaced)
        assertEquals(lines("{x_campfire_groove: folk}", "", "[G]Words"), ChordProBacking.withStyleReferenced(text, "A", "folk"))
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

    private val accent = "{x_campfire_accent: kick 1 3}"
    private val block = lines("{title: T}", "", "[G]Words", "", start, kick, accent, end)
    private val requiresStart = "{x_campfire_start_of_groove: label=\"A\" requires=\"accents\"}"
    private val requires = lines("{title: T}", "", "[G]Words", "", requiresStart, kick, accent, end)

    @Test
    fun `a later version’s line inside a closed block moves with it to the top`() {
        listOf(block to start, requires to requiresStart).forEach { (text, startLine) ->
            listOf(ChordProBacking.withGroovesAtTop(text), ChordProPrettifier.prettify(text)).forEach { moved ->
                val top = moved.lines().indexOf(startLine)
                assertTrue(top in 1..2)
                assertEquals(listOf(startLine, kick, accent, end), moved.lines().subList(top, top + 4))
                assertEquals(1, moved.split("x_campfire_accent").size - 1)
            }
        }
        val commented = block.replace(accent, "# a note")
        assertEquals(listOf(start, kick, "# a note", end), ChordProBacking.withGroovesAtTop(commented).lines().subList(1, 5))
    }

    @Test
    fun `a later version’s line inside a closed block is removed and replaced with it`() {
        assertFalse("x_campfire_accent" in ChordProBacking.withoutStyle(block, "A"))
        val other = BackingStyle("B", ChordProBacking.stylesIn(block).single().tracks)
        assertFalse("x_campfire_accent" in ChordProBacking.withStyleReplaced(block, "A", other))
    }

    @Test
    fun `a later version’s line inside a closed block is read and written with the groove`() {
        assertEquals(listOf(requiresStart, kick, accent, end), ChordProBacking.stylesIn(requires).single().writtenLines)
        assertEquals(listOf(requiresStart, kick, accent, end), ChordProBacking.linesOf(ChordProBacking.stylesIn(requires).single()))
        val style = ChordProBacking.stylesIn(block).single()
        assertEquals(listOf(accent), style.otherLines)
        assertFalse(style.isFullyRead)
        assertEquals(listOf(start.replace("}", " time=\"4/4\"}"), kick, accent, end), ChordProBacking.linesOf(style))
        assertEquals(block, ChordProBacking.withStyle(block, style))
        assertTrue(ChordProBacking.grooveLineIndicesIn(block).contains(6))
    }

    @Test
    fun `lyrics and a groove line inside a closed block stay the song’s`() {
        assertEquals("[G]Words", ChordProBacking.withoutStyle(lines(start, kick, "[G]Words", end), "A"))
        assertEquals("{x_campfire_groove: B}", ChordProBacking.withoutStyle(lines(start, kick, "{x_campfire_groove: B}", end), "A"))
    }

    @Test
    fun `a block left open owns no line but its start and track lines`() {
        assertEquals("{x_campfire_accent: kick 1}", ChordProBacking.withoutStyle(lines(start, "{x_campfire_track: kick: x}", "{x_campfire_accent: kick 1}"), "A"))
    }

    @Test
    fun `a groove written over a block of its name brings its own other lines`() {
        val plain = block.replace("\n$accent", "")
        val withAccent = ChordProBacking.stylesIn(block).single()
        val written = ChordProBacking.withStyle(plain, withAccent)
        assertEquals(listOf(accent), ChordProBacking.stylesIn(written).single().otherLines)
        assertEquals(written, ChordProBacking.withStyle(written, withAccent))
        assertFalse("x_campfire_accent" in ChordProBacking.withStyle(block, ChordProBacking.stylesIn(plain).single()))
        val open = plain.removeSuffix("\n$end")
        val writtenOpen = ChordProBacking.withStyle(open, withAccent)
        assertEquals(listOf(accent), ChordProBacking.stylesIn(writtenOpen).single().otherLines)
        assertEquals(writtenOpen, ChordProBacking.withStyle(writtenOpen, withAccent))
    }

    @Test
    fun `a directive inside an abc tune is never a block’s`() {
        val tune = lines("{start_of_abc}", "{x_campfire_note: x}", "{end_of_abc}")
        val text = lines(start, tune, "{x_campfire_track: kick: x}", end)
        assertEquals(emptyList(), ChordProBacking.stylesIn(text).single().otherLines)
        assertEquals(tune, ChordProBacking.withoutStyle(text, "A"))
    }
}
