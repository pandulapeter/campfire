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

import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals

class GroovePlayersTest {

    @Test
    fun `the lyric sections played over a hidden grid are named once each by their own titles in the order they play`() {
        assertEquals(listOf("Verse 1", "Chorus"), namesOf(SONG, groove = PAD))
    }

    @Test
    fun `an unlabelled grid standing in no named section is named by its number among the grids`() {
        assertEquals(listOf(GroovePlayer(null, 2, PartJump.Grid(1))), playersOf(SONG, groove = "Song groove"))
    }

    @Test
    fun `a groove no part plays names none`() {
        assertEquals(emptyList(), playersOf(SONG, groove = "Unplayed"))
    }

    @Test
    fun `an unlabelled grid is named by the section holding it and a labelled one by its label`() {
        assertEquals(listOf("Intro"), namesOf(BAND_SONG, groove = "Intro groove"))
        assertEquals(listOf("Riff", "Verse 1", "Verse 2"), namesOf(BAND_SONG, groove = "Main groove"))
    }

    @Test
    fun `the parts played over a hidden grid are named for themselves rather than for the grid`() {
        assertEquals(listOf("Chorus 1", "Solo", "Chorus 2"), namesOf(BAND_SONG, groove = "Chorus groove"))
    }

    @Test
    fun `each part named links to its place on the page`() {
        val players = playersOf(BAND_SONG, groove = "Main groove")
        assertEquals(PartJump.Grid(1), players.first().target)
        assertEquals(true, players.drop(1).all { it.target is PartJump.Lyrics })
    }

    private fun playersOf(text: String, groove: String?): List<GroovePlayer> {
        val reading = BackingDraftReading(text)
        val parts = songChartPartsOf(ChordProSongBlocks.blocksOf(text), chordLaneOf(text), reading.lyricSections, reading.song, LABELS, emptyList())
        return groovePlayersOf(reading, groove = groove, builtIns = emptyList(), parts = parts)
    }

    private fun namesOf(text: String, groove: String?) = playersOf(text, groove).map { it.name }

    private companion object {
        const val PAD = "Pad"
        val LABELS = DefaultSectionLabels(
            verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
            intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro",
        )
        val SONG = """
            {title: Players}
            {x_campfire_groove: Song groove}
            {x_campfire_start_of_groove: label="Song groove"}
            {x_campfire_track: bass: R . . .}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="$PAD"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="Unplayed"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_groove}

            {start_of_grid: label="Verse"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: Verse 1}
            {x_campfire_over: Verse}
            {x_campfire_groove: $PAD}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}

            {start_of_chorus: Chorus}
            {x_campfire_over: Verse}
            {x_campfire_groove: $PAD}
            [G]That saved a [C]wretch like me
            {end_of_chorus}

            {chorus}

            {start_of_grid}
            | D . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A rock song's shape: an intro of two grids, verses played over the second, and choruses over a hidden grid. */
        val BAND_SONG = """
            {title: Band}
            {x_campfire_groove: Main groove}
            {x_campfire_start_of_groove: label="Intro groove" time="4/4"}
            {x_campfire_track: guitar: x - x -}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="Main groove" time="4/4"}
            {x_campfire_track: kick: x . . .}
            {x_campfire_end_of_groove}
            {x_campfire_start_of_groove: label="Chorus groove" time="4/4"}
            {x_campfire_track: snare: . . X .}
            {x_campfire_end_of_groove}

            {start_of_intro: Intro}
            {start_of_grid}
            {x_campfire_groove: Intro groove}
            | G . . . | D . . . |
            {end_of_grid}
            {start_of_grid: Riff}
            | G . . . | C . . . |
            {end_of_grid}
            {end_of_intro}

            {start_of_verse}
            {x_campfire_over: Riff}
            She [G]was a fast [C]machine
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            {x_campfire_groove: Chorus groove}
            {x_campfire_hidden}
            | G . . . | D . . . |
            {end_of_grid}

            {start_of_chorus}
            [G]You shook me all [D]night long
            {end_of_chorus}

            {start_of_solo}
            {start_of_grid}
            {x_campfire_groove: Chorus groove}
            | G . . . | D . . . |
            {end_of_grid}
            {end_of_solo}

            {start_of_verse}
            {x_campfire_over: Riff}
            Working [G]double [C]time
            {end_of_verse}

            {start_of_chorus}
            [G]You shook me all [D]night long
            {end_of_chorus}
        """.trimIndent() + "\n"
    }
}
