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

import com.pandulapeter.campfire.chordpro.language.BidiOrder
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.pageSong.textLinesOf

/**
 * A plain text laid out in character columns, as it shows in a monospace display.
 *
 * A text whose letters (its chord rows' aside) mostly read from the right is laid out as a right-to-left display shows it, every line aligned
 * to the right edge, since that is the display its chord rows were typed to line up in: a Hebrew site shows the sheet
 * from the right, and an author typing one sees it so. A chord row of two chords or more is one left-to-right run there,
 * drawn from its left end, so its chords stand over the syllables they were typed over only where it is read by its
 * columns on the screen; read by its characters' indices it would set them in the opposite order. Each line keeps its
 * text in reading order, written over its characters where they show ([ChordSheet.Span.pieces]) wherever that is not
 * the order they show in, and the converter sets its chords by where they stand, as it reads a PDF. So does a line of
 * mostly right-to-left words under a chord row of a page known to be drawn from the left ([fromTheLeft]).
 */
internal object ChordSheetPlainText {
    /** The lines of [text] in the columns of a display of [direction], which its letters tell where it is null. */
    fun lines(text: String, direction: WritingDirection?): List<ChordSheet.Line> {
        val lines = ChordSheetSpelledChords.lines(ChordProTextExport.lines(textLinesOf(text).map(::withoutMarks)))
        // Chord names are music, written from the left in any sheet, and would otherwise outvote a short Hebrew lyric.
        val words = lines.filterNot { ChordSheetConverter.isChordLine(it.replace('\u00a0', ' ')) }.joinToString("\n")
        return when (direction ?: writingDirectionOf(words)) {
            WritingDirection.LEFT_TO_RIGHT -> if (direction == null) lines.map(::leftToRight) else fromTheLeft(lines)
            WritingDirection.RIGHT_TO_LEFT -> fromTheRight(lines)
        }
    }

    /**
     * [line] without the direction marks a page may write behind each name of a row (`G\u200e   A7\u200e`), which order
     * nothing where no letter reads from the right and would leave the name unread.
     */
    private fun withoutMarks(line: String) = if (line.any { it != RIGHT_TO_LEFT_MARK && isStrongRtl(it.code) }) line else line.filter { it != LEFT_TO_RIGHT_MARK && it != RIGHT_TO_LEFT_MARK }

    /**
     * [lines] of a page as the left-to-right display it is known to have shows them, which draws the right-to-left words of a
     * line from their right all the same: a line mostly of such words right under a chord row has each of its letters where it
     * is drawn, under its own chord. Any other line keeps the order it is typed in: a chord over the one Hebrew word of an
     * English line is that word's, not the letter's drawn under it, which its name's length would pick.
     */
    private fun fromTheLeft(lines: List<String>): List<ChordSheet.Line> {
        fun isRow(line: String) = ChordSheetChordWords.chordRow(line.replace('\u00a0', ' ')) != null
        return lines.mapIndexed { index, line ->
            if (index > 0 && writingDirectionOf(line) == WritingDirection.RIGHT_TO_LEFT && isRow(lines[index - 1]) && !isRow(line)) {
                drawn(ChordSheetColumns.of(line, expandsTabs = true), WritingDirection.LEFT_TO_RIGHT, left = 0)
            } else {
                leftToRight(line)
            }
        }
    }

    /** [lines] as a right-to-left display shows them. */
    private fun fromTheRight(lines: List<String>): List<ChordSheet.Line> {
        // A row of starred chords (`Em*`) is one too, which the converter reads as it reads any other.
        // A page pads its rows with no-break spaces too, which a row of chords is judged without.
        val rows = lines.map { it.replace('\u00a0', ' ') }
        val isChordRow = rows.map { line -> ChordSheetChordWords.chordRow(line)?.let { it.annotation == null && it.notes.isEmpty() } == true }
        val units = lines.mapIndexed { index, line -> ChordSheetColumns.of(if (isChordRow[index]) withLastSharp(line) else line, expandsTabs = true) }
        val width = units.maxOf { it.size }
        fun lyricOf(index: Int) = units.getOrNull(index + 1)?.takeIf { isChordRow[index] && !isChordRow[index + 1] && it.any { unit -> unit != " " } }
        val staffEdges = staffEdges(lines, units, isChordRow)
        // A text that pads a chord row or its lyric with spaces to the other's width sets its rows in boxes of one width.
        val isPadded = units.indices.any { index ->
            index !in staffEdges && lyricOf(index)?.let { lyric -> lyric.size == units[index].size && (lyric.last() == " " || units[index].last() == " ") } == true
        }
        val chordRows = rows.filterIndexed { index, _ -> isChordRow[index] }
        // Typed in a right-to-left display, a chord row is moved from the right edge by spaces before it, and those after
        // it change nothing: rows spaced only by the latter were set left to right and flush right by their page.
        val isSpacedAfter = chordRows.none { it.startsWith(" ") } && chordRows.count { it.endsWith("  ") } >= MIN_SPACED_AFTER
        return units.mapIndexed { index, line ->
            val staffEdge = staffEdges[index]
            when {
                staffEdge != null -> run(line, left = staffEdge)
                isChordRow[index] && (isSpacedAfter || isPadded && lyricOf(index)?.size == line.size) -> run(line, left = width - line.size)
                // The spaces before it are drawn at its right and those after it at its left.
                isChordRow[index] || lines[index].none { isStrongRtl(it.code) } -> run(line, left = width - 1 - line.indexOfLast { it != " " } - line.indexOfFirst { it != " " })
                else -> drawn(line, WritingDirection.RIGHT_TO_LEFT, left = width - line.size)
            }
        }
    }

    /**
     * The left edge of each line of a run holding a staff: a run of lines with no right-to-left letter, but for a chord row
     * over a line with some, which is that line's. A staff and the chords over it are typed from the left in any sheet, so
     * they are read as they are typed, whatever a right-to-left display makes of the spaces before them: one block, as wide
     * as its widest line. A row whose first name stands no further than the bar its staff opens with was not: no note is
     * there, and it is set as any other row of the text.
     */
    private fun staffEdges(lines: List<String>, units: List<List<String>>, isChordRow: List<Boolean>): Map<Int, Int> {
        fun isOfWords(index: Int) = lines.getOrNull(index)?.any { isStrongRtl(it.code) } == true
        fun isInRun(index: Int) = lines[index].isNotBlank() && !isOfWords(index) && !(isChordRow[index] && isOfWords(index + 1))
        val isString = ChordSheetStaves.tabStrings(lines)
        fun isBeforeNotes(index: Int) = isChordRow[index] && isString.getOrElse(index + 1) { false } && units[index].indexOfFirst { it != " " } <= units[index + 1].indexOf("|")
        val width = units.maxOf { it.size }
        val edges = mutableMapOf<Int, Int>()
        var start = 0
        while (start < lines.size) {
            val run = (start until lines.size).takeWhile(::isInRun)
            if (run.any { isString[it] }) {
                val edge = width - run.maxOf { units[it].size }
                run.filterNot(::isBeforeNotes).forEach { edges[it] = edge }
            }
            start += run.size + 1
        }
        return edges
    }

    /**
     * The chord [row] with the sharp it opens with put behind the root of its last name, or behind that name's bass: in a
     * right-to-left line a sign after the last name is drawn at the far left, so `G    F#` is typed `#G    F` to be seen
     * right. The first name may well have a sign of its own (`#Abm  C`). A row of one name is read so by
     * [ChordSheetChordWords.ascii], and so is a first name before one that can take no sharp: a `B` or an `E`, or one with a
     * sign anywhere already. Bar lines closing the row stand behind its last name.
     */
    private fun withLastSharp(row: String): String {
        val start = row.indexOfFirst { !it.isWhitespace() }
        val end = row.trimEnd { it.isWhitespace() || it == '|' || it == ':' }.length
        val last = row.substring(0, end).indexOfLast { it.isWhitespace() } + 1
        if (last <= start || row[start] !in SHARPS) return row
        val root = if (row[end - 2] == '/') end - 1 else last
        if (row[root] !in "ACDFG" || row.substring(last, end).any { it in SIGNS }) return row
        val signed = row.substring(last, root + 1) + "#" + row.substring(root + 1, end)
        return if (!ChordSheetChordWords.rowChord(signed)) row else row.substring(0, start) + row.substring(start + 1, last) + signed + row.substring(end)
    }

    /**
     * A chord row, or a line with no right-to-left letter in it (a tab's string, a Latin line), in a right-to-left display:
     * one left-to-right run from its first character to its last, whatever symbols it holds (`Em*`, whose star a
     * right-to-left line would draw apart at its far left, as it would a staff's closing bar line). Its first space, or its
     * first character with none before it, stands at [left]: such a display draws a line's leading spaces at its right and
     * its trailing ones at its left. A row its page sets left to right was not typed in such a display, and its spaces stand
     * where they were typed: a chord row exactly as long as the lyric under it in a text that pads both rows of a pair to
     * one width, every chord row of a text that spaces them only after their chords, and every line of a staff
     * ([staffEdges]).
     */
    private fun run(units: List<String>, left: Int): ChordSheet.Line {
        val first = units.indexOfFirst { it != " " }
        if (first < 0) return ChordSheet.Line(emptyList())
        val last = units.indexOfLast { it != " " }
        val start = left + first
        return ChordSheet.Line(
            leftToRight(units.subList(first, last + 1).joinToString("")).spans.map { it.copy(start = it.start + start, end = it.end + start) },
        )
    }

    private fun leftToRight(line: String): ChordSheet.Line {
        var column = 0
        val spans = mutableListOf<ChordSheet.Span>()
        var run = StringBuilder()
        var start = 0
        fun flush() {
            if (run.isNotEmpty()) spans += ChordSheet.Span(run.toString(), start.toDouble(), column.toDouble(), isMonospace = true)
            run = StringBuilder()
        }
        // A cluster takes the columns a monospace display gives it, so that the chords over a lyric whose syllables are
        // several characters (a conjunct, a vowel sign, a decomposed accent, an emoji) or two columns wide (CJK) stand
        // over the syllables they were typed over. A space is as wide as such a display draws it, at least one column: an
        // ideographic one, which spaces a chord row over CJK lyrics, takes two.
        var index = 0
        while (index < line.length) {
            val character = line[index]
            if (character.isWhitespace() || character == ' ') {
                flush()
                column = if (character == '\t') (column / 8 + 1) * 8 else column + maxOf(1, Graphemes.clusterWidth(line, index, index + 1))
                index++
            } else {
                val end = Graphemes.clusterEnd(line, index)
                if (run.isEmpty()) start = column
                run.append(line, index, end)
                column += Graphemes.clusterWidth(line, index, end)
                index = end
            }
        }
        flush()
        return ChordSheet.Line(spans)
    }

    /** A line of [units] as a paragraph of [direction] draws it, its leftmost one in the column [left]. */
    private fun drawn(units: List<String>, direction: WritingDirection, left: Int): ChordSheet.Line {
        val column = IntArray(units.size)
        BidiOrder.drawnOrder(BidiOrder.levels(units, direction)).forEachIndexed { position, index -> column[index] = left + position }
        val words = units.indices.filter { units[it] != " " }
        if (words.isEmpty()) return ChordSheet.Line(emptyList())
        // A line that shows in the order it is read (a chord row, a Latin line) is set in words, as a left-to-right one.
        if (words.zipWithNext().all { (a, b) -> column[b] > column[a] }) {
            val spans = mutableListOf<ChordSheet.Span>()
            var start = words.first()
            for (index in words.indices) {
                val unit = words[index]
                if (index == words.lastIndex || words[index + 1] != unit + 1 || column[unit + 1] != column[unit] + 1) {
                    spans += ChordSheet.Span(
                        text = (start..unit).joinToString("") { units[it] },
                        start = column[start].toDouble(),
                        end = column[unit] + 1.0,
                        isMonospace = true,
                    )
                    start = words.getOrNull(index + 1) ?: break
                }
            }
            return ChordSheet.Line(spans)
        }
        val pieces = (words.first()..words.last()).map { ChordSheet.Span(units[it], column[it].toDouble(), column[it] + 1.0, isMonospace = true) }
        return ChordSheet.Line(
            listOf(
                ChordSheet.Span(
                    text = pieces.joinToString("") { it.text },
                    start = pieces.minOf { it.start },
                    end = pieces.maxOf { it.end },
                    isMonospace = true,
                    pieces = pieces,
                ),
            ),
        )
    }

    private const val LEFT_TO_RIGHT_MARK = '\u200e'
    private const val RIGHT_TO_LEFT_MARK = '\u200f'
    private const val SHARPS = "#\u266f"
    private const val SIGNS = SHARPS + "b\u266d"

    /** How many chord rows of a text must be spaced after their chords for it to be no accident. */
    private const val MIN_SPACED_AFTER = 2
}
