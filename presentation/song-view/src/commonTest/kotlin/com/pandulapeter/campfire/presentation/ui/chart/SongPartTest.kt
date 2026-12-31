/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongPartTest {

    private val song = "{start_of_grid: Intro}\n| G | C |\n{end_of_grid}\n\n{start_of_verse}\n{x_campfire_over: label=\"Intro\" times=\"2\"}\n{x_campfire_style: folk}\n" +
        "[G]One [C]two\n{end_of_verse}\n\n{start_of_verse}\n[G]Three [C]four\n{end_of_verse}\n\n{start_of_grid: Solo}\n| D |\n{end_of_grid}\n\n" +
        "[D]Five words of a paragraph\n\n{start_of_chorus}\n[D]Six\n{end_of_chorus}\n\n{chorus}"

    private val lane = chordLaneOf(song)!!
    private val lyrics = ChordProSungSections.sectionsOf(song)

    private val labels = DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
        intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro",
    )

    @Test
    fun `the parts are the song’s blocks in the order they are written with a recall found by its block`() {
        val parts = songPartsOf(ChordProSongBlocks.blocksOf(song), lane, lyrics)
        assertEquals(
            listOf("grid 0", "sung 1", "sung 2", "grid 1", "sung 4", "sung 5", "recall"),
            parts.map { part ->
                when (part) {
                    is SongPart.Grids -> "grid ${part.sections.single()}"
                    is SongPart.Lyrics -> if (part.lyric?.isRecall == true) "recall" else "sung ${part.lyric?.section}"
                }
            },
        )
        assertEquals(parts.indices.toList(), parts.map { it.block })
    }

    @Test
    fun `an empty section is a part of nothing sung and the sections after it keep their own`() {
        val withEmpty = song.replace("{start_of_verse}\n[G]Three", "{start_of_bridge}\n\n{end_of_bridge}\n\n{start_of_verse}\n[G]Three")
        val parts = songPartsOf(ChordProSongBlocks.blocksOf(withEmpty), chordLaneOf(withEmpty), ChordProSungSections.sectionsOf(withEmpty))
        assertEquals(
            listOf("grid 0", "sung 1", "empty", "sung 2", "grid 1", "sung 4", "sung 5", "recall"),
            parts.map { part ->
                when {
                    part is SongPart.Grids -> "grid ${part.sections.single()}"
                    part.songBlock.pieces.isEmpty() -> "empty"
                    (part as SongPart.Lyrics).lyric?.isRecall == true -> "recall"
                    else -> "sung ${part.lyric?.section}"
                }
            },
        )
    }

    @Test
    fun `a song with no grid is its lyric sections alone`() {
        val parts = songPartsOf(ChordProSongBlocks.blocksOf(song), null, lyrics)
        assertEquals(listOf(null, 1, 2, null, 4, 5, 5), parts.map { (it as SongPart.Lyrics).lyric?.section })
    }

    @Test
    fun `a row says the grid it is sung over with its times or no backing`() {
        assertEquals(SungBacking(grid = 0, times = 2, writtenTimes = 2, ordinal = 0), sungBackingOf(lyrics[0], lane))
        assertEquals(SungBacking(grid = null, times = 1, writtenTimes = null, ordinal = null), sungBackingOf(lyrics[1], lane))
        val dangling = ChordProSungSections.sectionsOf("{x_campfire_over: Nothing}\n[C]One").single()
        assertNull(sungBackingOf(dangling, lane).grid)
    }

    @Test
    fun `a row writing no times plays as many passes as its chords take`() {
        val text = "{start_of_grid: Riff}\n|: G | C :|\n{end_of_grid}\n\n{x_campfire_over: Riff}\n[G]One [C]two [G]three [C]four"
        val backing = sungBackingOf(ChordProSungSections.sectionsOf(text).single(), chordLaneOf(text)!!)
        assertEquals(SungBacking(grid = 0, times = 2, writtenTimes = null, ordinal = 0), backing)
    }

    @Test
    fun `a row sung over an ABC tune names the tune and offers it among the choices`() {
        val text = "{start_of_grid: Riff}\n| G | C |\n{end_of_grid}\n\n{start_of_abc}\nX:1\nT:Theme\nM:4/4\nK:G\nGABc|\n{end_of_abc}\n\n{x_campfire_over: label=\"theme\" times=\"3\"}\n[G]One"
        val tuneNames = ChordProSungSections.tuneNamesOf(text)
        val backing = sungBackingOf(ChordProSungSections.sectionsOf(text).single(), chordLaneOf(text)!!, tuneNames)
        assertEquals(SungBacking(grid = null, times = 3, writtenTimes = 3, ordinal = 0, tune = 0), backing)
        assertEquals(SungTarget(0, isTab = false, isTune = true), sungTuneChoicesOf(tuneNames).single().target)
    }

    @Test
    fun `rows are named as the song view numbers its sections and a paragraph by its first words`() {
        val titles = sungPartTitlesOf(ChordProParser.parse(song), lyrics, labels)
        assertEquals(listOf("Verse 1", "Verse 2", null, "Chorus"), listOf(1, 2, 4, 5).map { titles[it]?.name })
        assertEquals("Five words of a paragraph", titles[4]?.firstLyric)
    }

    @Test
    fun `the grids a row offers are the matching ones first and each by the name a directive finds it by`() {
        val choices = sungChoicesOf(lyrics[1], lane, ChordProSungSections.gridNamesOf(song), emptyMap())
        assertEquals(listOf("Intro", "Solo"), choices.map { it.name })
        assertEquals(listOf(1, null), choices.map { it.matchingTimes })
        val paragraph = sungChoicesOf(lyrics[2], lane, ChordProSungSections.gridNamesOf(song), emptyMap())
        assertEquals(listOf("Solo", "Intro"), paragraph.map { it.name })
        assertEquals(listOf(1, 0), paragraph.map { it.section })
    }

    @Test
    fun `an unlabelled grid is named after the song section it is the first of and any other is a grid`() {
        val text = listOf(
            "{start_of_intro: Intro}", "{start_of_grid}", "| G |", "{end_of_grid}", "{start_of_grid}", "| C |", "{end_of_grid}", "{end_of_intro}", "",
            "{start_of_solo}", "{start_of_grid}", "| D |", "{end_of_grid}", "{end_of_solo}", "",
            "{start_of_verse}", "{start_of_grid: Riff}", "| E |", "{end_of_grid}", "{end_of_verse}", "",
            "{start_of_grid}", "| A |", "{end_of_grid}",
        ).joinToString("\n")
        assertEquals(mapOf(0 to "Intro", 1 to "${labels.grid} 1", 2 to "Solo", 4 to "${labels.grid} 2"), gridTitlesOf(ChordProParser.parse(text), labels))
        assertEquals(mapOf(0 to labels.grid), gridTitlesOf(ChordProParser.parse("One [G]line\n\n{start_of_grid}\n| A |\n{end_of_grid}\n"), labels))
    }

    @Test
    fun `an unlabelled grid is numbered past the names other grids have`() {
        fun gridOf(label: String?, chord: String) = "{start_of_grid${label?.let { ": $it" }.orEmpty()}}\n| $chord |\n{end_of_grid}\n\n"
        val several = gridOf("${labels.grid} 1", "G") + gridOf(null, "C") + gridOf(null, "D") + gridOf("${labels.grid} 3", "E")
        assertEquals(mapOf(1 to "${labels.grid} 2", 2 to "${labels.grid} 4"), gridTitlesOf(ChordProParser.parse(several), labels))
        assertEquals(mapOf(1 to "${labels.grid} 1"), gridTitlesOf(ChordProParser.parse(gridOf(labels.grid, "G") + gridOf(null, "C")), labels))
    }

    @Test
    fun `a grid offered to sing over is titled as its head while its name stays the one a directive finds it by`() {
        val text = "{start_of_intro}\n{start_of_grid}\n| G | C |\n{end_of_grid}\n{end_of_intro}\n\n{start_of_verse}\n[G]One [C]two\n{end_of_verse}"
        val names = ChordProSungSections.gridNamesOf(text)
        val titles = gridTitlesOf(ChordProParser.parse(text), labels.copy(intro = "Bevezető"))
        val choice = sungChoicesOf(ChordProSungSections.sectionsOf(text).single(), chordLaneOf(text)!!, names, titles).single()
        assertEquals("intro", choice.name)
        assertEquals("Bevezető", choice.title)
    }

    @Test
    fun `the grids a row offers come matching first then close then the rest saying how many chords differ`() {
        val text = listOf(
            "{start_of_grid: Other}", "| A | B |", "{x_campfire_hidden}", "{end_of_grid}", "",
            "{start_of_grid: Close}", "| G | C | D | G |", "{x_campfire_hidden}", "{end_of_grid}", "",
            "{start_of_grid: Same}", "| G | C | D | Em |", "{x_campfire_hidden}", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: none}", "[G]One [C]two [D]three [Em]four", "{end_of_verse}",
        ).joinToString("\n")
        val choices = sungChoicesOf(ChordProSungSections.sectionsOf(text).single(), chordLaneOf(text)!!, ChordProSungSections.gridNamesOf(text), emptyMap())
        assertEquals(listOf("Same", "Close", "Other"), choices.map { it.name })
        assertEquals(listOf(null, 1, null), choices.map { it.differences })
    }

    @Test
    fun `a lyric section heard over its grid is lit with the pass heard`() {
        val heard = (0..5).map { lane.litSungOf(it) }
        assertEquals(listOf(null, null, LitSung(0, 1), LitSung(0, 1), LitSung(0, 2), LitSung(0, 2)), heard)
    }
}
