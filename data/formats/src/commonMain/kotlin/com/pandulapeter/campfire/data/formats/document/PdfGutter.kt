/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Where a page's columns part. */
internal object PdfGutter {
    /** The left edge of the column right of a gutter, [x], and whether a line runs across the gutter ([isCrossed]). */
    class Gutter(val x: Double, val isCrossed: Boolean)

    /** Whether [lines] are the chords a song names with their fingerings (`Edim x12020`), its diagrams rather than chords played beside its words. */
    fun areFingerings(lines: List<String>) = lines.count { line ->
        // Without a muted string (`Em 022000`, `022000 Em`) it is one only beside its chord's name: a credit's year is as long.
        fingering.find(line)?.let { found ->
            val names = listOf(line.take(found.range.first).split(besideFingering).lastOrNull(String::isNotEmpty), line.drop(found.range.last + 1).split(besideFingering).firstOrNull(String::isNotEmpty))
            'x' in found.value.lowercase() || names.any { it != null && ChordSheetConverter.isChordLine(it) }
        } == true
    } * 2 > lines.size

    /**
     * The right edge of the whitespace band between two columns, if [glyphs] have one: a band [band] wide in the middle
     * half of their width that hardly any line crosses — a title over both columns may — with a fair share of the text
     * on either side, counted in characters, since a span carrying a whole line (Campfire's right-to-left runs) is as
     * much text as its letters, and only from ink clear of the band: a line crossing it belongs to neither column, and
     * its two halves would let a narrow column's lyric and capo note, both wider than the gap in the chord row between
     * them, pass for a second column beside that gap. A band no line crosses at all is a gutter with less than that on
     * one side, as long as the text right of it reads like a column, most of its lines starting at one edge and
     * following each other: it is the last column of a page that ends early, not the credits at the right margin of its
     * songs. Such a band wins over one a few lines cross, which a heading wider than the first column's lyrics leaves
     * inside that column when the second one is too short for a fair share. Every position is tried, not a sample of
     * them, since a column filled to its edge leaves a gap barely wider than the band; a line blocks the positions its
     * ink, merged across gaps too narrow to hold the band, would put in the band. The blanks typed around the text,
     * [padding], block none, but are part of what their column holds: a short one of chord rows has little else.
     */
    fun find(glyphs: List<Positioned>, padding: List<Positioned>, band: Double, isPage: Boolean): Gutter? {
        val left = glyphs.minOf { it.span.start }
        val right = glyphs.maxOf { it.span.end }
        val size = glyphs.map { it.span.size }.sorted().let { it[it.size / 2] }
        val step = maxOf(0.5, (right - left) / MAX_GUTTER_POSITIONS)
        val count = ((right - left) / step).toInt() + 1
        val rows = glyphs.groupBy { (it.y / 3).roundToInt() }.values.map { row -> row.sortedBy { it.span.start } }
        // A heading over the columns or a footer under them crosses the gutter without belonging to either side, so the
        // fair share each side must hold leaves it out; a line crossing among the columns' rows still counts against them.
        val lastRow = rows.maxBy { it.first().y }
        val edgeRows = setOf(rows.minBy { it.first().y }, lastRow)
        val segments = mutableListOf<Segment>()
        for (row in rows) {
            var start = row.first().span.start
            var end = row.first().span.end
            var characters = 0
            fun block() {
                val from = (floor((start - left) / step) + 1).toInt().coerceAtLeast(0)
                val to = (ceil((end + band - left) / step) - 1).toInt().coerceAtMost(count - 1)
                segments += Segment(start, end, characters, row.first().y, from, to, row in edgeRows, isPage && row === lastRow)
            }
            for (glyph in row) {
                if (characters > 0 && glyph.span.start - end >= band) { block(); start = glyph.span.start; characters = 0 }
                end = maxOf(end, glyph.span.end)
                characters += glyph.span.text.length.coerceAtLeast(1)
            }
            block()
        }
        val byStart = segments.sortedBy { it.start }
        val starts = byStart.map { it.start }
        val held = segments.map { Held(it.start, it.end, it.characters) } + padding.map { Held(it.span.start, it.span.end, it.span.text.length.coerceAtLeast(1)) }
        val heldByEnd = held.sortedBy { it.end }
        val ends = heldByEnd.map { it.end }
        val charactersByEnd = heldByEnd.runningFold(0) { total, text -> total + text.characters }
        val heldByStart = held.sortedBy { it.start }
        val heldStarts = heldByStart.map { it.start }
        val charactersByStart = heldByStart.runningFold(0) { total, text -> total + text.characters }
        // A line above all the ink right of a band reads before that side's column whether it crosses the band or not, as
        // its heading or one over both columns, so of two bands crossed as often the one cutting such a line wins: a key
        // printed over the middle of the page is cut rather than a column's longest chord row. The top of the ink right of
        // a position only falls further down the page the further right the position is.
        val topsByStart = byStart.map { it.y }.asReversed().runningReduce { top, y -> minOf(top, y) }.asReversed()
        val inkRight = (0 until count).count { index -> left + index * step <= starts.last() }
        val tops = List(inkRight) { index -> topsByStart[starts.countBelow(left + index * step)] }
        val blocked = IntArray(count + 1)
        val blockedCharacters = IntArray(count + 1)
        val blockedEdgeCharacters = IntArray(count + 1)
        val blockedOverRight = IntArray(count + 1)
        val blockedAtFoot = IntArray(count + 1)
        fun add(counts: IntArray, from: Int, to: Int, amount: Int) {
            if (from <= to) { counts[from] += amount; counts[to + 1] -= amount }
        }
        for (segment in segments) {
            add(blocked, segment.from, segment.to, 1)
            add(blockedCharacters, segment.from, segment.to, segment.characters)
            if (segment.isEdge) add(blockedEdgeCharacters, segment.from, segment.to, segment.characters)
            if (segment.isFoot) add(blockedAtFoot, segment.from, segment.to, 1)
            add(blockedOverRight, maxOf(segment.from, tops.countAtMost(segment.y)), minOf(segment.to, inkRight - 1), 1)
        }
        val characters = charactersByEnd.last()
        val normalEnds = glyphs.filter { it.span.size <= size * 1.2 }.map { it.span.end }.sorted()
        val rowEnds = rows.map { row -> row.minOf { it.span.end } }.sorted()
        val rowStarts = rows.map { row -> row.maxOf { it.span.start } }.sorted()
        // The gap left of the band, which picks the widest of several bands that are crossed as rarely.
        fun gap(x: Double) = x - (normalEnds.getOrNull(normalEnds.countAtMost(x) - 1) ?: left)
        fun isColumn(x: Double): Boolean {
            val firstGlyphs = rows.mapNotNull { row -> row.firstOrNull { it.span.start >= x } }
            // In ems of the lines' own type where that is larger, as a facing page's title beside the text of a spread is.
            val steps = firstGlyphs.sortedBy { it.y }.zipWithNext { above, below -> (below.y - above.y) / maxOf(size, above.span.size, below.span.size) }
            fun textRightOf(row: List<Positioned>) = row.filter { it.span.start >= x }.joinToString("") { it.span.text }
            if (steps.count { it <= LARGEST_STEP } * 2 < steps.size && !areFingerings(rows.map(::textRightOf).filter { it.isNotBlank() })) return false
            val firsts = firstGlyphs.map { it.span.start }
            // The most common start rather than the leftmost, since a page number centred under the columns starts left of them.
            return firsts.maxOfOrNull { edge -> firsts.count { abs(it - edge) < 1.0 } }?.let { it * 2 >= firsts.size } ?: false
        }
        var crossing = 0
        var crossingCharacters = 0
        var edgeCrossingCharacters = 0
        var crossingOverRight = 0
        var crossingAtFoot = 0
        var best: Double? = null
        var bestRank = Rank(0, 0, 0, 0)
        var fallback: Double? = null
        for (index in 0 until count) {
            crossing += blocked[index]
            crossingCharacters += blockedCharacters[index]
            edgeCrossingCharacters += blockedEdgeCharacters[index]
            crossingOverRight += blockedOverRight[index]
            crossingAtFoot += blockedAtFoot[index]
            val x = left + index * step
            if (x <= left + (right - left) * 0.25 || x >= left + (right - left) * 0.75) continue
            val leftCount = charactersByEnd[ends.countAtMost(x - band)]
            val rightCount = characters - charactersByStart[heldStarts.countBelow(x)]
            val share = characters - edgeCrossingCharacters
            if (leftCount > share / 5 && rightCount > share / 5 && crossing <= rows.size / 5) {
                val rank = Rank(crossing, crossing - crossingOverRight, crossing - crossingAtFoot, crossingCharacters)
                val order = if (best == null) -1 else rank.compareTo(bestRank)
                if (order < 0 || order == 0 && best != null && gap(x) > gap(best)) {
                    best = x
                    bestRank = rank
                }
            } else if (crossing == 0 && rowEnds.countAtMost(x - band) >= 2 && rowStarts.size - rowStarts.countBelow(x) >= 2) {
                if (fallback == null || gap(x) > gap(fallback)) fallback = x
            }
        }
        val open = best?.takeIf { bestRank.lines == 0 } ?: fallback?.takeIf(::isColumn)
        return (open ?: best)?.let { Gutter(pastLineEnds(segments, it, band), isCrossed = open == null) }
    }

    /** How many [characters] stand between [start] and [end]. */
    private class Held(val start: Double, val end: Double, val characters: Int)

    /**
     * The [gutter], or the left edge of the column right of it where that parts the [segments] better: the end of a line of
     * the left column, a chord standing past its lyric, may leave a band no line crosses before itself. It is told from
     * what hangs left of a column's edge by standing nearer to its own line, and as many lines crossing the edge beside the column, not over it, outweigh it.
     */
    private fun pastLineEnds(segments: List<Segment>, gutter: Double, band: Double): Double {
        val rows = segments.groupBy { it.y }.values.map { row -> row.sortedBy { it.start } }
        val firsts = rows.mapNotNull { row -> row.firstOrNull { it.start >= gutter }?.start }.sorted()
        val edge = firsts.maxByOrNull { firsts.countAtMost(it + 1.0) - firsts.countBelow(it) } ?: return gutter
        if (edge < gutter + band || (firsts.countAtMost(edge + 1.0) - firsts.countBelow(edge)) * 2 < firsts.size) return gutter
        val lineEnds = rows.count { row ->
            val index = row.indexOfFirst { it.start >= gutter }
            index > 0 && row[index].end <= edge - band && row[index].start - row[index - 1].end < (row.getOrNull(index + 1)?.start ?: edge) - row[index].end
        }
        val top = segments.filter { it.start >= edge }.minOf { it.y }
        val crossing = segments.count { it.start < edge && it.end > edge - band && it.y >= top }
        return if (lineEnds > crossing) edge else gutter
    }

    /**
     * What crosses a band, the least of which makes it the gutter: the [lines], those of them [inColumns] rather than over
     * the right one, then those [aboveFoot], not the page's last row, a footer under both columns, then their [characters],
     * so a page number centred under the gutter is the line cut through rather than a lyric filled to its column's edge
     * beside it.
     */
    private data class Rank(val lines: Int, val inColumns: Int, val aboveFoot: Int, val characters: Int) : Comparable<Rank> {
        override fun compareTo(other: Rank) = ORDER.compare(this, other)

        private companion object {
            val ORDER = compareBy<Rank>({ it.lines }, { it.inColumns }, { it.aboveFoot }, { it.characters })
        }
    }

    /**
     * A run of a row's ink merged across gaps too narrow to hold the gutter band: it lies on one side of a gutter or crosses
     * it. Set at [y], it blocks the gutter positions [from] to [to], and [isEdge] for the top or the bottom row, [isFoot] for a page's bottom one.
     */
    private data class Segment(
        val start: Double,
        val end: Double,
        val characters: Int,
        val y: Double,
        val from: Int,
        val to: Int,
        val isEdge: Boolean,
        val isFoot: Boolean,
    )

    internal fun List<Double>.countAtMost(value: Double): Int {
        var low = 0
        var high = size
        while (low < high) { val middle = (low + high) / 2; if (this[middle] <= value) low = middle + 1 else high = middle }
        return low
    }

    internal fun List<Double>.countBelow(value: Double): Int {
        var low = 0
        var high = size
        while (low < high) { val middle = (low + high) / 2; if (this[middle] < value) low = middle + 1 else high = middle }
        return low
    }

    /** How many positions a gutter is looked for at, every half point up to this, which bounds the work on a wide page. */
    private const val MAX_GUTTER_POSITIONS = 4096.0

    /** How far apart, in ems, two lines following each other in a column are at most, a blank line between them. */
    private const val LARGEST_STEP = 3.0

    /** What stands between a fingering and its chord's name: `Em - 022000`, `G (320003)`. */
    private val besideFingering = Regex("[\\s=:()\\[\\]\u2013\u2014-]+")
    private val fingering = Regex("(?<![\\w#])[xX0-9]{4,8}(?!\\w)")
}
