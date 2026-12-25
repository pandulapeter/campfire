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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import kotlin.math.roundToInt

/**
 * Chords printed behind the words of each line rather than over them (`Down the long road      C  G  Am`), as Polish and
 * Czech songbooks set theirs. Such a line is read as the row of its chords and the lyric under it, before anything else
 * reads the song, so that every later rule meets the chords as a row's and they end the line they were printed on.
 *
 * One line proves nothing: a page read across two columns, or a list of songs with their keys, ends lines so too. A song
 * is written this way where several lines are, and more of them than it has chord rows over a lyric.
 */
internal object ChordSheetChordsBehind {

    /** A line's words up to [wordsEnd] and the chords from [start], both indexes of its text, the chords printed at [x], [isApart] by a gap no words leave. */
    private class Tail(val wordsEnd: Int, val start: Int, val x: Double, val isApart: Boolean)

    /** The rows a book of [lines] prints behind its words, read from it as [split] reads a song's; none where it prints them otherwise. */
    fun rowsOf(lines: List<Rendered>): List<Rendered> {
        val tails = lines.map(::tail)
        val behind = tails.count { it?.isApart == true }
        // A book of any size has a few lines that look so.
        if (!isWrittenIn(lines, tails, FEWEST_LINES) || behind * MOST_LINES_PER_TAIL < lines.count { LineFeatures.isSung(it.text) }) return emptyList()
        return lines.mapIndexedNotNull { index, line -> tails[index]?.takeIf { it.isApart }?.let { parts(line, it).first() } }
    }

    /**
     * [lines], a song's, with the chords behind their words as rows of their own. [isBook] is whether its book has such
     * [rowsOf], which one line of the song then is enough for, and [opensWithTitle] whether its first line may be its title,
     * behind which stands its key.
     */
    fun split(lines: List<Rendered>, isBook: Boolean = false, opensWithTitle: Boolean = true): List<Rendered> {
        val first = if (opensWithTitle) lines.indexOfFirst { it.text.isNotBlank() } else -1
        val tails = lines.mapIndexed { index, line -> if (index == first || line.isSongTitle) null else tail(line) }
        if (!isWrittenIn(lines, tails, if (isBook) 1 else FEWEST_LINES)) return lines
        // The longest line of a verse may reach the column its chords stand in, which is then all that tells them.
        val columns = tails.filterNotNull().filter { it.isApart }.groupingBy { it.x.roundToInt() }.eachCount()
        fun isInColumn(tail: Tail) = tail.x.roundToInt().let { x -> (x - 1..x + 1).sumOf { columns[it] ?: 0 } } > 1
        return lines.flatMapIndexed { index, line -> tails[index]?.takeIf { it.isApart || isInColumn(it) }?.let { parts(line, it) } ?: listOf(line) }
    }

    private fun parts(line: Rendered, tail: Tail): List<Rendered> {
        val (words, chords) = line.source.spans.flatMap { cut(it, tail.x) }.partition { it.start < tail.x - TOLERANCE }
        return listOf(
            line.copy(text = line.text.substring(tail.start), positions = line.positions.copyOfRange(tail.start, line.positions.size), source = line.source.copy(spans = chords), isBehindWords = true),
            line.copy(text = line.text.substring(0, tail.wordsEnd), positions = line.positions.copyOf(tail.wordsEnd), source = line.source.copy(spans = words.dropLastWhile { it.text.isBlank() })),
        )
    }

    private fun isWrittenIn(lines: List<Rendered>, tails: List<Tail?>, fewest: Int): Boolean {
        val behind = tails.count { it?.isApart == true }
        // A list of songs with their keys has one chord behind each and none anywhere else.
        val isPlayed = fewest == 1 || lines.indices.any { index -> ChordSheetSpellings.isRowOfSeveral(lines[index].text.substring(tails[index]?.start ?: 0)) }
        return isPlayed && behind >= fewest && behind > lines.indices.count { tails[it] == null && isOverWords(lines, it) }
    }

    private fun isOverWords(lines: List<Rendered>, index: Int): Boolean {
        val words = lines.getOrNull(index + 1) ?: return false
        return LineFeatures.isSung(words.text) && lines[index].text.isNotBlank() && chordTokens(lines[index]) != null && chordTokens(words) == null
    }

    /** Where the chords behind the words of [line] start: at the leftmost wide gap only chords follow, else at the first of the chords ending it. */
    private fun tail(line: Rendered): Tail? {
        // Brackets hold chords where they are played, those ending the line too. A right-to-left line ends at its left.
        if (ChordProDirectives.brackets(line.text).any { chord(it.content) } || writingDirectionOf(line.text) == WritingDirection.RIGHT_TO_LEFT) return null
        if (!ChordSheetLooseRows.isReadable(line) || !LineFeatures.isSung(line.text) || ChordSheetMetadata.metadata(line.text) != null) return null
        val words = tokens(line.text)
        var narrow: Tail? = null
        for (index in maxOf(1, words.size - MOST_WORDS) until words.size) {
            val start = words[index].index
            val wordsEnd = words[index - 1].end
            // Every letter of the words takes this much of the line, the spaces between them included.
            val advance = (line.positions[wordsEnd - 1] - line.positions[words[0].index]) / maxOf(1, wordsEnd - 1 - words[0].index)
            val isApart = line.positions[start] - line.positions[wordsEnd - 1] >= advance * WIDE_GAP
            if (!isApart && narrow != null) continue
            if (!isRow(line.text.substring(start))) continue
            val head = line.text.substring(0, wordsEnd)
            // A row of chords, and one behind its section's name, is no line of words.
            if (!LineFeatures.isSung(head) || ChordSheetHeadings.parse(head) != null || ChordSheetSpellings.isRow(head)) return null
            val tail = Tail(wordsEnd, start, line.positions[start], isApart)
            if (isApart) return tail
            narrow = tail
        }
        return narrow
    }

    /** Whether [text] is a row of chords, which one small syllable over and over (`la la la`) is not. */
    private fun isRow(text: String): Boolean = ChordSheetSpellings.isRow(text) &&
        tokens(text).let { words -> words.size < 2 || words.any { it.text.first().isUpperCase() } || words.distinctBy { it.text }.size > 1 }

    /** [span] in two at [x], where it holds text on both sides, as a line of plain text is one span. */
    private fun cut(span: ChordSheet.Span, x: Double): List<ChordSheet.Span> {
        if (span.start >= x - TOLERANCE || span.end <= x + TOLERANCE) return listOf(span)
        val columns = ChordSheetColumns.offsetsOf(span.text)
        val width = (span.end - span.start) / columns.last().coerceAtLeast(1)
        val at = columns.indexOfFirst { span.start + it * width >= x - TOLERANCE }.takeIf { it in 1..span.text.lastIndex } ?: return listOf(span)
        val words = span.text.substring(0, at).trimEnd()
        return listOf(
            span.copy(text = words, end = span.start + columns[words.length] * width),
            span.copy(text = span.text.substring(at), start = span.start + columns[at] * width),
        )
    }

    /** How many lines of a song say how it is written. */
    private const val FEWEST_LINES = 3

    /** A book written so has chords behind one line of words in this many at least. */
    private const val MOST_LINES_PER_TAIL = 10

    /** How many words from its end a line is looked through for its chords. */
    private const val MOST_WORDS = 24

    /** How many letters' widths from a word's last letter the chords behind it start at least; the next word starts at two. */
    private const val WIDE_GAP = 3

    private const val TOLERANCE = 0.01
}
