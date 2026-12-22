/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.TabEngraving
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The strokes drawn on a song's lines, on the rows the lines are printed in. */
internal class PrintMarksTest {
    private val labels = PrintLabels("Key", "Transposition", "Capo", "Tempo", "120 BPM", "Time", "Missing", DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
        solo = "Solo", outro = "Outro", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
    ))
    private fun measure(text: String, style: PrintStyle) = text.count { it != '\u200B' } * style.size * 0.6f
    private val settings = PrintSettings(showMetadata = false, showKey = false, showTempo = false, showChordDiagrams = false, showScales = false)

    private suspend fun pageOf(text: String, settings: PrintSettings = this.settings, areDrawingsShown: Boolean = true) = layoutPrintDocument(
        PrintSource("A song", songs = listOf(PrintSong("song.cho", "A song", null, song = ChordProParser.parse(text))), areDrawingsShown = areDrawingsShown),
        settings,
        labels,
        ::measure,
    ).pages.single()

    private fun PrintPage.lyric(start: String) = texts.single { it.text.startsWith(start) }

    @Test
    fun `a stroke is printed from its character on the baseline of its words with the chords shown and hidden`() = runTest {
        val text = "{soc}\n$DOT\n[Am]There is a [C]house\n{eoc}"
        listOf(settings, settings.copy(showChords = false)).forEach { settings ->
            val page = pageOf(text, settings)
            val words = page.lyric("There")
            val point = page.marks.single().points.single()
            assertEquals(words.x + 5 * words.style.size * 0.6f, point.x, 0.01f)
            assertEquals(words.y + words.style.size * TabEngraving.ASCENT_PER_EM, point.y, 0.01f)
        }
    }

    @Test
    fun `a stroke along a line wrapped in a narrow column is on every row of it`() = runTest {
        val words = List(20) { "word" }.joinToString(" ")
        val stroke = "{x_campfire_mark: tool=\"highlighter\" color=\"yellow\" at=\"0\" to=\"99\" span=\"5940\" path=\"0 -30 5940 0\"}"
        val page = pageOf("$stroke\n$words", settings.copy(columns = 3))
        val rows = page.texts.filter { it.text.startsWith("word") }
        assertTrue(rows.size > 1)
        assertEquals(rows.size, page.marks.size)
        rows.zip(page.marks).forEach { (row, mark) ->
            assertTrue(mark.points.all { it.y in row.y..row.y + row.style.size * 1.5f })
            assertTrue(maxOf(mark.left, mark.points.first().x) <= row.x + 0.01f)
        }
    }

    @Test
    fun `strokes hidden by the switch and those of a line the options hide are not printed`() = runTest {
        assertTrue(pageOf("$DOT\nThere is a house", areDrawingsShown = false).marks.isEmpty())
        assertTrue(pageOf("$DOT\n[Am] [C]\nThere is a house", settings.copy(showChords = false)).marks.isEmpty())
        assertEquals(1, pageOf("$DOT\n[Am] [C]\nThere is a house").marks.size)
    }

    private companion object {
        const val DOT = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"5\" path=\"0 0\"}"
    }
}
