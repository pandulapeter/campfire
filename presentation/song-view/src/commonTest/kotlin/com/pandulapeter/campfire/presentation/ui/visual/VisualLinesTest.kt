/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.songPartsOf
import com.pandulapeter.campfire.presentation.ui.songView.writtenPositionOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VisualLinesTest {

    private val song = "{title: Song}\n\n{start_of_verse}\n[G]One [C]two\n\nthree [*soft]four\n{end_of_verse}\n\n" +
        "{start_of_grid: Solo}\n| D | E |\n{end_of_grid}\n\n{start_of_chorus}\n[Am]Five six\n{end_of_chorus}\n\n{start_of_grid: Outro}\n| F |\n{end_of_grid}"

    private val blocks = ChordProSongBlocks.blocksOf(song)
    private val parts = songPartsOf(blocks, chordLaneOf(song), ChordProSungSections.sectionsOf(song))

    @Test
    fun `Up and Down go on through the lines typed into across stanza gaps and parts but never past the song`() {
        val typed = typedLinesOf(parts)
        assertEquals(listOf(3, 5, 13), typed)
        assertEquals(5, lineAcrossOf(typed, 3, isUp = false))
        assertEquals(13, lineAcrossOf(typed, 5, isUp = false))
        assertEquals(5, lineAcrossOf(typed, 13, isUp = true))
        assertEquals(null, lineAcrossOf(typed, 3, isUp = true))
        assertEquals(null, lineAcrossOf(typed, 13, isUp = false))
    }

    @Test
    fun `Up and Down go on through a chord row holding marks and a line written over several`() {
        val marked = "{start_of_verse}\n[G] [C] x2\nOne \\\n  two\nThree\n{end_of_verse}\n"
        val markedParts = songPartsOf(ChordProSongBlocks.blocksOf(marked), chordLaneOf(marked), ChordProSungSections.sectionsOf(marked))
        assertEquals(listOf(1, 2, 4), typedLinesOf(markedParts))
    }

    @Test
    fun `Up and Down go on into the lines of a part holding a grid`() {
        val gridded = "{start_of_verse}\nOne\n{end_of_verse}\n\n{start_of_grid: Solo}\n| G |\n{end_of_grid}\nSung over\n"
        val griddedParts = songPartsOf(ChordProSongBlocks.blocksOf(gridded), chordLaneOf(gridded), ChordProSungSections.sectionsOf(gridded))
        assertTrue(griddedParts[1] is SongPart.Grids)
        assertEquals(listOf(1, 7), typedLinesOf(griddedParts))
    }

    @Test
    fun `Paste lyrics is offered under an empty part but not under one holding a tab`() {
        val riff = "{title: Riff}\n\n{start_of_verse}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{end_of_verse}\n\n{start_of_chorus}\n{end_of_chorus}\n"
        val riffParts = songPartsOf(ChordProSongBlocks.blocksOf(riff), chordLaneOf(riff), ChordProSungSections.sectionsOf(riff))
        assertEquals(1, pasteTargetOf(riffParts))
    }

    @Test
    fun `an annotation opens its sheet on its words and a mark on its place among the marks`() {
        assertTrue(isEditableChord(lyricsAt(parts, 5)!!, 0))
        assertEquals(LyricChordPlace(5, 0, 6, "*soft"), lyricChordPlaceOf(5, lyricsAt(parts, 5)!!, 0))
        val row = ChordProLine.Lyrics(
            text = " ".repeat(12),
            chords = listOf(mark(0, "|:"), chord(3, "G"), chord(4, "C"), mark(5, ":|"), mark(8, "x2")),
        )
        assertFalse(isEditableChord(row, 3))
        assertEquals(LyricChordPlace(9, null, 5, ":|", mark = 1), lyricChordPlaceOf(9, row, 3))
        assertEquals(LyricChordPlace(9, 1, 4, "C"), lyricChordPlaceOf(9, row, 2))
    }

    @Test
    fun `the place a chord or a mark opens its sheet on names that one alone and a place to add one none`() {
        val row = ChordProLine.Lyrics(
            text = " ".repeat(12),
            chords = listOf(mark(0, "|:"), chord(3, "G"), chord(3, "G"), mark(5, ":|"), mark(8, "x2")),
        )
        listOf(row, lyricsAt(parts, 3)!!, lyricsAt(parts, 5)!!).forEach { line ->
            line.chords.indices.forEach { assertEquals(it, chordIndexOf(line, lyricChordPlaceOf(9, line, it))) }
        }
        assertEquals(null, chordIndexOf(row, LyricChordPlace(9, null, 3, null)))
        assertEquals(null, chordIndexOf(row, LyricChordPlace(9, 7, 3, "G")))
    }

    @Test
    fun `a chord asked for at the caret is the one standing there and a new one anywhere else`() {
        val line = lyricsAt(parts, 3)!!
        assertEquals(LyricChordPlace(3, 1, 4, "C"), caretChordPlaceOf(3, line, 4))
        assertEquals(LyricChordPlace(3, null, 2, null), caretChordPlaceOf(3, line, 2))
        // An annotation is no chord: the letter under it can still take one.
        assertEquals(LyricChordPlace(5, null, 6, null), caretChordPlaceOf(5, lyricsAt(parts, 5), 6))
    }

    @Test
    fun `a chord row goes on at its end`() {
        val row = ChordProLine.Lyrics(text = " ", chords = listOf(chord(0, "G"), chord(1, "C")))
        assertEquals(LyricChordPlace(2, null, 1, null), caretChordPlaceOf(2, row, 1))
        assertEquals(LyricChordPlace(2, 0, 0, "G"), caretChordPlaceOf(2, row, 0))
    }

    @Test
    fun `a chord on a line not yet written is read before the line under it or after its part’s last`() {
        val block = parts.indexOfFirst { part -> part.songBlock.lines.any { it.line == 3 } }
        val lines = parts[block].songBlock.lines.filter { it.lyrics != null }.map { it.line }
        assertEquals(lines.first() to -1, pendingReadingPlaceOf(parts, PendingLine(block, before = lines.first())))
        assertEquals(lines.last() to Int.MAX_VALUE, pendingReadingPlaceOf(parts, PendingLine(block, before = lines.last() + 1)))
    }

    private fun chord(position: Int, name: String) = ChordProLine.Lyrics.Chord(position = position, name = name, isAnnotation = false)

    private fun mark(position: Int, name: String) = ChordProLine.Lyrics.Chord(position = position, name = name, isAnnotation = true, isMark = true)

    @Test
    fun `a chord added goes after every bracket standing at or before its place`() {
        val line = lyricsAt(parts, 3)!!
        assertEquals(1, bracketAddedAt(line, 0))
        assertEquals(1, bracketAddedAt(line, 2))
        assertEquals(2, bracketAddedAt(line, 4))
    }

    @Test
    fun `Backspace under a stanza gap takes out the gap`() {
        val lines = (parts[0] as SongPart.Lyrics).songBlock.lines
        assertEquals(4, joinedLineOf(lines, 2)?.line)
        assertEquals(null, joinedLineOf(lines, 0))
    }

    @Test
    fun `typing goes on above a line deleted or else below it where it moves up or else ends`() {
        val lines = (parts[0] as SongPart.Lyrics).songBlock.lines
        assertEquals(3 to "One two".length, typedAfterDeletionOf(lines, 2))
        assertEquals(4 to 0, typedAfterDeletionOf(lines, 0))
        assertEquals(null, typedAfterDeletionOf((parts[2] as SongPart.Lyrics).songBlock.lines, 0))
    }

    @Test
    fun `each line is named by its index among its section’s lines as read and a blank line by none`() {
        val verse = parts[0].songBlock
        assertEquals(listOf(0, null, 2), sungLineIndicesOf(verse, ChordProParser.parse(song)))
    }

    @Test
    fun `a line after a text block is named past the text block’s prose`() {
        val text = "{start_of_verse}\n[G]One\n{start_of_textblock}\nSpoken words\n{end_of_textblock}\n[C]Two\n{end_of_verse}\n"
        val parsed = ChordProParser.parse(text)
        val verse = ChordProSongBlocks.blocksOf(text)[0]
        val indices = sungLineIndicesOf(verse, parsed)
        val read = verse.pieces.flatMap { (parsed.blocks[it] as ChordProBlock.Section).lines }
        assertEquals(listOf("One", "Two"), indices.map { (read[it!!] as ChordProLine.Lyrics).text })
    }

    @Test
    fun `a moved grid’s section is found where the parts it passed leave it`() {
        assertEquals(listOf(1, 3), parts.filterIsInstance<SongPart.Grids>().map { it.block })
        assertEquals(1, sectionAfterMove(parts, section = 0, offset = 2))
        assertEquals(0, sectionAfterMove(parts, section = 0, offset = -1))
        assertEquals(0, sectionAfterMove(parts, section = 1, offset = -2))
    }

    @Test
    fun `a place in padded words is a place in the written ones and the padding closing a piece the next chord’s`() {
        // Written "One two" with chords at 0 and 4, drawn padded "One   two" with them at 0 and 6.
        val padded = listOf(0, 6)
        val written = listOf(0, 4)
        assertEquals(2, writtenPositionOf(2, padded, written))
        assertEquals(4, writtenPositionOf(5, padded, written))
        assertEquals(5, writtenPositionOf(7, padded, written))
        assertEquals(3, writtenPositionOf(3, emptyList(), emptyList()))
    }
}
