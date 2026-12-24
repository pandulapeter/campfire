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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals

class StylePlayersTest {

    @Test
    fun `the lyric sections played over a hidden grid are named once each by their own titles in the order they play`() {
        assertEquals(listOf("Verse 1", "Chorus"), namesOf(SONG, styleName = PAD))
    }

    @Test
    fun `an unlabelled grid standing in no named section is named by its number among the grids`() {
        assertEquals(listOf(StylePlayer(null, 2, PartJump.Grid(1))), playersOf(SONG, styleName = "Song style"))
    }

    @Test
    fun `a grid with no bars is not counted so that a later grid is numbered and linked as the page has it`() {
        val text = """
            {title: Empty}
            {x_campfire_style: Song style}
            {x_campfire_start_of_style: label="Song style"}
            {x_campfire_track: bass: R . . .}
            {x_campfire_end_of_style}

            {start_of_grid}
            {end_of_grid}

            {start_of_grid}
            | D . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
        assertEquals(listOf(StylePlayer(null, 1, PartJump.Grid(0))), playersOf(text, styleName = "Song style"))
    }

    @Test
    fun `a style no part plays names none`() {
        assertEquals(emptyList(), playersOf(SONG, styleName = "Unplayed"))
    }

    @Test
    fun `an unlabelled grid is named by the section holding it and a labelled one by its label`() {
        assertEquals(listOf("Intro"), namesOf(BAND_SONG, styleName = "Intro style"))
        assertEquals(listOf("Riff", "Verse 1", "Verse 2"), namesOf(BAND_SONG, styleName = "Main style"))
    }

    @Test
    fun `the parts played over a hidden grid are named for themselves rather than for the grid`() {
        assertEquals(listOf("Chorus 1", "Solo", "Chorus 2"), namesOf(BAND_SONG, styleName = "Chorus style"))
    }

    @Test
    fun `a tab playing at its place is named among the parts of its style`() {
        val text = """
            {title: Tab}
            {x_campfire_start_of_style: label="$PAD"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_style}

            {start_of_grid: label="Verse"}
            | D . . . |
            {end_of_grid}

            {start_of_tab: Riff}
            {x_campfire_style: $PAD}
            e|-0-2-3-2-|
            B|-0-0-0-0-|
            G|---------|
            D|---------|
            A|---------|
            E|---------|
            {end_of_tab}
        """.trimIndent() + "\n"
        assertEquals(listOf("Riff"), playersOf(text, styleName = PAD, tabs = READER).map { it.name })
        assertEquals(listOf("Verse"), playersOf(text, styleName = null, tabs = READER).map { it.name })
    }

    @Test
    fun `an unlabelled tab is named by the section it is`() {
        val tab = "{start_of_tab}\ne|-0-2-3-2-|\nB|-0-0-0-0-|\nG|---------|\nD|---------|\nA|---------|\nE|---------|\n{end_of_tab}\n"
        val text = "{title: Tab}\n\n{start_of_intro}\n$tab{end_of_intro}\n\n{start_of_verse}\n$tab{end_of_verse}\n\n{start_of_verse}\n[G]Words\n{end_of_verse}\n"
        assertEquals(listOf("Intro", "Verse 1"), playersOf(text, styleName = null, tabs = READER).map { it.name })
    }

    @Test
    fun `a style of another meter than the song’s cannot be its default and one that is plays nowhere`() {
        val reading = BackingDraftReading(SONG)
        assertEquals(listOf(DefaultStyleFit.FITS, DefaultStyleFit.FITS), listOf("Song style", PAD).map { defaultStyleFitOf(reading, reading.styleNamed(it)) })
        assertEquals(DefaultStyleFit.OTHER_METER, defaultStyleFitOf(reading, reading.styleNamed(PAD)?.copy(beats = 3)))
        assertEquals(DefaultStyleFit.UNFIT_DEFAULT, defaultStyleFitOf(reading, reading.styleNamed("Song style")?.copy(beats = 3)))
        assertEquals(null, defaultStyleFitOf(reading, style = null))
    }

    @Test
    fun `each part named links to its place on the page`() {
        val players = playersOf(BAND_SONG, styleName = "Main style")
        assertEquals(PartJump.Grid(1), players.first().target)
        assertEquals(true, players.drop(1).all { it.target is PartJump.Lyrics })
    }

    @Test
    fun `a style that is a built-in but for its name says which until a step of it is edited`() {
        assertEquals("Rock", builtInSameAs(styleOf(name = "Main style", bass = "R . 5 ."), builtIns))
        assertEquals(null, builtInSameAs(styleOf(name = "Main style", bass = "R . 5 R"), builtIns))
    }

    @Test
    fun `a style named as the built-in it is does not say so twice`() {
        assertEquals(null, builtInSameAs(styleOf(name = "Rock", bass = "R . 5 ."), builtIns))
    }

    private val builtIns = listOf("folk" to styleOf(name = "Folk", bass = "R . . ."), "rock" to styleOf(name = "Rock", bass = "R . 5 ."))

    private fun styleOf(name: String, bass: String) =
        ChordProBacking.stylesIn("{x_campfire_start_of_style: label=\"$name\"}\n{x_campfire_track: bass: $bass}\n{x_campfire_end_of_style}\n").single()

    private fun playersOf(text: String, styleName: String?, tabs: TabPlayer? = null): List<StylePlayer> {
        val reading = BackingDraftReading(text)
        val parts = songChartPartsOf(ChordProSongBlocks.blocksOf(text), chordLaneOf(text), reading.lyricSections, reading.song, LABELS, emptyList(), emptyMap())
        return stylePlayersOf(reading, styleName = styleName, builtIns = emptyList(), parts = parts, tabs = tabs)
    }

    private fun namesOf(text: String, styleName: String?) = playersOf(text, styleName).map { it.name }

    private companion object {
        val READER = TabPlayer(
            selectors = listOf("guitar"),
            tuning = null,
            hidesTabs = false,
            assumedTuning = { notes, _ -> TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)).takeIf { it.strings.size == notes.size } },
            stringName = { it.toString() },
            notation = ChordNotation.STANDARD,
        )
        const val PAD = "Pad"
        val LABELS = DefaultSectionLabels(
            verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
            intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro",
        )
        val SONG = """
            {title: Players}
            {x_campfire_style: Song style}
            {x_campfire_start_of_style: label="Song style"}
            {x_campfire_track: bass: R . . .}
            {x_campfire_end_of_style}
            {x_campfire_start_of_style: label="$PAD"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_style}
            {x_campfire_start_of_style: label="Unplayed"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_style}

            {start_of_grid: label="Verse"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: Verse 1}
            {x_campfire_over: Verse}
            {x_campfire_style: $PAD}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}

            {start_of_chorus: Chorus}
            {x_campfire_over: Verse}
            {x_campfire_style: $PAD}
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
            {x_campfire_style: Main style}
            {x_campfire_start_of_style: label="Intro style" time="4/4"}
            {x_campfire_track: guitar: x - x -}
            {x_campfire_end_of_style}
            {x_campfire_start_of_style: label="Main style" time="4/4"}
            {x_campfire_track: kick: x . . .}
            {x_campfire_end_of_style}
            {x_campfire_start_of_style: label="Chorus style" time="4/4"}
            {x_campfire_track: snare: . . X .}
            {x_campfire_end_of_style}

            {start_of_intro: Intro}
            {start_of_grid}
            {x_campfire_style: Intro style}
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
            {x_campfire_style: Chorus style}
            {x_campfire_hidden}
            | G . . . | D . . . |
            {end_of_grid}

            {start_of_chorus}
            [G]You shook me all [D]night long
            {end_of_chorus}

            {start_of_solo}
            {start_of_grid}
            {x_campfire_style: Chorus style}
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
