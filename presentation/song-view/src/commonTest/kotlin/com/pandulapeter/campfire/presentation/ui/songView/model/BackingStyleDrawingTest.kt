/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingStyleDrawingTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse",
        chorus = "Chorus",
        bridge = "Bridge",
        tab = "Tab",
        grid = "Grid",
        intro = "Intro",
        preChorus = "Pre-chorus",
        solo = "Solo",
        outro = "Outro",
        abc = "ABC",
        lilyPond = "LilyPond",
        svg = "SVG",
    )

    private val style = """
        {x_campfire_start_of_groove: label="Am groove" time="3/4"}
        {x_campfire_track: kick: x . .}
        {x_campfire_track: bass: R . 5 .}
        {x_campfire_end_of_groove}
    """.trimIndent()

    private fun sectionsOf(text: String, shouldShowChords: Boolean) =
        prepareSongLyrics(song = ChordProParser.parse(text), shouldShowChords = shouldShowChords, labels = labels).sections

    @Test
    fun `a backing style is never drawn - with chords or lyrics only`() {
        val plain = "{title: Song}\n\n{sov}\n[Am]One\n[G]Two\n{eov}\n\n[C]Three"
        val withStyle = "{title: Song}\n{x_campfire_backing: Am groove}\n$style\n\n{sov}\n[Am]One\n$style\n[G]Two\n{eov}\n\n[C]Three\n$style"
        listOf(true, false).forEach { shouldShowChords ->
            assertEquals(sectionsOf(plain, shouldShowChords), sectionsOf(withStyle, shouldShowChords))
        }
    }
}
