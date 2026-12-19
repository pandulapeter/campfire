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

/** What a later version may write into a style, kept by every writer of this one. */
class BackingUnreadContentTest {

    private val styleText = """
        {x_campfire_start_of_style: label="Later" time="4/4" humanize="0.2"}
        {x_campfire_track: kick:   x . Q . x . x .}
        {x_campfire_track: bass:   R . . . 5 . . .}
        {x_campfire_track: sitar:  R . 5 . R . 5 . ; tone="drone"}
        {x_campfire_end_of_style}
    """.trimIndent()

    private val style = ChordProBacking.stylesIn(styleText).single()

    private fun assertKeepsUnread(text: String) {
        val read = ChordProBacking.stylesIn(text).single()
        assertEquals(listOf("humanize=\"0.2\""), read.attributes)
        assertTrue(read.tracks.any { track -> (track.pattern as BackingPattern.Steps).bars.flatten().contains(BackingStep.Unknown("Q")) })
        assertEquals("sitar", read.tracks.last().instrument)
        assertEquals("tone=\"drone\"", read.tracks.last().attributes)
        assertTrue("humanize=\"0.2\"" in text.lines().first { "x_campfire_start_of_style" in it })
    }

    @Test
    fun `a style keeps what this version cannot read through a step edit`() {
        val edited = style.copy(tracks = style.tracks.mapIndexed { index, track -> if (index == 1) track.copy(pattern = BackingPattern.Steps(listOf(List(8) { BackingStep.Note(BackingRole.ROOT) }))) else track })
        assertKeepsUnread(ChordProBacking.withStyle(styleText, edited))
    }

    @Test
    fun `a style keeps what this version cannot read through a change of meter`() {
        val written = ChordProBacking.withStyle(styleText, style.refitted(beats = 3, unit = 4))
        assertKeepsUnread(written)
        assertEquals(3, ChordProBacking.stylesIn(written).single().beats)
    }

    @Test
    fun `a copy of a style written into a song keeps what this version cannot read`() {
        assertKeepsUnread(ChordProBacking.withStyle("{title: Song}\n\n[G]Words", style))
        assertKeepsUnread(ChordProBacking.linesOf(style).joinToString("\n"))
    }

    @Test
    fun `a refit fills a track of an unknown instrument with holds`() {
        val refitted = BackingStyle(name = "A", tracks = listOf(BackingTrack(null, "sitar", BackingPattern.Steps(listOf(listOf(BackingStep.Note(BackingRole.ROOT), BackingStep.Rest, BackingStep.Rest))))))
            .refitted(beats = 3, unit = 4)
        assertEquals(
            listOf(BackingStep.Note(BackingRole.ROOT), BackingStep.Hold, BackingStep.Hold, BackingStep.Hold),
            (refitted.tracks.single().pattern as BackingPattern.Steps).bars.single().take(4),
        )
    }

    @Test
    fun `a style is fully read only where it holds nothing this version cannot read`() {
        assertFalse(style.isFullyRead)
        assertFalse(style.copy(attributes = emptyList(), tracks = style.tracks.take(2)).isFullyRead)
        assertFalse(style.copy(tracks = style.tracks.drop(1).take(1)).isFullyRead)
        assertFalse(style.copy(attributes = emptyList(), tracks = style.tracks.drop(1).take(1).map { it.copy(attributes = "") }).isFullyRead)
        assertTrue(style.copy(attributes = emptyList(), tracks = style.tracks.drop(1).take(1)).isFullyRead)
    }

    @Test
    fun `the lines beside a file’s styles are what tells two files of equal styles apart`() {
        assertEquals(listOf("{x_campfire_future: 1}"), ChordProBacking.linesBesideStyles("$styleText\n\n{x_campfire_future: 1}\n"))
        assertEquals(emptyList(), ChordProBacking.linesBesideStyles(styleText))
    }

    @Test
    fun `a track put aside is kept by a copy and never read as nothing`() {
        val text = "{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n" +
            "{x_campfire_track: # bass: R . . .}\n{x_campfire_end_of_style}"
        val style = ChordProBacking.stylesIn(text).single()
        assertFalse(style.isFullyRead)
        assertTrue("{x_campfire_track: # bass: R . . .}" in ChordProBacking.linesOf(style))
        assertEquals(text, ChordProBacking.withStyle(text, style))
    }
}
