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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import kotlin.test.Test
import kotlin.test.assertEquals

class SongTextPlayheadTest {

    /** The song as its file holds it, in the standard notation. */
    private val file = listOf(
        "{title: Paper boats}",
        "{key: E}",
        "",
        "{start_of_grid: label=\"Intro\"}",
        "| B . Bb . | F#m7 | C/E . D . |",
        "{end_of_grid}",
        "",
        "{start_of_verse}",
        "{x_campfire_over: Intro}",
        "[B]Paper boats [Bb]on the river",
        "[F#m7]Lanterns on the water",
        "[C/E]Drifting [D]home",
        "{end_of_verse}",
    ).joinToString("\n")

    /** What [notation]'s field shows of the file, and what it lights at the whole song's bar [songBar]. */
    private fun lit(notation: ChordNotation, songBar: Int, isTabAlone: Boolean = false): Pair<String, String?> {
        val shown = ChordProNotation.convertText(file, ChordNotation.STANDARD, notation)
        val highlights = songTextHighlightsOf(
            ranges = SongTextRanges.of(shown = shown, standard = file, tabs = null),
            step = HeardStep(loopBar = songBar, barIntoSection = 0, step = 0),
            songBar = songBar,
            fraction = 0.0,
            lightsTracks = false,
            isTabAlone = isTabAlone,
        )
        return shown to highlights?.bar?.let(shown::substring)
    }

    private fun assertLitAsWritten(notation: ChordNotation) {
        val (shown, _) = lit(notation, songBar = 0)
        val lines = shown.lines()
        val bars = lines[4].split('|').drop(1).dropLast(1)
        bars.forEachIndexed { bar, written -> assertEquals(written, lit(notation, songBar = bar).second, "Bar $bar in $notation.") }
        (0..2).forEach { line -> assertEquals(lines[9 + line], lit(notation, songBar = bars.size + line).second, "Line $line in $notation.") }
    }

    @Test
    fun `the bar and the line heard are lit where the standard notation writes them`() = assertLitAsWritten(ChordNotation.STANDARD)

    @Test
    fun `the bar and the line heard are lit where German notation writes them`() = assertLitAsWritten(ChordNotation.GERMAN)

    @Test
    fun `the bar and the line heard are lit where Latin notation writes them`() = assertLitAsWritten(ChordNotation.LATIN)

    @Test
    fun `a tab looping alone lights no grid bar or sung line of the same number`() =
        (0..5).forEach { bar -> assertEquals(null, lit(ChordNotation.STANDARD, songBar = bar, isTabAlone = true).second, "Bar $bar.") }
}
