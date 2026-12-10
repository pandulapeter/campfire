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

import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import kotlin.test.Test
import kotlin.test.assertEquals

class GroovePlacementTest {

    private val style = BackingStyle("Pad", listOf(BackingTrack(null, "pad", BackingPattern.Steps(listOf(listOf(BackingStep.Sustain))))))
    private val block = ChordProBacking.linesOf(style).joinToString("\n")
    private val end = "{x_campfire_end_of_groove}"
    private val folk = "{x_campfire_start_of_groove: label=\"Folk\"}\n{x_campfire_track: kick: x . x .}\n$end"

    @Test
    fun `a new groove goes first in a file with no metadata`() {
        assertEquals("$block\n[G]Words\n", ChordProBacking.withStyle("[G]Words\n", style))
    }

    @Test
    fun `a new groove goes after the metadata and before a comment opening the first section`() {
        val text = "{title: A}\n{key: G}\n\n{comment: Slowly}\n[G]Words\n"
        assertEquals("{title: A}\n{key: G}\n$block\n\n{comment: Slowly}\n[G]Words\n", ChordProBacking.withStyle(text, style))
    }

    @Test
    fun `a new groove goes before a hidden grid the song opens with`() {
        val text = "{title: A}\n{start_of_grid: label=\"Intro\"}\n{x_campfire_hidden}\n| G . . . |\n{end_of_grid}\n"
        assertEquals(
            "{title: A}\n$block\n{start_of_grid: label=\"Intro\"}\n{x_campfire_hidden}\n| G . . . |\n{end_of_grid}\n",
            ChordProBacking.withStyle(text, style),
        )
    }

    @Test
    fun `a new groove goes at the top and a groove written further down stays where it stands`() {
        val text = "{title: A}\n\n[G]Words\n\n$folk\n"
        assertEquals("{title: A}\n$block\n\n[G]Words\n\n$folk\n", ChordProBacking.withStyle(text, style))
    }

    @Test
    fun `grooves written further down are moved to the top in their order and those there stay`() {
        val top = ChordProBacking.withStyle("{title: A}\n\n[G]Words\n", style)
        val text = "$top\n$folk\n\n{comment: End}\n"
        assertEquals("{title: A}\n$block\n$folk\n\n[G]Words\n\n\n{comment: End}\n", ChordProBacking.withGroovesAtTop(text))
        assertEquals(top, ChordProBacking.withGroovesAtTop(top))
    }

    @Test
    fun `a groove left open is closed where it is moved to the top so that it takes no line after it`() {
        val open = folk.removeSuffix("\n$end")
        assertEquals("{title: A}\n{x_campfire_track: hat: x x}\n$folk\n\n[G]Words\n", ChordProBacking.withGroovesAtTop("{title: A}\n{x_campfire_track: hat: x x}\n\n[G]Words\n\n$open"))
    }

    @Test
    fun `a new groove never goes inside a block the top ends in`() {
        val open = "{title: A}\n{x_campfire_start_of_groove: Folk}\n{x_campfire_track: kick: x . x .}\n\n[G]Words\n"
        assertEquals("{title: A}\n$block\n{x_campfire_start_of_groove: Folk}\n{x_campfire_track: kick: x . x .}\n\n[G]Words\n", ChordProBacking.withStyle(open, style))
        val closed = "{title: A}\n$folk\n{x_campfire_track: hat: x x}\n\n[G]Words\n"
        assertEquals("{title: A}\n$folk\n{x_campfire_track: hat: x x}\n$block\n\n[G]Words\n", ChordProBacking.withStyle(closed, style))
    }

    @Test
    fun `grooves moved to the top never go inside a block the top ends in`() {
        val open = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}"
        val text = "{title: T}\n$open\n\n[G]Words\n{x_campfire_track: snare: . x . x}\n\n$folk\n"
        assertEquals("{title: T}\n$folk\n$open\n\n[G]Words\n{x_campfire_track: snare: . x . x}\n\n", ChordProBacking.withGroovesAtTop(text))
    }

    @Test
    fun `prettify moves the grooves to the top`() {
        val prettified = ChordProPrettifier.prettify("{title: A}\n\n[G]Words\n\n$folk\n")
        assertEquals("{title: A}\n\n$folk\n\n[G]Words\n", prettified)
        assertEquals(prettified, ChordProPrettifier.prettify(prettified))
    }

    @Test
    fun `prettify sets every groove block apart by a blank line`() {
        val other = folk.replace("Folk", "Rock")
        val prettified = ChordProPrettifier.prettify("{title: A}\n$folk\n$other\n{key: G}\n[G]Words\n")
        assertEquals("{title: A}\n\n$folk\n\n$other\n\n{key: G}\n\n[G]Words\n", prettified)
        assertEquals(prettified, ChordProPrettifier.prettify(prettified))
    }

    @Test
    fun `the line a new groove goes before is the one withStyle writes it before`() {
        listOf("[G]Words\n", "{title: A}\n{key: G}\n\n{comment: Slowly}\n[G]Words\n", "{title: A}\n\n[G]Words\n\n$folk\n", "{title: A}\n$folk\n\n[G]Words").forEach { text ->
            val lines = text.removeSuffix("\n").split('\n')
            val index = ChordProBacking.newGrooveLineIndexIn(text)
            val expected = (lines.subList(0, index) + block + lines.subList(index, lines.size)).joinToString("\n") + if (text.endsWith("\n")) "\n" else ""
            assertEquals(expected, ChordProBacking.withStyle(text, style))
        }
    }

    @Test
    fun `the groove lines are every start end track and fill line with an orphan track line among them`() {
        val text = "{x_campfire_track: bass: R . . .}\n{title: A}\n{x_campfire_start_of_groove: label=\"Old\"}\n\n{x_campfire_fill: kick: x . x .}\n" +
            "[G]Words\n$folk\n{x_campfire_groove: B}\n"
        assertEquals(setOf(0, 2, 4, 6, 7, 8), ChordProBacking.grooveLineIndicesIn(text))
    }

    @Test
    fun `prettify keeps a groove at the top of its own song in a file of several`() {
        val text = "{title: A}\n[G]x\n{new_song}\n{title: B}\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_track: kick: x . x .}\n$end\n[C]y"
        assertEquals(text, ChordProBacking.withGroovesAtTop(text))
    }

    @Test
    fun `prettify moves each song’s grooves to its own top`() {
        val a = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n$end"
        val b = "{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_track: kick: x}\n$end"
        val moved = ChordProBacking.withGroovesAtTop("{title: A}\n[G]x\n$a\n{new_song}\n{title: B}\n[C]y\n$b")
        assertEquals("{title: A}\n$a\n[G]x\n{new_song}\n{title: B}\n$b\n[C]y", moved)
        assertEquals(listOf(listOf("A"), listOf("B")), ChordProSplitter.split(moved).map { song -> ChordProBacking.stylesIn(song).map { it.name } })
    }

    @Test
    fun `a block left open takes no track line of the next song`() {
        val styles = ChordProBacking.stylesIn("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{new_song}\n{x_campfire_track: snare: x}")
        assertEquals(listOf("kick"), styles.single().tracks.map { it.instrument })
    }

    @Test
    fun `a new song inside an abc tune begins no song`() {
        val a = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n$end"
        val moved = ChordProBacking.withGroovesAtTop("{title: A}\n[G]x\n{start_of_abc}\n{new_song}\n{end_of_abc}\n$a")
        assertEquals("{title: A}\n$a\n[G]x\n{start_of_abc}\n{new_song}\n{end_of_abc}", moved)
    }
}
