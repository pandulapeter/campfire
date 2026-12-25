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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.labelledRow
import com.pandulapeter.campfire.chordpro.convert.ChordSheetMetadata.metadata
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import kotlin.math.abs

/**
 * What a line of a song says on its own, read once: every decision about the song (its kinds, its header, its sections)
 * reads these rather than parsing the line again.
 *
 * @property heading The heading the line reads as, ambiguous or not ([ChordSheetHeadings.parse]).
 * @property metadata The field and value the line names, where it is one labelled value.
 * @property headerRow The values the line names as a row of labelled values, read as the header reads them where the
 *   line is in its reach ([ChordSheetProfile.isInHeader]), else as the body does.
 * @property bodyRow The values the line names as a row of labelled values read anywhere in the song.
 * @property look How the line's lyric is set, its left edge measured from where its column starts; null for a line with
 *   nothing printed.
 * @property isSung Whether the line holds a sung word, which a tab's string or a stray accidental does not, and which the
 *   rest of a wrapped line is not counted as.
 * @property isLabel Whether the line is set as a section's label is in many layouts: a few words alone on their line in
 *   bold, smaller than the song's body, which neither a lyric nor a title is set in. Its words need not be a heading's
 *   (`V1`, `Main riff`): the type says what the line is, so it opens the section its words name, a verse where they name
 *   none. A labelled value is read as one rather than as a label.
 * @property isWrapped Whether the line is the rest of the lyric above it, which a narrow column wrapped onto a row of its
 *   own ([wrapped]).
 */
internal data class LineFeatures(
    val heading: ChordSheetHeadings.Heading?,
    val metadata: Pair<String, String>?,
    val headerRow: List<Pair<String, String>>?,
    val bodyRow: List<Pair<String, String>>?,
    val look: ChordSheetLook?,
    val isSung: Boolean,
    val isLabel: Boolean,
    val isWrapped: Boolean,
) {
    companion object {
        /** What each of a song's [lines] says on its own, read once for every decision about the song. */
        fun of(lines: List<Rendered>): List<LineFeatures> {
            val bodySize = ChordSheetProfile.of(lines.map { it.source }).bodySize
            // A label heads a section, never the song (the line it opens with is its title's place), and a section has
            // lines under it: a smaller line closing a cover is its subtitle.
            val first = lines.indexOfFirst { it.text.isNotBlank() }
            val last = lines.indexOfLast { it.text.isNotBlank() }
            val isWrapped = wrapped(lines, bodySize)
            // Each column has edges of its own, so a look is placed from where its column starts: a chorus set in at the
            // top of one column is then compared with the verses' edge in the column before.
            val columnStarts = lines.filter { it.text.isNotBlank() && it.source.column != null }.groupBy { it.source.column!! }
                .mapValues { (_, column) -> column.minOf(::start) }
            return lines.mapIndexed { index, line ->
                val left = line.positions.getOrNull(line.text.indexOfFirst { c -> !c.isWhitespace() })
                val metadata = metadata(line.text)
                val headerRow = labelledRow(line.text, isHeader = ChordSheetProfile.isInHeader(index) || line.isDetail) ?: if (line.isDetail) ChordSheetDetailValues.summary(line.text, isDetail = true) else null
                val bodyRow = labelledRow(line.text, isHeader = false)
                LineFeatures(
                    heading = ChordSheetHeadings.parse(line.text),
                    metadata = metadata,
                    headerRow = headerRow,
                    bodyRow = bodyRow,
                    look = ChordSheetLook.of(line.source, left?.minus(columnStarts[line.source.column] ?: 0.0)),
                    isSung = !isWrapped[index] && sungWord.containsMatchIn(line.text),
                    isLabel = index != first && index != last && metadata == null && headerRow == null && bodyRow == null && isLabel(line, bodySize),
                    isWrapped = isWrapped[index],
                )
            }
        }

        private fun isLabel(line: Rendered, bodySize: Double): Boolean {
            val spans = line.source.spans.filter { it.text.isNotBlank() }
            return spans.isNotEmpty() && line.text.any { it.isLetter() } && line.text.trim().split(' ').count { it.isNotEmpty() } <= LABEL_WORDS &&
                spans.all { it.isBold && !it.isItalic && !it.isMonospace && it.size < bodySize && !ChordSheetProfile.isSameSize(it.size, bodySize) } &&
                chordTokens(line) == null
        }

        private const val LABEL_WORDS = 4

        /** How wide the columns [lines] are set in are where their text fills them, or null where they are set in none or it does not. */
        fun filledColumnWidth(lines: List<Rendered>): Double? = ColumnText.of(lines, ChordSheetProfile.of(lines.map { it.source }).bodySize)?.filledWidth

        /**
         * Where the text of each column starts ([starts]), and how far the widest lyric of any reaches from there where one
         * column is filled ([filledWidth]): to within a few ems of the body's type of where the next one starts, a title in a
         * larger type included, which the gutter is not measured in. The columns of a layout are as wide as each other, so a
         * column of short lines wraps a long one where the others do.
         */
        private class ColumnText(val starts: Map<Int, Double>, val filledWidth: Double?) {
            companion object {
                fun of(lines: List<Rendered>, bodySize: Double): ColumnText? {
                    if (lines.none { (it.source.column ?: 0) > 0 }) return null
                    val filled = lines.filter { it.text.isNotBlank() && it.source.column != null }.groupBy { it.source.column!! }
                    val starts = filled.mapValues { (_, column) -> column.minOf(::start) }
                    val isFilled = starts.keys.sorted().zipWithNext { column, next -> filled.getValue(column).maxOf(::end) > starts.getValue(next) - bodySize * GUTTER }
                    val width = filled.mapNotNull { (column, rows) ->
                        rows.filter { row -> row.source.spans.none { ChordSheetProfile(bodySize).isLarger(it.size) } }.maxOfOrNull(::end)?.minus(starts.getValue(column))
                    }.maxOrNull()
                    return ColumnText(starts, width.takeIf { isFilled.any { it } })
                }
            }
        }

        /**
         * Whether each line is the rest of the lyric above it, wrapped by a narrow column: in a column filled to its gutter,
         * a row starting where that lyric does and in its type, whose first word, or the chord over it where that is wider,
         * would not have fit after it before the column's edge, and opening without a capital, since a line of its own would
         * open with one, unless the lyric was broken at a space it kept ([isBrokenAtSpace]), which the lines that end short of
         * the edge do not end in: a name or a capitalised word wrapped onto the next row goes on the line all the same. A chord row between the two is the wrapped row's own. A
         * right-to-left row is never taken for one.
         */
        private fun wrapped(lines: List<Rendered>, bodySize: Double): List<Boolean> {
            val columnText = ColumnText.of(lines, bodySize) ?: return lines.map { false }
            val isChordRow = lines.map { chordTokens(it) != null }
            // A song of short lines fills its columns less than its book's others do.
            val width = columnText.filledWidth?.let { own -> maxOf(own, lines.firstNotNullOfOrNull { it.writing }?.columnWidth ?: own) }
            val edges = if (width == null) emptyMap() else columnText.starts.mapValues { (_, start) -> start + width }
            // A producer that ends its every line in a space says nothing by it where a line was full.
            val short = lines.filterIndexed { index, line ->
                line.text.isNotBlank() && !isChordRow[index] && edges[line.source.column]?.let { end(line) < it - bodySize * SHORT_OF_EDGE } == true
            }
            val keepsBreakSpaces = short.count(::isBrokenAtSpace).let { it < 2 || it * 4 <= short.size }
            return lines.indices.map { index ->
                val line = lines[index]
                val above = if (index > 0 && isChordRow[index - 1]) index - 2 else index - 1
                val lyric = lines.getOrNull(above)
                if (line.text.isBlank() || isChordRow[index] || lyric == null || lyric.text.isBlank() || isChordRow[above] || lyric.source.column != line.source.column) {
                    return@map false
                }
                // The room a word needs is measured rightwards from where a row starts, and a right-to-left row's free end
                // is its left; its letters have no case to tell a line of its own by either.
                if (writingDirectionOf(lyric.text) == WritingDirection.RIGHT_TO_LEFT || writingDirectionOf(line.text) == WritingDirection.RIGHT_TO_LEFT) {
                    return@map false
                }
                val start = line.text.indexOfFirst { !it.isWhitespace() }
                // No line breaks at a no-break space, so a word goes on through one and takes the ones padding it along.
                val noBreaks = noBreakSpaces(line)
                val textEnd = (start until line.text.length).firstOrNull { line.text[it] == ' ' && it !in noBreaks }?.let { line.positions[it] }
                    ?: line.source.spans.filter { span -> span.text.any { !it.isWhitespace() || it == '\u00a0' } }.maxOfOrNull { it.end } ?: end(line)
                // The first word's chord goes with it, and takes its own width where it is wider than the word.
                val wordEnd = if (index > 0 && isChordRow[index - 1]) maxOf(textEnd, chordReach(lines[index - 1], line.positions[start], textEnd)) else textEnd
                val size = line.source.spans.firstOrNull { it.text.isNotBlank() }?.size ?: 0.0
                val spaced = end(lyric) + size * WORD_GAP + wordEnd - line.positions[start]
                val opening = line.text.firstOrNull { it.isLetter() }
                abs(line.positions[start] - lyric.positions[lyric.text.indexOfFirst { !it.isWhitespace() }]) < POSITION && spaced > (edges[line.source.column] ?: Double.MAX_VALUE) &&
                    (opening?.isUpperCase() != true || keepsBreakSpaces && isBrokenAtSpace(lyric)) && type(lyric) == type(line)
            }
        }

        /** How far the chords of [row] standing from [from] to [to] reach, [to] where none does. */
        private fun chordReach(row: Rendered, from: Double, to: Double) = chordTokens(row).orEmpty()
            .filter { row.positions.getOrNull(it.index)?.let { x -> x >= from - 0.01 && x < to } == true }
            .maxOfOrNull { token ->
                val last = row.positions[(token.index + token.text.length - 1).coerceAtMost(row.positions.lastIndex)]
                row.source.spans.lastOrNull { last >= it.start - 0.01 && last < it.end + 0.01 }?.end ?: last
            } ?: to

        /**
         * Whether [line] ends in the one space a soft wrap broke it at, which a PDF keeps on the row it breaks and a line
         * ending of its own does not carry; a run of spaces is padding rather than a break.
         */
        private fun isBrokenAtSpace(line: Rendered) = line.source.spans.joinToString("") { it.text }
            .let { it.length > 1 && it.last().isWhitespace() && !it[it.length - 2].isWhitespace() }

        private fun start(line: Rendered) = line.source.spans.first { it.text.isNotBlank() }.start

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

        /** Whether [text] holds a word somebody could sing. */
        fun isSung(text: String) = sungWord.containsMatchIn(text)

        private val sungWord = Regex("\\p{L}{2}")
    }
}
