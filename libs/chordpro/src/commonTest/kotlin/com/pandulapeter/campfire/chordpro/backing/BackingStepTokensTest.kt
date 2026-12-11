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

import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hit
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Modified
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Note
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Unknown
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A step token's head and modifiers, and a parenthesised group as one step. */
class BackingStepTokensTest {

    private val line = "{x_campfire_track: kick: x . x@60 . X x? . (x x x)}"
    private val styleText = "{x_campfire_start_of_style: label=\"A\" time=\"4/4\"}\n$line\n{x_campfire_end_of_style}"
    private val style = ChordProBacking.stylesIn(styleText).single()
    private val steps = (style.tracks.single().pattern as BackingPattern.Steps).bars.single()

    @Test
    fun `modified tokens and a group are one step each`() {
        assertEquals(
            listOf(Hit(false), Rest, Modified(Hit(false), "x@60"), Rest, Hit(true), Modified(Hit(false), "x?"), Rest, Unknown("(x x x)")),
            steps,
        )
        assertEquals(8, style.resolution())
    }

    @Test
    fun `a modified step plays its head and a group plays as a rest`() {
        assertEquals(listOf(Hit(false), Rest, Hit(false), Rest, Hit(true), Hit(false), Rest, Unknown("(x x x)")), steps.map { it.played })
    }

    @Test
    fun `a track holding a modified step or a group is written back byte for byte and never edited`() {
        assertEquals(styleText, ChordProBacking.withStyle(styleText, style))
        assertEquals(line, ChordProBacking.linesOf(style)[1])
        assertFalse(style.tracks.single().isFullyRead)
        assertFalse(steps.all { it.isEditable })
        assertEquals(style, style.atResolution(16))
    }

    @Test
    fun `a head needs a modifier character after it and an unknown head stays unknown`() {
        assertEquals(Modified(Note(BackingRole.ROOT), "r'"), BackingTrackLines.stepOf("r'"))
        assertEquals(Modified(Note(BackingRole.FIFTH), "5^2"), BackingTrackLines.stepOf("5^2"))
        assertEquals(Unknown("xy"), BackingTrackLines.stepOf("xy"))
        assertEquals(Unknown("z@1"), BackingTrackLines.stepOf("z@1"))
        assertTrue(BackingTrackLines.stepOf("x").isEditable)
    }

    @Test
    fun `an unclosed group runs to the steps’ end and a semicolon ends it`() {
        val track = ChordProBacking.stylesIn("{x_campfire_start_of_style: A}\n{x_campfire_track: kick: x (x x ; tone=\"dry\"}").single().tracks.single()
        assertEquals(listOf(listOf(Hit(false), Unknown("(x x"))), (track.pattern as BackingPattern.Steps).bars)
        assertEquals("tone=\"dry\"", track.attributes)
    }

    @Test
    fun `the second the fourth and the sixth are steps and other degrees stay unknown`() {
        assertEquals(Note(BackingRole.SECOND), BackingTrackLines.stepOf("2"))
        assertEquals(Note(BackingRole.FOURTH), BackingTrackLines.stepOf("4"))
        assertEquals(Note(BackingRole.SIXTH), BackingTrackLines.stepOf("6"))
        assertEquals(Modified(Note(BackingRole.SIXTH), "6'"), BackingTrackLines.stepOf("6'"))
        listOf("9", "b3", "#4", "26").forEach { assertEquals(Unknown(it), BackingTrackLines.stepOf(it)) }
        val scale = "{x_campfire_start_of_style: label=\"A\" time=\"4/4\"}\n{x_campfire_track: bass: R 2 3 4 5 6 7 8}\n{x_campfire_end_of_style}"
        val read = ChordProBacking.stylesIn(scale).single()
        assertEquals(scale, ChordProBacking.withStyle(scale, read))
        assertTrue(read.isFullyRead)
    }
}
