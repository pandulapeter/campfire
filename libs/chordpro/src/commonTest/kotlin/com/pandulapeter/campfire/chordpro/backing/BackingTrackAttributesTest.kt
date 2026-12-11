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

import com.pandulapeter.campfire.chordpro.backing.BackingStep.Note
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import com.pandulapeter.campfire.chordpro.edit.ChordProProblems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A track's own settings after a `;` on its line: kept verbatim, never steps. */
class BackingTrackAttributesTest {

    private val tail = "octave=\"-1\" volume=\"0.8\""
    private val styleText = "{x_campfire_start_of_style: label=\"A\" time=\"4/4\"}\n{x_campfire_track: bass: R . 5 . | R . 8 . ; $tail}\n{x_campfire_end_of_style}"
    private val style = ChordProBacking.stylesIn(styleText).single()
    private val track = style.tracks.single()

    private fun tailOf(text: String) = ChordProBacking.stylesIn(text).single().tracks.single().attributes

    @Test
    fun `everything after a semicolon is the track’s attributes and adds no step`() {
        assertEquals(tail, track.attributes)
        assertEquals(listOf(4, 4), (track.pattern as BackingPattern.Steps).bars.map { it.size })
        assertFalse(track.isFullyRead)
        assertEquals(4, style.resolution())
        assertEquals(emptyList(), ChordProProblems.of(styleText))
    }

    @Test
    fun `a track without a semicolon has no attributes and a strum keeps its own`() {
        assertNull(ChordProBacking.stylesIn("{x_campfire_start_of_style: A}\n{x_campfire_track: kick: x . x .}").single().tracks.single().attributes)
        val strum = ChordProBacking.stylesIn("{x_campfire_start_of_style: A}\n{x_campfire_track: guitar: strum ; tone=\"bright\"}").single().tracks.single()
        assertEquals(BackingPattern.Strum, strum.pattern)
        assertEquals("tone=\"bright\"", strum.attributes)
    }

    @Test
    fun `a track’s attributes are kept through a step edit`() {
        val edited = style.copy(tracks = listOf(track.copy(pattern = BackingPattern.Steps(listOf(listOf(Note(BackingRole.ROOT), Rest, Rest, Rest))))))
        val written = ChordProBacking.withStyle(styleText, edited)
        assertEquals(tail, tailOf(written))
        assertTrue(written.endsWith("R . . . ; $tail}\n{x_campfire_end_of_style}"))
    }

    @Test
    fun `a track’s attributes are kept through a refit and a regrid`() {
        assertEquals(tail, tailOf(ChordProBacking.withStyle(styleText, style.refitted(beats = 3, unit = 4))))
        assertEquals(tail, tailOf(ChordProBacking.withStyle(styleText, style.atResolution(16))))
    }

    @Test
    fun `a track’s attributes are kept through a rename of the track`() {
        val written = ChordProBacking.withStyle(styleText, style.copy(tracks = listOf(track.copy(name = "walking"))))
        assertEquals("walking", ChordProBacking.stylesIn(written).single().tracks.single().name)
        assertEquals(tail, tailOf(written))
    }

    @Test
    fun `an unchanged track with attributes is written back byte for byte`() {
        assertEquals(styleText, ChordProBacking.withStyle(styleText, style))
        assertEquals(styleText.lines(), ChordProBacking.linesOf(style))
    }
}
