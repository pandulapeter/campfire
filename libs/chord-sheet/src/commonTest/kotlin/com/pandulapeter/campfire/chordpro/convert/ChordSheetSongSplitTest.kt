/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertTrue

class ChordSheetSongSplitTest {

    private fun line(text: String, size: Double, baseline: Double, bold: Boolean = false) = ChordSheet.Line(
        spans = text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), 20.0 + index * size * 0.6, 20.0 + (index + 1) * size * 0.6, size, isBold = bold) },
        baseline = baseline,
    )

    private fun smallPrint(from: Double) = (0 until 40).map { line("Some small print about the cookies this page keeps, line $it", size = 6.0, baseline = from + it * 8.0) }

    @Test
    fun `a song printed beside a box of small print is not cut at every lyric under its chord row`() {
        // The page's only text in the song's size besides it is a line atop each page, which the small print makes stand out.
        val song = listOf("Am" to "Walking down the road", "G" to "Under the stars", "C" to "Singing all along", "F" to "Until the night is gone")
            .flatMapIndexed { index, (chord, lyric) ->
                listOf(line(chord, size = 9.0, baseline = 400.0 + index * 24.0, bold = true), line(lyric, size = 9.0, baseline = 412.0 + index * 24.0))
            }
        val pages = listOf(
            ChordSheet.Page(listOf(line("Back to the lyrics", size = 9.0, baseline = 20.0)) + smallPrint(from = 40.0) + song),
            ChordSheet.Page(listOf(line("More songs like it", size = 9.0, baseline = 20.0)) + smallPrint(from = 40.0)),
        )
        val songs = ChordSheetConverter.convert(ChordSheet(pages), guessesTitle = false)
        assertTrue(songs.any { "[Am]Walking down the road\n[G]Under the stars\n[C]Singing" in it }, songs.joinToString("\n---\n"))
    }
}
