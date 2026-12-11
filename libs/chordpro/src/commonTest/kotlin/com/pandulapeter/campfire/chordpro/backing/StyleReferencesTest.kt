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

/** Every style line, wherever it stands, counts as playing its style and follows its renames; nothing else does. */
class StyleReferencesTest {

    private val text = listOf(
        "{title: Song}",
        "{x_campfire_style: Rock}",
        "{x_campfire_start_of_style: label=\"Tune\"}",
        "{x_campfire_track: kick: x}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: label=\"Verse\"}", "{x_campfire_style: Grid}",
        "| G . . . |",
        "{end_of_grid}",
        "{start_of_abc label=\"Melody\"}",
        "{x_campfire_style: Tune}",
        "X:1",
        "{end_of_abc}",
        "{start_of_verse}",
        "{x_campfire_over: label=\"Verse\"}", "{x_campfire_style: Sung}",
        "Words",
        "{end_of_verse}",
        "{start_of_tab}",
        "{x_campfire_style: Future}",
        "{end_of_tab}",
    ).joinToString("\n")

    @Test
    fun `every style line references its style - in any environment`() {
        assertEquals(setOf("Rock", "Grid", "Tune", "Sung", "Future"), ChordProBacking.styleReferencesIn(text))
    }

    @Test
    fun `nothing but a style line references a style`() {
        val text = listOf(
            "{x_campfire_backing: Old}",
            "{start_of_grid: x_campfire_backing=\"Old\"}",
            "{end_of_grid}",
            "{x_campfire_over: label=\"Verse\" backing=\"Old\"}",
            "{meta: x_campfire_style Old}",
            "{x_campfire_style-piano: Old}",
            "# {x_campfire_style: Old}",
        ).joinToString("\n")
        assertEquals(emptySet(), ChordProBacking.styleReferencesIn(text))
        assertEquals(text, ChordProBacking.withStyleRenamed(text, "Old", "New"))
        assertEquals(text, ChordProBacking.withoutStyle(text, "Old"))
    }

    @Test
    fun `a rename reaches every style line`() {
        val renamed = ChordProBacking.withStyleRenamed(text, "Tune", "Air")
        assertEquals(text.replace("label=\"Tune\"", "label=\"Air\"").replace("{x_campfire_style: Tune}", "{x_campfire_style: Air}"), renamed)
        val future = "{x_campfire_start_of_style: label=\"Future\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}\n$text"
        assertEquals(
            future.replace("label=\"Future\"", "label=\"Later\"").replace("{x_campfire_style: Future}", "{x_campfire_style: Later}"),
            ChordProBacking.withStyleRenamed(future, "Future", "Later"),
        )
    }

    @Test
    fun `a style taken out takes every line naming it with it`() {
        val removed = ChordProBacking.withoutStyle(text, "Tune")
        assertEquals(text.lines().filterNot { "Tune" in it || it == "{x_campfire_track: kick: x}" || it == "{x_campfire_end_of_style}" }, removed.lines())
    }
}
