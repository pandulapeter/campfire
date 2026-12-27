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
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How a printed song is drawn as the export screen's own options have it: its chords inline, on backgrounds, its words bold, its sections numbered. */
internal class PrintChordLooksTest {
    private val labels = PrintLabels("Key", "Transposition", "Capo", "Tempo", "120 BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"))
    private fun measure(text: String, style: PrintStyle) = text.count { it != '\u200B' && it != '\u2060' } * style.size * if (style.bold) 0.7f else 0.6f
    private val settings = PrintSettings(showMetadata = false, showKey = false, showTempo = false, showChordDiagrams = false, showScales = false)

    private suspend fun pageOf(text: String, settings: PrintSettings, chords: List<PrintChord> = emptyList()) = layoutPrintDocument(
        PrintSource("A song", songs = listOf(PrintSong("song.cho", "A song", null, song = ChordProParser.parse(text), chords = chords))),
        settings,
        labels,
        ::measure,
    ).pages.single()

    private fun PrintText.written() = text.filter { it != '\u2060' && it != '\u200B' }

    @Test
    fun `chords inline are written in brackets among the words and in bold`() = runTest {
        val page = pageOf("{sov}\n[Am]There is a [C]house\n{eov}", settings.copy(showChordsInline = true))
        val line = page.texts.single { "There" in it.text }
        assertEquals("[Am]There is a [C]house", line.written())
        assertEquals(listOf("[Am]", "[C]"), line.formatting.filter { it.style == Formatting.Style.BOLD }.map { line.text.substring(it.start, it.end) })
        assertTrue(page.texts.none { it.text == "Am" } && page.boxes.isEmpty())
    }

    @Test
    fun `chords inline keep the markup of the words they stand among and take no line of their own`() = runTest {
        val text = "{sov}\n[Am]There <i>is a [C]house</i>\nAnd more\n{eov}"
        val line = pageOf(text, settings.copy(showChordsInline = true)).texts.single { "There" in it.text }
        assertEquals(listOf("is a ", "house"), line.formatting.filter { it.style == Formatting.Style.ITALIC }.map { line.text.substring(it.start, it.end) })
        suspend fun heightOfLine(settings: PrintSettings) = pageOf(text, settings).texts.let { texts -> texts.single { "more" in it.text }.y - texts.first { it.text == "Verse" }.y }
        assertTrue(heightOfLine(settings.copy(showChordsInline = true)) < heightOfLine(settings))
    }

    @Test
    fun `a background stands behind each chord over the words and in a grid but behind no annotation`() = runTest {
        val page = pageOf("{sov}\n[Am]There [*slowly]is a [C]house\n{eov}", settings.copy(showChordBackgrounds = true))
        val chords = page.texts.filter { it.text == "Am" || it.text == "C" }
        assertEquals(2, page.boxes.size)
        page.boxes.sortedBy { it.x }.zip(chords.sortedBy { it.x }).forEach { (box, chord) ->
            assertTrue(box.x < chord.x && box.x + box.width > chord.x + measure(chord.text, chord.style))
            assertTrue((box.fillGray ?: 0) > chord.style.gray)
        }
        val grid = "{sog}\n| Am . | C . |\n{eog}"
        assertEquals(pageOf(grid, settings).boxes.size + 2, pageOf(grid, settings.copy(showChordBackgrounds = true)).boxes.size)
    }

    @Test
    fun `the backgrounds of two chords side by side do not touch`() = runTest {
        val boxes = pageOf("{sov}\n[Am]a[C]a[G]a\n{eov}", settings.copy(showChordBackgrounds = true)).boxes.sortedBy { it.x }
        assertEquals(3, boxes.size)
        boxes.zipWithNext().forEach { (left, right) -> assertTrue(left.x + left.width < right.x) }
    }

    @Test
    fun `a background stands in for the brackets of a chord inline which stay in the selectable text`() = runTest {
        val page = pageOf("{sov}\n[Am]There is a [C]house\n{eov}", settings.copy(showChordsInline = true, showChordBackgrounds = true))
        val line = page.texts.single { "There" in it.text }
        assertEquals("[Am]There is a [C]house", line.written())
        assertEquals("[][]", line.hidden.sorted().map { line.text[it] }.joinToString(""))
        assertEquals(2, page.boxes.size)
        val size = line.style.size
        // Over the whole of the name, and no further than its brackets.
        val character = size * 0.7f
        page.boxes.minBy { it.x }.let { box ->
            assertTrue(box.x > line.x && box.x < line.x + character)
            assertTrue(box.x + box.width > line.x + 3 * character && box.x + box.width < line.x + 4 * character)
        }
    }

    @Test
    fun `a line of chords inline too long for the page keeps every chord on a background of its own row`() = runTest {
        val text = "{sov}\n" + "[Am]word and [C]more ".repeat(12) + "\n{eov}"
        val page = pageOf(text, settings.copy(showChordsInline = true, showChordBackgrounds = true))
        val rows = page.texts.filter { "word" in it.text || "more" in it.text }
        assertTrue(rows.size > 1)
        assertEquals(24, page.boxes.size)
        page.boxes.forEach { box -> assertTrue(rows.any { box.y < it.y + it.style.size && box.y + box.height > it.y + it.style.size / 2 }) }
    }

    @Test
    fun `a row of chords inline standing side by side ends between two of them`() = runTest {
        listOf(false, true).forEach { hasBackgrounds ->
            val page = pageOf("{sov}\n" + "[Dsus4]".repeat(40) + "\n{eov}", settings.copy(showChordsInline = true, showChordBackgrounds = hasBackgrounds))
            val rows = page.texts.map { it.written() }.filter { "sus" in it }
            assertTrue(rows.size > 1)
            assertEquals(40, rows.sumOf { it.split("[Dsus4]").size - 1 })
            assertTrue(rows.all { it.replace("[Dsus4]", "").isBlank() }, rows.toString())
        }
    }

    @Test
    fun `a tab’s chords have no backgrounds and remarks stand over the words once the chords are hidden`() = runTest {
        val looks = settings.copy(showChordsInline = true, showChordBackgrounds = true)
        val tab = "{sot}\n   Am      C\ne|-0---0---0-|\nB|-1---1---1-|\n{eot}"
        assertTrue(pageOf(tab, looks).boxes.size > pageOf(tab, settings).boxes.size)
        assertEquals(pageOf(tab, settings.copy(showChords = false)).boxes.size, pageOf(tab, looks.copy(showChords = false)).boxes.size)
        assertTrue(pageOf("{sov}\n[Am]There [*slowly]is\n{eov}", looks.copy(showChords = false)).texts.none { "[slowly]" in it.written() })
    }

    @Test
    fun `hidden chords have neither backgrounds nor brackets`() = runTest {
        val page = pageOf("{sov}\n[Am]There is a [C]house\n{eov}", settings.copy(showChords = false, showChordsInline = true, showChordBackgrounds = true))
        assertEquals("There is a house", page.texts.single { "There" in it.text }.written())
        assertTrue(page.boxes.isEmpty())
    }

    @Test
    fun `bold lyrics print bold and stay regular in the selectable text`() = runTest {
        val text = "{sov}\n[Am]There is a [C]house\nIn New Orleans\n{eov}"
        val lines = pageOf(text, settings.copy(showLyricsBold = true)).texts.filter { "There" in it.text || "Orleans" in it.text }
        assertEquals(2, lines.size)
        lines.forEach { line ->
            assertFalse(line.style.bold)
            assertTrue(line.formatting.any { it.style == Formatting.Style.BOLD && it.start == 0 && it.end >= line.text.trimEnd('\u00A0', '\u2060').length })
        }
    }

    @Test
    fun `sections are numbered as the settings say`() = runTest {
        val text = "{sov}\nOne\n{eov}\n{sov}\nTwo\n{eov}"
        assertEquals(listOf("Verse 1", "Verse 2"), pageOf(text, settings).texts.map { it.text }.filter { "Verse" in it })
        assertEquals(listOf("Verse", "Verse"), pageOf(text, settings.copy(showSectionNumbers = false)).texts.map { it.text }.filter { "Verse" in it })
    }

    @Test
    fun `the diagrams name the degrees only where they are asked for`() = runTest {
        val text = "{key: C}\n[C]One [G7]two"
        val chords = printChordsOf(ChordProParser.parse(text), ChordNotation.STANDARD, ChordTuning.standard(ChordInstrument.GUITAR), emptyMap(), showsDegrees = true)
        val diagrams = settings.copy(showChordDiagrams = true)
        assertTrue(pageOf(text, diagrams, chords).texts.none { it.text == "V7" })
        assertTrue(pageOf(text, diagrams.copy(showChordDegrees = true), chords).texts.any { it.text == "V7" })
    }
}
