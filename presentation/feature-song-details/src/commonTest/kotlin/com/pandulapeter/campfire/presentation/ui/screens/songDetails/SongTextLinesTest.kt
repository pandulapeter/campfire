/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongTextLinesTest {

    @Test
    fun `a line of lyrics on the page is its written line`() {
        val rows = rowsOf(showsChords = true)
        assertEquals(10, writtenLineOf(SONG, rows.sections, rows.pieceOf("Chorus two"), showsChords = true, SIZES))
        assertEquals(4, writtenLineOf(SONG, rows.sections, rows.pieceOf("Two line"), showsChords = true, SIZES))
    }

    @Test
    fun `lyrics-only mode counts past the lines that were only chords`() {
        val rows = rowsOf(showsChords = false)
        assertEquals(10, writtenLineOf(SONG, rows.sections, rows.pieceOf("Chorus two"), showsChords = false, SIZES))
        assertEquals(rows.pieceOf("Chorus two"), pieceOfWrittenLine(SONG, rows, line = 10, showsChords = false, SIZES))
    }

    @Test
    fun `lyrics-only mode counts a line of a picture and its chord`() {
        val song = "[G]One\n[G]<img src=a.png/>\n[D]\n[D]<img id=gone/>\nTwo"
        val rows = rowsOf(showsChords = false, song = song)
        assertEquals(4, writtenLineOf(song, rows.sections, rows.pieceOf("Two"), showsChords = false, SIZES))
        assertEquals(rows.pieceOf("Two"), pieceOfWrittenLine(song, rows, line = 4, showsChords = false, SIZES))
    }

    @Test
    fun `lyrics-only mode counts past a line of a missing picture and its chord`() {
        val song = "[G]One\n[G]<img src=gone.png/>\n<img src=gone.png/>\nTwo\nThree"
        val rows = rowsOf(showsChords = false, song = song)
        assertEquals(3, writtenLineOf(song, rows.sections, rows.pieceOf("Two"), showsChords = false, SIZES))
        assertEquals(rows.pieceOf("Two"), pieceOfWrittenLine(song, rows, line = 3, showsChords = false, SIZES))
    }

    @Test
    fun `a line after a comment cut its section is counted on through the pieces`() {
        val rows = rowsOf(showsChords = true)
        assertEquals(18, writtenLineOf(SONG, rows.sections, rows.pieceOf("Four"), showsChords = true, SIZES))
        assertEquals(rows.pieceOf("Four"), pieceOfWrittenLine(SONG, rows, line = 18, showsChords = true, SIZES))
    }

    @Test
    fun `a recalled chorus is its chorus line`() {
        val rows = rowsOf(showsChords = true)
        val recall = rows.pieces.first { it.section == rows.recallSection() }
        assertEquals(13, writtenLineOf(SONG, rows.sections, rows.pieces.last { it.section == rows.recallSection() }, showsChords = true, SIZES))
        assertEquals(recall, pieceOfWrittenLine(SONG, rows, line = 13, showsChords = true, SIZES))
    }

    @Test
    fun `a comment after the last section is the last line of lyrics above it and one further up the first below it`() {
        val song = "{comment: Slowly}\n\n[C]One\nTwo\n\n{comment: The end}\n\n{comment: Really}"
        listOf(true, false).forEach { showsChords ->
            val rows = rowsOf(showsChords, song)
            assertEquals(listOf(2, 2, 3, 3, 3), rows.pieces.map { writtenLineOf(song, rows.sections, it, showsChords, SIZES) })
        }
    }

    @Test
    fun `a caret in the header is the first piece and one on a blank line the last line of lyrics before it`() {
        val rows = rowsOf(showsChords = true)
        assertEquals(rows.pieces.first(), pieceOfWrittenLine(SONG, rows, line = 0, showsChords = true, SIZES))
        assertEquals(rows.pieceOf("Two line"), pieceOfWrittenLine(SONG, rows, line = 6, showsChords = true, SIZES))
        assertEquals(rows.pieceOf("One line"), pieceOfWrittenLine(SONG, rows, line = 2, showsChords = true, SIZES))
    }

    @Test
    fun `every line of lyrics comes back to its own piece`() = listOf(true, false).forEach { showsChords ->
        val rows = rowsOf(showsChords)
        rows.pieces.filter { piece -> rows.lyricAt(piece) != null && piece.section != rows.recallSection() }.forEach { piece ->
            val line = writtenLineOf(SONG, rows.sections, piece, showsChords, SIZES)
            assertEquals(piece, line?.let { pieceOfWrittenLine(SONG, rows, it, showsChords, SIZES) }, "${rows.lyricAt(piece)} came back elsewhere")
        }
    }

    @Test
    fun `rows still laid out of the text before lines were written above it hold no piece of the line`() {
        val rows = rowsOf(showsChords = true)
        val written = SONG.replace("[C]Two line", "Written above\n[C]Two line")
        val line = written.lines().indexOf("[C]Two line")
        assertNull(pieceOfWrittenLine(written, rows, line, showsChords = true, SIZES))
        assertEquals(rows.pieceOf("Two line"), pieceOfWrittenLine(SONG, rows, SONG.lines().indexOf("[C]Two line"), showsChords = true, SIZES))
    }

    /** The song laid out one piece per item, as a single column cuts it. */
    private fun rowsOf(showsChords: Boolean, song: String = SONG): SongRows {
        val sections = prepareSongLyrics(ChordProParser.parse(song), shouldShowChords = showsChords, labels = LABELS, imageSizes = SIZES).sections
        var top = 0
        val pieces = sections.flatMapIndexed { index, section ->
            val count = (section as? RenderSection.Lines)?.itemCount?.coerceAtLeast(1) ?: 1
            List(count) { item -> SongPiece(start = top, end = top + 10, section = index, items = item..item).also { top += 10 } }
        }
        return SongRows(pieces = pieces, sections = sections)
    }

    private fun SongRows.lyricAt(piece: SongPiece) =
        ((sections[piece.section] as? RenderSection.Lines)?.sectionItems?.getOrNull(piece.items.first) as? SectionItem.Line)?.line?.let { it as? ChordProLine.Lyrics }?.text

    private fun SongRows.pieceOf(lyric: String) = pieces.first { lyricAt(it) == lyric }

    /** The chorus recalled, the second section that holds its first line. */
    private fun SongRows.recallSection() =
        sections.indexOfLast { section -> (section as? RenderSection.Lines)?.lines?.any { (it as? ChordProLine.Lyrics)?.text == "Chorus one" } == true }
}

private val SONG = listOf(
    "{title: Test}",
    "",
    "{start_of_verse}",
    "[Am]One line",
    "[C]Two line",
    "{end_of_verse}",
    "",
    "{start_of_chorus}",
    "[G]Chorus one",
    "[D]",
    "Chorus two",
    "{end_of_chorus}",
    "",
    "{chorus}",
    "",
    "{start_of_verse}",
    "Three",
    "{comment: between}",
    "Four",
    "{end_of_verse}",
).joinToString("\n")

/** The pictures the library has: any other a song names is missing. */
private val SIZES = mapOf("a.png" to SongImageSize.Known(24, 24))

private val LABELS = DefaultSectionLabels(
    verse = "Verse",
    chorus = "Chorus",
    bridge = "Bridge",
    tab = "Tab",
    grid = "Grid",
    intro = "Intro",
    preChorus = "Pre-chorus",
    solo = "Solo",
    outro = "Outro",
    abc = "ABC notation",
    lilyPond = "LilyPond",
    svg = "SVG",
)
