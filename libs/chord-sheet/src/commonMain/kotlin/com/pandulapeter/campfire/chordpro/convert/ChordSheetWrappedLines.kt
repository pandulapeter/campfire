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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.noBreakSpaces
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordTokens
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import kotlin.math.abs

/**
 * The rows of a song that are the rest of the lyric above them, wrapped by a narrow column. Such a row starts where that
 * lyric does and in its type, and its first word, or the chord over it where that is wider, would not have fit after it.
 * That alone does not tell it: the longest line of any verse leaves no room behind it either. So a lyric that a closing
 * mark ends is not gone on with, nor one that ends in the chords printed behind it, and the rest must say of itself that it
 * is one:
 *
 * - by opening without a capital past the edge no column of the book's songs reaches ([columnWidthOf]), since a line of its
 *   own would open with one, unless the rest is long and the lines of the book are known to open small ([Habits.isCapitalized]); past the edge of the song's own column, which verses fill too, only where the lines of the
 *   book, or of a song alone, open with one ([Habits.isCapitalized]) and some of the song's own stop short of that edge, its
 *   own too opening with one where the rest is long, or where the lyric ends in a hyphen;
 * - by the space the lyric was broken at, which its row keeps and the song's lines that end short of the edge do not end in
 *   ([spacesEnding]), where the rest is short, under half the column: a name wrapped onto the next row goes on so. Where no
 *   short line of the book ends in one ([Habits.breakSpaces]), it tells any rest past the book's edge, a closing mark before
 *   it or not: Campfire's own PDFs are written so.
 *
 * Verse opening its every line in small letters and filling its column looks the same as such a rest, and is left as lines.
 */
internal object ChordSheetWrappedLines {

    /** Whether each of a song's [lines], whose body is set at [bodySize], is the rest of the lyric above it. A right-to-left row is never taken for one. */
    fun of(lines: List<Rendered>, bodySize: Double): List<Boolean> {
        val columns = Columns.of(lines, bodySize) ?: return lines.map { false }
        val writing = lines.firstNotNullOfOrNull { it.writing }
        // A song of short lines fills its columns less than its book's others do.
        val bookWidth = columns.filledWidth?.let { own -> maxOf(own, writing?.columnWidth ?: own) }
        val rows = rows(lines)
        val short = rows.filterNotNull().filter(columns::isShort)
        val apart = short.filter(columns::isApart)
        val own = habits(short, apart)
        val habits = writing?.wrapping ?: own
        val breakSpaces = usualSpaces(short) + 1
        val keepsBreakSpaces = apart.count { spacesEnding(it.lyric) == breakSpaces }.let { it < 2 || it * 4 <= short.size }
        return rows.map { row ->
            if (row == null || row.endsInChords || abs(textStart(row.line) - textStart(row.lyric)) >= POSITION || type(row.lyric) != type(row.line)) return@map false
            val column = row.line.source.column
            val start = columns.starts[column] ?: return@map false
            val end = columns.ends[column] ?: return@map false
            val opensSmall = opensSmall(row.line)
            val isShortRest = (end(row.line) - start(row.line)) * 2 < end - start
            val isBroken = keepsBreakSpaces && spacesEnding(row.lyric) == breakSpaces && isShortRest
            val isCutWord = endsInHyphen(row.lyric.text)
            val reach = row.reach()
            when {
                bookWidth != null && reach > start + bookWidth -> spacesEnding(row.lyric) == habits.breakSpaces || !row.isClosed && (opensSmall && (habits.isCapitalized != false || isShortRest || isCutWord) || isBroken)
                row.isClosed || reach <= end || end - start < bodySize * NARROWEST || !LineFeatures.isSung(row.lyric.text) || !LineFeatures.isSung(row.line.text) -> false
                // The song's other columns are as wide, so a line reaching less far than theirs was not broken at its space.
                else -> isBroken && reach > start + columns.width || opensSmall && (isCutWord || habits.isCapitalized == true && short.isNotEmpty() && (own.isCapitalized == true || isShortRest))
            }
        }
    }

    /** How wide the columns [lines] are set in are where their text fills them, or null where they are set in none or it does not. */
    fun columnWidthOf(lines: List<Rendered>): Double? = Columns.of(lines, ChordSheetProfile.of(lines.map { it.source }).bodySize)?.filledWidth

    /** How [songs] are written, read from the lines standing under a lyric with room behind it, which are nobody's rest. */
    fun habitsOf(songs: List<List<Rendered>>): Habits {
        val short = songs.map { song ->
            val columns = Columns.of(song, ChordSheetProfile.of(song.map { it.source }).bodySize) ?: return@map emptyList<Row>() to emptyList()
            rows(song).filterNotNull().filter(columns::isShort).let { it to it.filter(columns::isApart) }
        }
        return habits(short.flatMap { it.first }, short.flatMap { it.second })
    }

    /** The habits the [short] rows show, of which only those standing [apart] say what no wrapped line does. */
    private fun habits(short: List<Row>, apart: List<Row>) = Habits(
        // A few open small in any book.
        isCapitalized = if (short.size < FEWEST_ROWS) null else apart.count { opensSmall(it.line) } * 10 <= short.size,
        breakSpaces = (usualSpaces(short) + 1).takeIf { spaces -> short.size >= FEWEST_ROWS && apart.none { spacesEnding(it.lyric) == spaces } },
    )

    /** How many spaces the [short] lyrics end in: a producer that ends its every line in one says nothing by it where a line was full, but by one more. */
    private fun usualSpaces(short: List<Row>) = short.groupingBy { spacesEnding(it.lyric) }.eachCount().maxWithOrNull(compareBy({ it.value }, { -it.key }))?.key ?: 0

    /** The one line [lyric] and its [rest] make: a word cut by a hyphen goes on without a space, its hyphen kept, which may be the word's own, but not the second one some languages open the rest with. */
    fun join(lyric: String, rest: String) = if (endsInHyphen(lyric)) lyric.trimEnd() + rest.trimStart().let { if (it.first() in HYPHENS) it.drop(1) else it } else "$lyric ${rest.trimStart()}"

    /** Whether [text] ends in a word cut by a hyphen, and not in a dash closing what one opened (`-says the mule-`). */
    private fun endsInHyphen(text: String) = text.trimEnd().let { it.length > 1 && it.last() in HYPHENS && it[it.length - 2].isLetter() } && !openingDash.containsMatchIn(text)

    /** Where the text of [line] starts. */
    fun start(line: Rendered) = line.source.spans.first { it.text.isNotBlank() }.start

    /** Where the first word of [line] is set, which a label cut off it may stand before. */
    private fun textStart(line: Rendered) = line.positions[line.text.indexOfFirst { !it.isWhitespace() }]

    /**
     * What the lines of a book, or of a song alone, say of a row under a full one.
     *
     * @property isCapitalized Whether they open with a capital, so that one opening small is the rest of another, or null where there are too few to tell.
     * @property breakSpaces How many spaces end a line that was broken and no other, or null where that tells nothing.
     */
    class Habits(val isCapitalized: Boolean?, val breakSpaces: Int?)

    /** A [line] of words under the [lyric] of its column, with the row of [chords] standing between the two; the lyric [isClosed] by a mark, or [endsInChords] printed behind it. */
    private class Row(val lyric: Rendered, val line: Rendered, val chords: Rendered?, val isClosed: Boolean, val endsInChords: Boolean)

    /** The rows of [lines] that may go on with the lyric above them, null for each of the others. */
    private fun rows(lines: List<Rendered>): List<Row?> {
        val isChordRow = lines.map { chordTokens(it) != null }
        return lines.mapIndexed { index, line ->
            val above = if (index > 0 && isChordRow[index - 1]) index - 2 else index - 1
            val lyric = lines.getOrNull(above) ?: return@mapIndexed null
            if (line.text.isBlank() || isChordRow[index] || lyric.text.isBlank() || isChordRow[above] || lyric.source.column != line.source.column) return@mapIndexed null
            // The room a word needs is measured rightwards from where a row starts, and a right-to-left row's free end
            // is its left; its letters have no case to tell a line of its own by either.
            if (writingDirectionOf(lyric.text) == WritingDirection.RIGHT_TO_LEFT || writingDirectionOf(line.text) == WritingDirection.RIGHT_TO_LEFT) return@mapIndexed null
            Row(
                lyric = lyric,
                line = line,
                chords = lines[index - 1].takeIf { isChordRow[index - 1] },
                isClosed = lyric.text.trimEnd().trimEnd(*CLOSERS).lastOrNull()?.let { it in CLOSING_MARKS } == true,
                endsInChords = lines.getOrNull(above - 1)?.isBehindWords == true || endsInChords(lyric),
            )
        }
    }

    /** Whether [line] ends in chords set in another type than its words. */
    private fun endsInChords(line: Rendered): Boolean {
        val printed = line.source.spans.filter { it.text.isNotBlank() }
        val tail = printed.takeLastWhile { it.isBold != printed.first().isBold || it.isItalic != printed.first().isItalic }
        return tail.isNotEmpty() && ChordSheetSpellings.isRow(PlacedLine.text(tail).trim())
    }

    /** How far the lyric would reach with the first word of the line under it set behind it. */
    private fun Row.reach(): Double {
        val start = line.text.indexOfFirst { !it.isWhitespace() }
        // No line breaks at a no-break space, so a word goes on through one and takes the ones padding it along.
        val noBreaks = noBreakSpaces(line)
        val textEnd = (start until line.text.length).firstOrNull { line.text[it] == ' ' && it !in noBreaks }?.let { line.positions[it] }
            ?: line.source.spans.filter { span -> span.text.any { !it.isWhitespace() || it == '\u00a0' } }.maxOfOrNull { it.end } ?: end(line)
        // The first word's chord goes with it, and takes its own width where it is wider than the word.
        val wordEnd = if (chords == null) textEnd else maxOf(textEnd, chordReach(chords, line.positions[start], textEnd))
        val size = line.source.spans.firstOrNull { it.text.isNotBlank() }?.size ?: 0.0
        return end(lyric) + size * WORD_GAP + wordEnd - line.positions[start]
    }

    /** How far the chords of [row] standing from [from] to [to] reach, [to] where none does. */
    private fun chordReach(row: Rendered, from: Double, to: Double) = chordTokens(row).orEmpty()
        .filter { row.positions.getOrNull(it.index)?.let { x -> x >= from - 0.01 && x < to } == true }
        .maxOfOrNull { token ->
            val last = row.positions[(token.index + token.text.length - 1).coerceAtMost(row.positions.lastIndex)]
            row.source.spans.lastOrNull { last >= it.start - 0.01 && last < it.end + 0.01 }?.end ?: last
        } ?: to

    /**
     * Where the text of each column starts ([starts]) and the furthest its lines reach ([ends]), and how far the widest text
     * of any reaches from there where one column is filled ([filledWidth]): to within a few ems of the body's type of where
     * the next one starts, a title in a larger type included, which the gutter is not measured in. The columns of a layout
     * are as wide as each other, so a column of short lines wraps a long one where the others do.
     */
    private class Columns(val starts: Map<Int, Double>, val filledWidth: Double?, private val body: Map<Int, List<Rendered>>, private val bodySize: Double) {

        val ends by lazy { body.mapNotNull { (column, rows) -> rows.filter { chordTokens(it) == null }.maxOfOrNull(::end)?.let { column to it } }.toMap() }

        /** How far the lines of any column reach from where it starts. */
        val width by lazy { ends.maxOfOrNull { (column, end) -> end - starts.getValue(column) } ?: 0.0 }

        /** Whether the lyric of [row] ends with room behind it for a word, so that as a rule nothing wrapped it. */
        fun isShort(row: Row) = ends[row.lyric.source.column]?.let { end(row.lyric) < it - bodySize * SHORT_OF_EDGE } == true

        /** Whether the first word of [row] would have fit behind its lyric, so that it is a line of its own for sure. */
        fun isApart(row: Row) = ends[row.lyric.source.column]?.let { row.reach() <= it } == true

        companion object {
            fun of(lines: List<Rendered>, bodySize: Double): Columns? {
                if (lines.none { (it.source.column ?: 0) > 0 }) return null
                val filled = lines.filter { it.text.isNotBlank() && it.source.column != null }.groupBy { it.source.column!! }
                val starts = filled.mapValues { (_, column) -> column.minOf(::start) }
                val isFilled = starts.keys.sorted().zipWithNext { column, next -> filled.getValue(column).maxOf(::end) > starts.getValue(next) - bodySize * GUTTER }
                val body = filled.mapValues { (_, rows) -> rows.filter { row -> row.source.spans.none { ChordSheetProfile(bodySize).isLarger(it.size) } } }
                val width = body.mapNotNull { (column, rows) -> rows.maxOfOrNull(::end)?.minus(starts.getValue(column)) }.maxOrNull()
                return Columns(starts, width.takeIf { isFilled.any { it } }, body, bodySize)
            }
        }
    }

    private fun opensSmall(line: Rendered) = line.text.firstOrNull { it.isLetter() }?.isUpperCase() != true

    /** How many spaces end [line]: a PDF keeps the one a soft wrap broke a line at on the row it breaks. */
    private fun spacesEnding(line: Rendered) = line.source.spans.joinToString("") { it.text }.let { it.length - it.trimEnd().length }

    private fun end(line: Rendered) = line.source.spans.filter { it.text.isNotBlank() }.maxOfOrNull { it.end } ?: 0.0

    private fun type(line: Rendered) = line.source.spans.filter { it.text.isNotBlank() }.map { Triple(it.isBold, it.isItalic, it.isMonospace) }.toSet()

    /**
     * A word's gap and the widest gutter of a column whose text wraps, as shares of the type's size; and how far apart two
     * rows may start and still start together.
     */
    private const val WORD_GAP = 0.25
    private const val GUTTER = 3.0
    private const val POSITION = 1.0

    /** How far short of its column's edge, in ems, a line ends that nothing wrapped. */
    private const val SHORT_OF_EDGE = 4.0

    /** How wide a column is, in ems, that wraps its lines: one of two dozen letters or less holds a song of short lines. */
    private const val NARROWEST = 12.0

    private const val FEWEST_ROWS = 3

    private const val HYPHENS = "-\u2010"
    private val openingDash = Regex("(?:^|\\s)[-\u2010]\\p{L}")
    private const val CLOSING_MARKS = ",.;:!?\u2026|"
    private val CLOSERS = "\"\u201d\u00bb'\u2019)/".toCharArray()
}
