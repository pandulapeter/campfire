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

    @Test
    fun `a stroke on a tab is printed from where it starts - on the system its middle is in`() = runTest {
        val staff = List(6) { "e|" + "--$it--|".repeat(30) }.joinToString("\n")
        val first = "{x_campfire_mark: tool=\"pen\" color=\"red\" path=\"100 50\"}"
        val far = "{x_campfire_mark: tool=\"pen\" color=\"blue\" path=\"0 1500\"}"
        val page = pageOf("$first\n$far\n{sot: Riff}\n$staff\n{eot}", settings.copy(columns = 2))
        val label = page.texts.first { it.text == "Riff" }
        val (near, below) = page.marks.map { it.points.single() }
        val size = page.marks.first().fontSize
        assertEquals(size, near.x - label.x, 0.01f)
        assertEquals(size * 14.5f, below.y - near.y, 0.01f)
        assertTrue(near.y > label.y && page.rules.size > 6)
    }

    @Test
    fun `strokes on a grid and on notation are printed with them and hidden with them`() = runTest {
        val dot = "{x_campfire_mark: tool=\"pen\" color=\"red\" path=\"0 40\"}"
        val text = "Words\n\n{soc}\n$dot\n{sog}\n| C . | G . |\n{eog}\nMore\n{eoc}\n\n$dot\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}"
        val all = settings.copy(showSheetMusic = true)
        assertEquals(2, pageOf(text, all).marks.size)
        assertEquals(1, pageOf(text, all.copy(showSheetMusic = false)).marks.size)
        assertEquals(1, pageOf(text, all.copy(showChords = false)).marks.size)
        assertTrue(pageOf(text, all, areDrawingsShown = false).marks.isEmpty())
    }

    @Test
    fun `a stroke on the second part of a tab cut by a blank line is printed on it`() = runTest {
        val dot = "{x_campfire_mark: tool=\"pen\" color=\"red\" path=\"0 1600\"}"
        val page = pageOf("$dot\n{sot}\ne|-0-|\nB|-1-|\n\ne|-2-|\nB|-3-|\n{eot}")
        val second = page.texts.first { it.text == "e|-2-|" }
        assertEquals(1, page.marks.size)
        assertTrue(page.marks.single().points.single().y >= second.y - second.style.size)
    }

    private companion object {
        const val DOT = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"5\" path=\"0 0\"}"
    }
}
