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
    fun `a stroke over several lines is printed from the first to the last with the chords shown - hidden - or wrapped`() = runTest {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" down=\"3\" drop=\"900\" path=\"-50 -80 0 1000\"}"
        val text = "{soc}\n$stroke\n[Am]There is a [C]house\n\n[G] [D]\nThey call the Rising Sun they call the Rising Sun\nAnd it’s been\n{eoc}"
        listOf(settings, settings.copy(showChords = false), settings.copy(lineSpacing = 4), settings.copy(columns = 3)).forEach { settings ->
            val page = pageOf(text, settings)
            val size = page.lyric("There").style.size
            val top = page.lyric("There").y + size * TabEngraving.ASCENT_PER_EM - 0.8f * size
            val bottom = page.lyric("And").y + size * TabEngraving.ASCENT_PER_EM + 0.2f * size
            page.marks.forEach { mark ->
                assertEquals(listOf(page.lyric("There").x - 0.5f * size, page.lyric("There").x - 0.5f * size), mark.points.map { it.x }, "$settings")
                assertEquals(top, mark.points.first().y, 0.05f)
                assertEquals(bottom, mark.points.last().y, 0.05f)
            }
            assertTrue(page.marks.size > 3 && page.marks.first().top.isInfinite() && page.marks.last().bottom.isInfinite())
            page.marks.zipWithNext().forEach { (mark, next) -> assertEquals(mark.bottom, next.top, 0.01f) }
        }
    }

    @Test
    fun `a stroke on a chord’s name is printed on it at any distance and not without the chords`() = runTest {
        val text = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"11\" row=\"chords\" path=\"0 0\"}\n[Am]There is a [C]house"
        listOf(settings, settings.copy(chordDistance = 4)).forEach { settings ->
            val page = pageOf(text, settings)
            val name = page.texts.single { it.text == "C" }
            val point = page.marks.single().points.single()
            assertEquals(name.x, point.x, 0.01f)
            assertEquals(name.y + name.style.size * TabEngraving.ASCENT_PER_EM, point.y, 0.01f)
        }
        assertTrue(pageOf(text, settings.copy(showChords = false)).marks.isEmpty())
        val noted = text.replace("[Am]", "[*Softly]")
        assertTrue(pageOf(noted, settings.copy(showChords = false, showComments = true)).marks.isEmpty())
        assertEquals(1, pageOf(noted.replace("at=\"11\"", "at=\"0\""), settings.copy(showChords = false, showComments = true)).marks.size)
    }

    @Test
    fun `strokes hidden by the switch or left out of the PDF and those of a line the options hide are not printed`() = runTest {
        assertTrue(pageOf("$DOT\nThere is a house", areDrawingsShown = false).marks.isEmpty())
        assertTrue(pageOf("$DOT\nThere is a house", settings.copy(showDrawings = false)).marks.isEmpty())
        assertTrue(pageOf("$DOT\n[Am] [C]\nThere is a house", settings.copy(showChords = false)).marks.isEmpty())
        assertEquals(1, pageOf("$DOT\n[Am] [C]\nThere is a house").marks.size)
    }

    @Test
    fun `a stroke on a tab is printed on its note in whichever system and column that is`() = runTest {
        val staff = listOf("e|" + "--0--|".repeat(30) + "-12-|", "B|" + "-----|".repeat(30) + "----|").joinToString("\n")
        val text = "${stroke("note", 0)}\n${stroke("note", 30)}\n{sot: Riff}\n$staff\n{eot}"
        listOf(1, 2, 3).forEach { columns ->
            val page = pageOf(text, settings.copy(columns = columns))
            val frets = page.texts.filter { it.text.trim('-', '|', 'e').isNotEmpty() && it.text != "Riff" }
            val (first, last) = page.marks.map { it.points.single() }
            assertTrue(first.y < last.y || first.x < last.x)
            listOf(first to "0", last to "12").forEach { (point, fret) ->
                assertTrue(frets.any { fret in it.text && point.y in it.y..it.y + it.style.size * 1.5f && point.x in it.x..it.x + measure(it.text, it.style) }, "$columns $fret $point")
            }
        }
    }

    @Test
    fun `strokes on a grid are printed on their bars and hidden with them and those on a tune not engraved not at all`() = runTest {
        val text = "Words\n\n{soc}\n${stroke("bar", 1)}\n{sog}\n| C . | G . |\n{eog}\nMore\n{eoc}\n\n${stroke("note", 0)}\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}"
        val page = pageOf(text)
        val name = page.texts.single { it.text == "G" }
        val point = page.marks.single().points.single()
        assertTrue(point.x > name.x - name.style.size && point.y in name.y - name.style.size..name.y + name.style.size * 2)
        assertTrue(pageOf(text, settings.copy(showChords = false)).marks.isEmpty())
        assertTrue(pageOf(text, areDrawingsShown = false).marks.isEmpty())
        assertTrue(pageOf(text, settings.copy(showDrawings = false)).marks.isEmpty())
    }

    @Test
    fun `a stroke on the second part of a tab cut by a blank line is printed on it`() = runTest {
        val page = pageOf("${stroke("note", 1)}\n{sot}\ne|-0-|\nB|-1-|\n\ne|-2-|\nB|-3-|\n{eot}")
        val second = page.texts.first { it.text == "e|-2-|" }
        val point = page.marks.single().points.single()
        assertEquals(second.x + 3.5f * second.style.size * 0.6f, point.x, 0.01f)
        assertTrue(point.y in second.y..second.y + second.style.size * 1.5f)
    }

    @Test
    fun `a stroke on a line of preformatted text is printed on it`() = runTest {
        val page = pageOf("${stroke("line", 1)}\n{start_of_ly}\nfirst line\nsecond line\n{end_of_ly}", settings.copy(showSheetMusic = true))
        val second = page.texts.single { it.text == "second line" }
        val point = page.marks.single().points.single()
        assertEquals(second.x, point.x, 0.01f)
        assertTrue(point.y in second.y..second.y + second.style.size * 1.5f)
    }

    private fun stroke(anchor: String, position: Int) = "{x_campfire_mark: tool=\"pen\" color=\"red\" $anchor=\"$position\" path=\"0 0\"}"

    private companion object {
        const val DOT = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"5\" path=\"0 0\"}"
    }
}
