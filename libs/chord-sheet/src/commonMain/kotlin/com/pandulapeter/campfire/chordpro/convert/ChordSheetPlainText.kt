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
 * the order they show in, and the converter sets its chords by where they stand, as it reads a PDF.
 */
internal object ChordSheetPlainText {
    fun lines(text: String): List<ChordSheet.Line> {
        val lines = ChordSheetSpelledChords.lines(ChordProTextExport.lines(textLinesOf(text)))
        // Chord names are music, written from the left in any sheet, and would otherwise outvote a short Hebrew lyric.
        val words = lines.filterNot { ChordSheetConverter.isChordLine(it.replace('\u00a0', ' ')) }.joinToString("\n")
        if (writingDirectionOf(words) == WritingDirection.LEFT_TO_RIGHT) return lines.map(::leftToRight)
        val units = lines.map { ChordSheetColumns.of(it, expandsTabs = true) }
        val width = units.maxOf { it.size }
        // A row of starred chords (`Em*`) is one too, which the converter reads as it reads any other.
        // A page pads its rows with no-break spaces too, which a row of chords is judged without.
        val rows = lines.map { it.replace('\u00a0', ' ') }
        val isChordRow = rows.map { line -> ChordSheetChordWords.chordRow(line)?.let { it.annotation == null && it.notes.isEmpty() } == true }
        fun lyricOf(index: Int) = units.getOrNull(index + 1)?.takeIf { isChordRow[index] && !isChordRow[index + 1] && it.any { unit -> unit != " " } }
        // A text that pads a chord row or its lyric with spaces to the other's width sets its rows in boxes of one width.
        val isPadded = units.indices.any { index ->
            lyricOf(index)?.let { lyric -> lyric.size == units[index].size && (lyric.last() == " " || units[index].last() == " ") } == true
        }
        val chordRows = rows.filterIndexed { index, _ -> isChordRow[index] }
        // Typed in a right-to-left display, a chord row is moved from the right edge by spaces before it, and those after
        // it change nothing: rows spaced only by the latter were set left to right and flush right by their page.
        val isSpacedAfter = chordRows.none { it.startsWith(" ") } && chordRows.count { it.endsWith("  ") } >= MIN_SPACED_AFTER
        return units.mapIndexed { index, line ->
            when {
                isChordRow[index] -> run(line, width, isLeftToRight = isSpacedAfter || isPadded && lyricOf(index)?.size == line.size)
                lines[index].none { isStrongRtl(it.code) } -> run(line, width, isLeftToRight = false)
                else -> rightToLeft(line, width)
            }
        }
    }

    /**
     * A chord row, or a line with no right-to-left letter in it (a tab's string, a Latin line), in a right-to-left display:
     * one left-to-right run from its first character to its last, whatever symbols it holds (`Em*`, whose star a
     * right-to-left line would draw apart at its far left, as it would a staff's closing bar line), with the spaces before
     * it drawn at its right and those after it at its left, as such a display draws a line's leading and trailing spaces.
     * A row its page sets left to right ([isLeftToRight]) was not typed in such a display, and its spaces stand where they
     * were typed: a chord row exactly as long as the lyric under it in a text that pads both rows of a pair to one width,
     * and every chord row of a text that spaces them only after their chords.
     */
    private fun run(units: List<String>, width: Int, isLeftToRight: Boolean): ChordSheet.Line {
        val first = units.indexOfFirst { it != " " }
        if (first < 0) return ChordSheet.Line(emptyList())
        val last = units.indexOfLast { it != " " }
        val start = width - units.size + if (isLeftToRight) first else units.size - 1 - last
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

    private fun rightToLeft(units: List<String>, width: Int): ChordSheet.Line {
        val drawn = BidiOrder.drawnOrder(BidiOrder.levels(units, WritingDirection.RIGHT_TO_LEFT))
        val column = IntArray(units.size)
        drawn.forEachIndexed { position, index -> column[index] = width - units.size + position }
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

    /** How many chord rows of a text must be spaced after their chords for it to be no accident. */
    private const val MIN_SPACED_AFTER = 2
}
