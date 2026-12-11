/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingStyleChipsTest {

    private fun chart(songLine: String?) = listOfNotNull(
        songLine,
        "{x_campfire_start_of_style: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: label=\"Verse\"}",
        "| C . . . |",
        "{end_of_grid}",
        "{start_of_grid: label=\"Chorus\"}", "{x_campfire_style: Pad}",
        "| F . . . |",
        "{end_of_grid}",
    ).joinToString("\n")

    @Test
    fun `the song’s style leads the chips and each is edited against its own origin`() {
        val padOrigin = StyleOrigin.Library(fileName = "pad.style", text = "{x_campfire_start_of_style: label=\"Pad\"}\n{x_campfire_track: pad: x}")
        val chips = styleChipsOf(BackingDraftReading(chart("{x_campfire_style: Kick}")), songOrigin = null, styleOrigins = mapOf("Pad" to padOrigin), builtIns = emptyList())
        assertEquals(listOf(StyleChip("Kick", isEdited = false), StyleChip("Pad", isEdited = true)), chips)
    }

    @Test
    fun `a song playing the automatic style is a chip of no name before the sections’ styles`() {
        val chips = styleChipsOf(BackingDraftReading(chart(songLine = null)), songOrigin = null, styleOrigins = emptyMap(), builtIns = emptyList())
        assertEquals(listOf(null, "Pad"), chips.map { it.name })
    }
}
