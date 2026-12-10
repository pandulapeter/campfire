/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SungLinePlacesTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
        solo = "Solo", outro = "Outro", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
    )

    private val text = listOf(
        "{start_of_grid: label=\"Intro\"}", "| C | G | C |", "{end_of_grid}", "",
        "{start_of_chorus}", "{x_campfire_over: Intro}", "[C]One", "[G]", "[C]Three", "{end_of_chorus}", "",
        "{start_of_verse}", "Not sung over anything", "{end_of_verse}", "",
        "{chorus}",
    ).joinToString("\n")

    /** The rows of [text]'s sections laid out one whole section a piece, with where its lines sung over a grid are drawn. */
    private fun rowsOf(shouldShowChords: Boolean): SongRows {
        val sections = prepareSongLyrics(ChordProParser.parse(text), shouldShowChords = shouldShowChords, labels = labels).sections
        val pieces = sections.mapIndexed { index, section ->
            SongPiece(start = index * 100, end = index * 100 + 99, section = index, items = 0 until ((section as? RenderSection.Lines)?.itemCount ?: 1))
        }
        return SongRows(pieces = pieces, sungLines = sungLinePlacesOf(sections))
    }

    @Test
    fun `a line sung over a grid is found where each play of its section draws it`() {
        val rows = rowsOf(shouldShowChords = true)
        val chorus = rows.pieceOfSungLine(SungLine(ordinal = 0, line = 2), occurrence = 0)!!
        val recall = rows.pieceOfSungLine(SungLine(ordinal = 0, line = 2), occurrence = 1)!!
        assertEquals(1, chorus.section)
        assertEquals(3, recall.section)
        assertEquals(chorus, rows.pieceOfSungLine(SungLine(ordinal = 0, line = 2), occurrence = 5))
        assertNull(rows.pieceOfSungLine(SungLine(ordinal = 1, line = 0), occurrence = 0))
    }

    @Test
    fun `a line the page leaves out is followed by the one before it`() {
        val rows = rowsOf(shouldShowChords = false)
        assertEquals(rows.pieceOfSungLine(SungLine(0, 0), occurrence = 1), rows.pieceOfSungLine(SungLine(0, 1), occurrence = 1))
        assertEquals(setOf(SungLine(0, 0), SungLine(0, 2)), rows.sungLines.keys)
    }
}
