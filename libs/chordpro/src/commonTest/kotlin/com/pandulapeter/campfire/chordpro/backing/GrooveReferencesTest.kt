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

/** Every directive that names a groove, a later version's among them, counts as playing it and follows its renames. */
class GrooveReferencesTest {

    private val text = listOf(
        "{title: Song}",
        "{x_campfire_backing: Rock}",
        "{x_campfire_start_of_groove: label=\"Tune\"}",
        "{x_campfire_track: kick: x}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid: label=\"Verse\" x_campfire_backing=\"Grid\"}",
        "| G . . . |",
        "{end_of_grid}",
        "{start_of_abc label=\"Melody\" x_campfire_backing=\"Tune\"}",
        "X:1",
        "{end_of_abc}",
        "{start_of_verse}",
        "{x_campfire_over: name=\"Verse\" backing=\"Sung\"}",
        "Words",
        "{end_of_verse}",
        "{x_campfire_tab_over: name=\"Solo\"  backing=\"Future\" times=\"2\"}",
    ).joinToString("\n")

    @Test
    fun `every directive naming a groove references it`() {
        assertEquals(setOf("Rock", "Grid", "Tune", "Sung", "Future"), ChordProBacking.grooveReferencesIn(text))
    }

    @Test
    fun `a rename follows an attribute on any directive and a backing on any campfire directive`() {
        val renamed = ChordProBacking.withStyleRenamed(text, "Tune", "Air")
        assertEquals(text.replace("label=\"Tune\"", "label=\"Air\"").replace("x_campfire_backing=\"Tune\"", "x_campfire_backing=\"Air\""), renamed)
        val future = "{x_campfire_start_of_groove: label=\"Future\"}\n{x_campfire_track: kick: x}\n$text"
        assertEquals(
            future.replace("label=\"Future\"", "label=\"Later\"").replace("backing=\"Future\"", "backing=\"Later\""),
            ChordProBacking.withStyleRenamed(future, "Future", "Later"),
        )
    }

    @Test
    fun `a groove taken out is taken out of a later version’s directives too`() {
        val removed = ChordProBacking.withoutStyle(text, "Tune")
        assertEquals("{start_of_abc label=\"Melody\"}", removed.lines().first { it.startsWith("{start_of_abc") })
    }
}
