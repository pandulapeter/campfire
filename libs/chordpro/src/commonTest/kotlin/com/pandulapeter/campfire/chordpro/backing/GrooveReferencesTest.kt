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

/** Every groove line, wherever it stands, counts as playing its groove and follows its renames; nothing else does. */
class GrooveReferencesTest {

    private val text = listOf(
        "{title: Song}",
        "{x_campfire_groove: Rock}",
        "{x_campfire_start_of_groove: label=\"Tune\"}",
        "{x_campfire_track: kick: x}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid: label=\"Verse\"}", "{x_campfire_groove: Grid}",
        "| G . . . |",
        "{end_of_grid}",
        "{start_of_abc label=\"Melody\"}",
        "{x_campfire_groove: Tune}",
        "X:1",
        "{end_of_abc}",
        "{start_of_verse}",
        "{x_campfire_over: label=\"Verse\"}", "{x_campfire_groove: Sung}",
        "Words",
        "{end_of_verse}",
        "{start_of_tab}",
        "{x_campfire_groove: Future}",
        "{end_of_tab}",
    ).joinToString("\n")

    @Test
    fun `every groove line references its groove - in any environment`() {
        assertEquals(setOf("Rock", "Grid", "Tune", "Sung", "Future"), ChordProBacking.grooveReferencesIn(text))
    }

    @Test
    fun `nothing but a groove line references a groove`() {
        val text = listOf(
            "{x_campfire_backing: Old}",
            "{start_of_grid: x_campfire_backing=\"Old\"}",
            "{end_of_grid}",
            "{x_campfire_over: label=\"Verse\" backing=\"Old\"}",
            "{meta: x_campfire_groove Old}",
            "{x_campfire_groove-piano: Old}",
            "# {x_campfire_groove: Old}",
        ).joinToString("\n")
        assertEquals(emptySet(), ChordProBacking.grooveReferencesIn(text))
        assertEquals(text, ChordProBacking.withStyleRenamed(text, "Old", "New"))
        assertEquals(text, ChordProBacking.withoutStyle(text, "Old"))
    }

    @Test
    fun `a rename reaches every groove line`() {
        val renamed = ChordProBacking.withStyleRenamed(text, "Tune", "Air")
        assertEquals(text.replace("label=\"Tune\"", "label=\"Air\"").replace("{x_campfire_groove: Tune}", "{x_campfire_groove: Air}"), renamed)
        val future = "{x_campfire_start_of_groove: label=\"Future\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n$text"
        assertEquals(
            future.replace("label=\"Future\"", "label=\"Later\"").replace("{x_campfire_groove: Future}", "{x_campfire_groove: Later}"),
            ChordProBacking.withStyleRenamed(future, "Future", "Later"),
        )
    }

    @Test
    fun `a groove taken out takes every line naming it with it`() {
        val removed = ChordProBacking.withoutStyle(text, "Tune")
        assertEquals(text.lines().filterNot { "Tune" in it || it == "{x_campfire_track: kick: x}" || it == "{x_campfire_end_of_groove}" }, removed.lines())
    }
}
