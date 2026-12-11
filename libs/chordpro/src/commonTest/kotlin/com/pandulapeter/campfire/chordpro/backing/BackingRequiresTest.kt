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

import com.pandulapeter.campfire.chordpro.edit.ChordProProblem
import com.pandulapeter.campfire.chordpro.edit.ChordProProblems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A style whose `requires` names a feature this version does not know: kept exactly as written and read only. */
class BackingRequiresTest {

    private val lines = listOf(
        "{x_campfire_start_of_style: label=\"Later\" time=\"4/4\" requires=\"tuplets, velocity\"}",
        "{x_campfire_track: kick:   x . (x x x) .}",
        "{x_campfire_track: bass:    R . 5 .}",
        "{x_campfire_end_of_style}",
    )
    private val styleText = lines.joinToString("\n")
    private val style = ChordProBacking.stylesIn(styleText).single()

    @Test
    fun `a style naming an unknown feature needs a newer version and keeps its lines as written`() {
        assertEquals(listOf("tuplets", "velocity"), style.requiredFeatures)
        assertTrue(style.needsNewerVersion)
        assertEquals(lines, style.writtenLines)
        assertFalse(style.isFullyRead)
    }

    @Test
    fun `a style naming no feature is read as any other`() {
        val plain = ChordProBacking.stylesIn("{x_campfire_start_of_style: label=\"A\" requires=\"\"}\n{x_campfire_track: kick: x}").single()
        assertFalse(plain.needsNewerVersion)
        assertNull(plain.writtenLines)
    }

    @Test
    fun `a style needing a newer version is never rewritten by an edit`() {
        val edited = style.copy(tracks = style.tracks.take(1), swing = 60)
        assertEquals(styleText, ChordProBacking.withStyle(styleText, edited))
    }

    @Test
    fun `a refit and a regrid leave a style needing a newer version alone`() {
        assertEquals(style, style.refitted(beats = 3, unit = 4))
        assertEquals(style, style.atResolution(16))
    }

    @Test
    fun `a copy of a style needing a newer version writes its lines verbatim`() {
        assertEquals(lines, ChordProBacking.linesOf(style))
        val song = "{title: Song}\n\n[G]Words"
        val copied = ChordProBacking.withStyle(song, style)
        assertTrue(styleText in copied)
        assertEquals(style, ChordProBacking.stylesIn(copied).single())
    }

    @Test
    fun `a copy of a style needing a newer version under another name renames its style line alone`() {
        val renamed = ChordProBacking.linesOf(style.copy(name = "Kept"))
        assertEquals(listOf("{x_campfire_start_of_style: label=\"Kept\" time=\"4/4\" requires=\"tuplets, velocity\"}") + lines.drop(1), renamed)
    }

    @Test
    fun `a style needing a newer version written over one of its name replaces it whole`() {
        val text = "{x_campfire_start_of_style: label=\"Later\"}\n{x_campfire_track: pad: ~}\n{x_campfire_track: kick: x}"
        assertEquals(styleText, ChordProBacking.withStyle(text, style))
    }

    @Test
    fun `the editor marks the requires attribute naming an unknown feature`() {
        val problems = ChordProProblems.of(styleText).filter { it.kind == ChordProProblem.Kind.NEEDS_NEWER_VERSION }
        assertEquals(listOf("requires=\"tuplets, velocity\""), problems.map { styleText.substring(it.range) })
    }
}
