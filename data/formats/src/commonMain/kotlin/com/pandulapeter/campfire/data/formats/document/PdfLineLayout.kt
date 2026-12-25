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
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.data.formats.document.PdfGutter.countAtMost
import com.pandulapeter.campfire.data.formats.document.PdfGutter.countBelow
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.isEdge
import kotlin.math.abs
import kotlin.math.roundToInt

/** Glyphs positioned on a page, set into lines, with the columns of a page read one after another. */
internal object PdfLineLayout {
    /** A glyph on the baseline [y], seen as far as its [clip] shows it. */
    data class Positioned(val span: ChordSheet.Span, val y: Double, val clip: PdfClip? = null)

    /**
     * A line at [y], set in [column]: null for a line crossing the gutter between two, which belongs to neither. [isBeside] is
     * whether it is chords printed right of its column's words, at a height of their own.
     */
    data class Line(val spans: List<ChordSheet.Span>, val y: Double, val column: PdfBidi.Column? = null, val isBeside: Boolean = false) {
        val text get() = spans.joinToString("") { it.text }
    }

    /** The lines of a page as [height] as its margins are told by. */
    fun buildLines(glyphs: List<Positioned>, height: Double, charge: (Int) -> Unit): List<Line> = if (isEngraved(glyphs)) rows(glyphs, charge) else
        buildLines(if (isChordsBehindInMonospace(glyphs)) glyphs.map { it.copy(span = it.span.copy(isMonospace = false)) } else glyphs, height, isPage = true, charge)

    /** Whether a page is engraved music, whose staves with the syllables under them run across it: its font's notes have no letters to be, so they are read as private characters. */
    private fun isEngraved(glyphs: List<Positioned>): Boolean {
        val ink = glyphs.filter { it.span.text.isNotBlank() }
        return ink.count { it.span.text.first() in '\uE000'..'\uF8FF' } * 5 > ink.size
    }

    /** [isPage] is false for one side of a gutter already found, whose last line is a lyric rather than the page's footer. */
    private fun buildLines(glyphs: List<Positioned>, height: Double, isPage: Boolean, charge: (Int) -> Unit): List<Line> {
        if (glyphs.isEmpty()) return emptyList()
        val size = glyphs.map { it.span.size }.sorted().let { it[it.size / 2] }
        val band = size * GUTTER_WIDTH
        // A chord row padded with spaces past its column's edge draws nothing there, so only ink fills or crosses a gutter,
        // and the spaces typed between the words of one row, which hold it together.
        val ink = withoutPadding(glyphs)
        var beside: Double? = null
        val gutter = columnGutter(ink, padding = glyphs.minus(ink.toSet()), height, band, isPage) { beside = it }
            ?: return rows(glyphs, charge).map { line -> line.copy(isBeside = beside?.let { edge -> line.spans.all { it.text.isBlank() || it.start >= edge } } == true) }
        val spanning = spanning(ink, gutter, band, size)
        val result = mutableListOf<Line>()
        // Each side is searched for a gutter of its own, since a page of three or four columns is split at one of
        // its gutters first and still holds the others on either side of it.
        fun columns(items: List<Positioned>): List<Line> {
            val (left, right) = withoutPaddingPast(gutter, items).partition { it.span.start < gutter }
            if (left.isEmpty() || right.isEmpty()) return rows(items, charge)
            // A page of right-to-left text is read from its right column, as Campfire's export fills a Hebrew song's.
            val isRightToLeft = writingDirectionOf(items.joinToString("") { it.span.text }) == WritingDirection.RIGHT_TO_LEFT
            val (first, second) = if (isRightToLeft) right to left else left to right
            val firstLines = buildLines(first, height, isPage = false, charge)
            val secondLines = buildLines(second, height, isPage = false, charge)
            val over = overGutter(secondLines, firstLines, isRightOfGutter = !isRightToLeft, band = band)
            return over.sortedBy { it.y } + firstLines + secondLines.filterNot { it in over }
        }
        // The rows are cut out of one sorted pass rather than by filtering every glyph again for each of them, which is the
        // same partition, since both thresholds grow with the row.
        val sorted = glyphs.sortedBy { it.y }
        val heights = sorted.map { it.y }
        var from = 0
        for (y in spanning) {
            var start = maxOf(from, heights.countBelow(y - size * SAME_BASELINE))
            // What is raised over the line, a chord's seventh, is part of it.
            while (start > from && sorted[start - 1].let { it.y >= y - size * RAISED_OFFSET && it.span.size <= size * RAISED_SIZE }) start--
            val end = maxOf(start, heights.countAtMost(y + size * SAME_BASELINE))
            result += columns(sorted.subList(from, start))
            result += rows(sorted.subList(start, end), charge).map { it.copy(column = null) }
            from = end
        }
        result += columns(sorted.subList(from, sorted.size))
        return result
    }

    /**
     * Where the columns of [ink] part, null where it is one. The chords printed right of a column's words are part of it, not
     * one of their own, whether they stand at the page's edge, where only what is left of them may hold columns, or before the next one: [onBeside] is told where they start, the leftmost last.
     */
    private fun columnGutter(ink: List<Positioned>, padding: List<Positioned>, height: Double, band: Double, isPage: Boolean, onBeside: (Double) -> Unit): Double? {
        if (!isPage && isTable(ink)) return null
        val gutter = gutter(ink, padding, height, band, isPage) ?: return null
        fun isLeft(glyph: Positioned) = glyph.span.start < gutter
        val right = ink.filter { !isLeft(it) && it.span.text.isNotBlank() && !isEdge(it.y, height) }.sortedBy { it.span.start }
        if (PdfGutter.areFingerings(rows(right) {}.map { it.text })) return gutter
        if (isChordsBeside(ink, gutter, height)) {
            onBeside(gutter)
            return columnGutter(ink.filter(::isLeft), padding.filter(::isLeft), height, band, isPage, onBeside)
        }
        var next = gutter
        var end = right.firstOrNull()?.span?.end ?: return gutter
        for (glyph in right) {
            val start = glyph.span.start
            if (start - end >= band) if (isChordsBeside(ink.filter { it.span.start < start }, gutter, height)) next = start else return next
            end = maxOf(end, glyph.span.end)
        }
        return next
    }

    /** Whether [ink] is all signs standing alone, a table of counted beats or a chord diagram's digits, whose rows are read across. */
    private fun isTable(ink: List<Positioned>) = ink.filter { it.span.text.isNotBlank() }.groupBy { it.y }.values.none { row ->
        val sorted = row.sortedBy { it.span.start }
        sorted.any { it.span.text.length > 1 } || sorted.zipWithNext().any { (glyph, next) -> next.span.start - glyph.span.end <= glyph.span.size * WORD_GAP }
    }

    /**
     * Where the columns of [ink] part. A header or a footer over the gutter, or a page number under it, may hide it or have
     * a line cut in its place, so where no gutter is found that no line crosses, the page's body is searched alone.
     */
    private fun gutter(ink: List<Positioned>, padding: List<Positioned>, height: Double, band: Double, isPage: Boolean): Double? {
        fun find(ink: List<Positioned>, padding: List<Positioned>) = if (ink.none { it.span.text.isNotBlank() }) null else PdfGutter.find(ink, padding, band, isPage)
        val gutter = find(ink, padding)
        if (!isPage || gutter?.isCrossed == false) return gutter?.x
        val inBody = find(ink.filterNot { isEdge(it.y, height) }, padding.filterNot { isEdge(it.y, height) })
        return (inBody?.takeUnless { it.isCrossed } ?: gutter)?.x
    }

    /**
     * The baselines of the lines of [ink] that cross the [gutter]: their ink runs over it, or ends in the [band] before it
     * and goes on behind it anywhere but where the lines of the column there start. One that only fills its column up to
     * the gutter, or has the other column's line beside it, crosses nothing.
     */
    private fun spanning(ink: List<Positioned>, gutter: Double, band: Double, size: Double): List<Double> {
        val (left, right) = ink.partition { it.span.start < gutter }
        val ends = left.groupBy { it.y }.mapValues { (_, row) -> row.maxOf { it.span.end } }
        val starts = right.filter { it.span.text.isNotBlank() }.groupBy { it.y }.mapValues { (_, row) -> row.minOf { it.span.start } }
        val sorted = starts.values.sorted()
        val edge = sorted.maxByOrNull { sorted.countAtMost(it + 1.0) - sorted.countBelow(it) }
        return ends.filter { (y, end) ->
            val next = starts[y]
            end > gutter || end > gutter - band && next != null && edge != null && (abs(next - edge) > 1.0 || next - end < size / 2)
        }.keys.sorted()
    }

    /** [glyphs] without the blanks that do not lead from one printed glyph of their baseline right to the next. */
    private fun withoutPadding(glyphs: List<Positioned>): List<Positioned> = glyphs.groupBy { it.y }.values.flatMap { row ->
        val sorted = row.sortedBy { it.span.start }
        val isInk = sorted.map { it.span.text.isNotBlank() }
        fun isNext(index: Int) = sorted[index].span.let { span -> abs(sorted[index + 1].span.start - span.end) <= span.size * WORD_GAP }
        // How far each glyph's run of glyphs set one right after another has held ink before it, and holds any after it.
        val before = BooleanArray(sorted.size)
        for (index in 1..sorted.lastIndex) before[index] = isNext(index - 1) && (isInk[index - 1] || before[index - 1])
        val after = BooleanArray(sorted.size)
        for (index in sorted.lastIndex - 1 downTo 0) after[index] = isNext(index) && (isInk[index + 1] || after[index + 1])
        sorted.filterIndexed { index, _ -> isInk[index] || before[index] && after[index] }
    }

    /**
     * Whether a page prints its chords in monospace behind the words of its lines, which are set in none: more of its
     * baselines are such a pair than start with chords, as a row over its lyric does in either column of a page.
     */
    private fun isChordsBehindInMonospace(glyphs: List<Positioned>): Boolean {
        val ink = glyphs.filter { it.span.text.isNotBlank() }
        if (ink.all { it.span.isMonospace } || ink.none { it.span.isMonospace }) return false
        var behind = 0
        var alone = 0
        for (group in glyphs.groupBy { it.y }.values) {
            val parts = apart(group).map { part -> ChordSheetConverter.isChordLine(rows(part) {}.joinToString(" ") { it.text }) }
            if (parts.size == 2 && !parts[0] && parts[1]) behind++ else if (parts[0]) alone++
        }
        return behind >= FEWEST_CHORDS_BESIDE && behind > alone
    }

    /**
     * Whether what stands right of the [gutter] is no column but the chords of the lines left of it: two thirds of its
     * words, or of its lines, are chords, and few of the lines left of it hold any. A column's chords stand under the names
     * of its sections or over its words, so more than half of its lines are chords either way. They need not stand on the
     * baselines of those lines, as a page may set them in rows of their own. The page's margins say nothing of either.
     */
    private fun isChordsBeside(ink: List<Positioned>, gutter: Double, height: Double): Boolean {
        // Only the lines' chords are asked for, so no gap is worth more than a blank of the page's text.
        val (left, right) = ink.filterNot { isEdge(it.y, height) }.map { it.copy(span = it.span.copy(isMonospace = false)) }.partition { it.span.start < gutter }
            .let { (left, right) -> rows(left) {} to rows(right) {} }
        fun hasChords(line: Line) = ChordSheetConverter.isChordLine(line.text) || bracketed.findAllInOnePass(line.text).any { ChordSheetConverter.isChordLine(it.groupValues[1]) }
        if (left.isEmpty() || right.size < FEWEST_CHORDS_BESIDE || left.count(::hasChords) * 4 >= left.size) return false
        val words = right.map { line -> line.text.split(' ', '|').filter { word -> word.any(Char::isLetterOrDigit) }.map(ChordSheetConverter::isChordLine) }
        val chords = words.sumOf { line -> line.count { it } }
        val chordLines = words.count { line -> line.isNotEmpty() && line.count { it } * 2 >= line.size }
        return chordLines * 2 > right.size && (chords * 3 >= words.sumOf { it.size } * 2 || chordLines * 3 >= right.size * 2)
    }

    /**
     * [items], in the order of their baselines and there as they were drawn, without the blanks a row goes on with past the
     * [gutter]: read into the other column, they would stand before its line on that baseline or among its letters.
     */
    private fun withoutPaddingPast(gutter: Double, items: List<Positioned>): List<Positioned> {
        fun isLeft(glyph: Positioned) = glyph.span.start < gutter
        // The printed glyphs drawn before and after each one, on its baseline: what a blank belongs to.
        fun neighbours(order: List<Positioned>): List<Positioned?> {
            var ink: Positioned? = null
            return order.map { glyph -> ink.also { if (glyph.span.text.isNotBlank()) ink = glyph }?.takeIf { it.y == glyph.y } }
        }
        val before = neighbours(items)
        val after = neighbours(items.asReversed()).asReversed()
        return items.filterIndexed { index, glyph ->
            glyph.span.text.isNotBlank() || before[index]?.let { isLeft(it) == isLeft(glyph) } != false ||
                after[index]?.let { isLeft(it) == isLeft(glyph) && glyph.span.start < it.span.start } == true
        }
    }

    /**
     * The lines of the column read second, [lines], set above every line of the column read first, [other], that reach
     * into the gutter by more than a [band] past where the rest of their column starts: a title and credit centred over
     * both columns, which a gutter left of them puts in the second column, though they are read before both.
     */
    private fun overGutter(lines: List<Line>, other: List<Line>, isRightOfGutter: Boolean, band: Double): Set<Line> {
        val top = other.minOfOrNull { it.y } ?: return emptySet()
        val (above, below) = lines.filter { line -> line.spans.any { it.text.isNotBlank() } }.partition { it.y < top }
        if (below.isEmpty()) return emptySet()
        return if (isRightOfGutter) {
            val edge = below.minOf { it.spans.first().start }
            above.filter { it.spans.first().start < edge - band }.toSet()
        } else {
            val edge = below.maxOf { it.spans.last().end }
            above.filter { it.spans.last().end > edge + band }.toSet()
        }
    }

    /**
     * [items] set into lines by their baselines alone, with no column searched for: how a header or a footer reads, its
     * parts at both margins on one line. A line holding right-to-left text is put into reading order ([PdfBidi]), in the
     * direction the side it is aligned to among [items] says, else the one most letters of their lines that are not chord
     * rows read in: a Hebrew sheet's chord names would otherwise outvote its lyrics.
     */
    fun rows(items: List<Positioned>, charge: (Int) -> Unit): List<Line> {
        if (items.isEmpty()) return emptyList()
        val groups = mutableListOf<MutableList<Positioned>>()
        for (glyph in items.sortedBy { it.y }) {
            val group = groups.lastOrNull()
            if (group == null || abs(group.first().y - glyph.y) > minOf(group.first().span.size, glyph.span.size) * SAME_BASELINE) groups += mutableListOf(glyph)
            else group += glyph
        }
        val lines = attachRaised(groups).flatMap { (y, group) -> apart(group).map { y to it } }.map { (y, group) ->
            val spans = mutableListOf<ChordSheet.Span>()
            // Where the last glyph of each text was set, which finds one drawn again beside other letters without a search.
            val drawn = mutableMapOf<String, ChordSheet.Span>()
            for (glyph in withoutShadow(group).sortedBy { it.span.start }) {
                val previous = spans.lastOrNull()
                val span = glyph.span
                // Some producers paint a shadow or a bold over the same glyphs, a hair beside them or after the whole line. No
                // two letters of a word, not even two of the narrowest, start so near each other.
                val repeated = drawn[span.text]
                if (repeated != null && span.start - repeated.start < maxOf(0.1, minOf(span.size, repeated.size) * OVERPRINT)) continue
                drawn[span.text] = span
                val gap = if (previous == null) 0.0 else span.start - previous.end
                if (gap > span.size * WORD_GAP && previous?.text?.endsWith(' ') != true && !span.text.startsWith(' ')) {
                    val count = blanks(span, gap)
                    charge(count)
                    spans += ChordSheet.Span(" ".repeat(count), previous!!.end, span.start, span.size, isMonospace = span.isMonospace)
                }
                spans += span
            }
            Line(spans, y)
        }.let { withChordRowsJoined(it, charge) }
        val column = PdfBidi.Column(
            left = items.minOf { it.span.start },
            right = items.maxOf { it.span.end },
            direction = writingDirectionOf(lines.map { it.text }.filterNot(ChordSheetConverter::isChordLine).joinToString("\n")),
        )
        // The parts [apart] cut a baseline into are read in the column's direction, but a monospace chord row's last: it is
        // set over the line under it, so a control printed beside it must not come between them. A proportional part that
        // is a chord's name is the label of the monospace line it stands beside.
        fun isChordRow(line: Line) = line.spans.all { it.isMonospace || it.text.isBlank() } && ChordSheetConverter.isChordLine(line.text)
        val ordered = lines.groupBy { it.y }.values.flatMap { parts ->
            val read = if (column.direction == WritingDirection.RIGHT_TO_LEFT) parts.asReversed() else parts
            if (read.size == 1) read else read.sortedBy(::isChordRow)
        }
        return ordered.map { line -> line.copy(spans = PdfBidi.readingOrder(line.spans, column), column = column) }
    }

    /**
     * A line's [glyphs], in the order they were drawn, without the words drawn a second time less than a letter beside
     * where they stand: over themselves, as no words sung twice are.
     */
    private fun withoutShadow(glyphs: List<Positioned>): List<Positioned> {
        val runs = mutableListOf<MutableList<Positioned>>()
        for (glyph in glyphs) {
            val before = runs.lastOrNull()?.last()?.span
            // A run is drawn from the left with no more than a blank or two between its letters.
            if (before != null && glyph.span.start - before.end in -before.size * RUN_OVERLAP..before.size) runs.last() += glyph else runs += mutableListOf(glyph)
        }
        if (runs.size < 2) return glyphs
        val printed = mutableMapOf<String, Double>()
        return runs.filter { run ->
            val ink = run.filter { it.span.text.isNotBlank() }
            if (ink.size < 2) return@filter true
            val text = ink.joinToString("") { it.span.text }
            val start = ink.first().span.start
            val isShadow = printed[text]?.let { abs(start - it) < ink.first().span.size && abs(start - it) < ink.last().span.end - start } == true
            if (!isShadow) printed[text] = start
            !isShadow
        }.flatten()
    }

    /**
     * [lines], from the top, with the chords of one row set at uneven heights on one line: two rows of chords nearer each
     * other than any two lines of text, no chord of one over a chord of the other.
     */
    private fun withChordRowsJoined(lines: List<Line>, charge: (Int) -> Unit): List<Line> {
        val joined = mutableListOf<Line>()
        for (line in lines) {
            val above = joined.lastOrNull()
            if (above != null && isSameChordRow(above, line)) joined[joined.lastIndex] = Line(besideEachOther(above.spans + line.spans, charge), above.y) else joined += line
        }
        return joined
    }

    private fun isSameChordRow(above: Line, line: Line): Boolean {
        val size = (above.spans + line.spans).minOf { it.size }
        if (line.y <= above.y || line.y - above.y > size * UNEVEN_ROW) return false
        val ink = (above.spans + line.spans).filter { it.text.isNotBlank() }.sortedBy { it.start }
        return ink.isNotEmpty() && ink.zipWithNext().all { (a, b) -> a.end <= b.start + size * RAISED_ATTACHMENT } &&
            ChordSheetConverter.isChordLine(above.text) && ChordSheetConverter.isChordLine(line.text)
    }

    /** How many blanks the [gap] before [span] is, which only a monospace font counts. */
    private fun blanks(span: ChordSheet.Span, gap: Double) = if (span.isMonospace) (gap / (span.size * 0.6)).roundToInt().coerceIn(1, 1000) else 1

    /** The printed ones of [spans] from the left, a blank wherever they leave room for one. */
    private fun besideEachOther(spans: List<ChordSheet.Span>, charge: (Int) -> Unit): List<ChordSheet.Span> {
        val ink = spans.filter { it.text.isNotBlank() }.sortedBy { it.start }
        return ink.flatMapIndexed { index, span ->
            val previous = ink.getOrNull(index - 1)
            if (previous == null || span.start - previous.end <= span.size * WORD_GAP) listOf(span)
            else listOf(ChordSheet.Span(" ".repeat(blanks(span, span.start - previous.end).also(charge)), previous.end, span.start, span.size, isMonospace = span.isMonospace), span)
        }
    }

    /**
     * The glyphs of one baseline, [group], cut into the runs a page sets apart on it: where a gap of [APART] ems parts
     * glyphs all set in monospace from glyphs set in none, the two are no line together. A page's controls printed beside
     * a sheet typed in monospace (a "change key" button level with a chord row) are such a run; a chord row's own gaps
     * part monospace from monospace, and a sheet set in one proportional type has no such edge, so both stay whole.
     * A control read before a lyric on its baseline still stands between that lyric and the chord row above it, since
     * nothing on one baseline tells a control from a lyric's margin label.
     */
    private fun apart(group: List<Positioned>): List<List<Positioned>> {
        val sorted = group.sortedBy { it.span.start }
        val runs = mutableListOf(mutableListOf(sorted.first()))
        for ((before, glyph) in sorted.zipWithNext()) {
            if (glyph.span.start - before.span.end >= minOf(before.span.size, glyph.span.size) * APART) runs += mutableListOf(glyph)
            else runs.last() += glyph
        }
        if (runs.size == 1) return listOf(group)
        fun types(run: List<Positioned>) = run.filter { it.span.text.isNotBlank() }.mapTo(mutableSetOf()) { it.span.isMonospace }
        val parts = mutableListOf(runs.first())
        // The types of the last part, kept as it grows: a baseline of glyphs all far apart is a run a glyph.
        val partTypes = types(runs.first())
        for (run in runs.drop(1)) {
            val runTypes = types(run)
            val previous = partTypes.singleOrNull()
            val next = runTypes.singleOrNull()
            if (previous != null && next != null && previous != next) {
                parts += run
                partTypes.clear()
            } else {
                parts.last() += run
            }
            partTypes += runTypes
        }
        return if (parts.size == 1) listOf(group) else parts
    }

    /**
     * The baselines and glyphs of [groups] (in baseline order) with each superscript or subscript run joined to the line
     * it is set on, where it belongs to the word it follows (`2nd`), never a line of its own: a run in smaller type
     * within about half an em of a neighbouring line's baseline, each glyph of it starting where that line's text or the run
     * itself ends and over none of that line's letters. An accidental raised so (TeX's `B♭`) may be in type of any size.
     * A chord stands over its syllable, so a chord row set tightly above its lyric stays a row of its own. Chords printed
     * beside the words are on no baseline of theirs, so a line of the words may stand between such a run and its own line, or
     * at the run's very height ([withoutRaised]).
     */
    private fun attachRaised(groups: List<List<Positioned>>): List<Pair<Double, List<Positioned>>> {
        val lines = groups.map { it.toMutableList() }
        val baselines = groups.map { it.first().y }
        // Linked rather than removed from a list, which would move every line after a run each time one joins its line.
        val previous = IntArray(lines.size) { it - 1 }
        val next = IntArray(lines.size) { if (it + 1 < lines.size) it + 1 else -1 }
        val isJoined = BooleanArray(lines.size)
        var work = 0L
        val charge = { comparisons: Long -> work += comparisons; work <= MAX_RAISED_WORK }
        var index = if (lines.isEmpty()) -1 else 0
        while (index >= 0) {
            val run = lines[index]
            val (after, before) = next[index] to previous[index]
            val isDrawn = run.any { it.span.text.isNotBlank() }
            val nearest = listOf(after, before, if (isDrawn && after >= 0) next[after] else -1, if (isDrawn && before >= 0) previous[before] else -1).filter { it >= 0 }
            val host = if (isDrawn) nearest.firstOrNull { isRaisedOn(run, baselines[it], lines[it], charge) } else null
            if (host != null) {
                lines[host] += withoutBlankLead(run)
                isJoined[index] = true
                if (previous[index] >= 0) next[previous[index]] = next[index]
                if (next[index] >= 0) previous[next[index]] = previous[index]
            }
            if (host == null && nearest.isNotEmpty()) withoutRaised(run) { part -> nearest.firstOrNull { isRaisedOn(part, baselines[it], lines[it], charge) }?.let { lines[it] += part } != null }
            index = next[index]
        }
        return lines.indices.filterNot { isJoined[it] }.map { baselines[it] to lines[it] }
    }

    /**
     * Takes out of [line] each part set an em or more behind the rest of it, in a type or at a height none of the rest is, that
     * [attach] finds a line for. A chord of a row stands clear of the lyric under it the same way, and is one of its own row.
     */
    private fun withoutRaised(line: MutableList<Positioned>, attach: (List<Positioned>) -> Boolean) {
        val parts = mutableListOf<MutableList<Positioned>>()
        var end = 0.0
        for (glyph in line.filter { it.span.text.isNotBlank() }.sortedBy { it.span.start }) {
            if (parts.isEmpty() || glyph.span.start - end >= glyph.span.size) parts += mutableListOf(glyph) else parts.last() += glyph
            end = maxOf(end, glyph.span.end)
        }
        if (parts.size < 2) return
        val sets = parts.map { part -> part.mapTo(mutableSetOf()) { it.span.size to it.y } }
        val uses = sets.flatten().groupingBy { it }.eachCount()
        line -= parts.filterIndexed { index, part -> index > 0 && sets[index].all { uses.getValue(it) == 1 } && attach(part) }.flatten().toSet()
    }

    private fun isRaisedOn(run: List<Positioned>, y: Double, glyphs: List<Positioned>, charge: (Long) -> Boolean): Boolean {
        val size = glyphs.maxOf { it.span.size }
        if (run.any { it.span.size > size * RAISED_SIZE && it.span.text !in ACCIDENTALS } || run.any { abs(it.y - y) > size * RAISED_OFFSET }) return false
        // Every glyph of the run is compared with every one of the line's, so a page setting thousands of runs beside one
        // line pays for the comparisons; once [MAX_RAISED_WORK] is spent, a run stays a line of its own.
        if (!charge(run.size.toLong() * (glyphs.size + run.size))) return false
        val ink = glyphs.filter { it.span.text.isNotBlank() }
        val ends = mutableListOf<Double>()
        return run.sortedBy { it.span.start }.all { glyph ->
            val tolerance = size * RAISED_ATTACHMENT
            // Raised against the very glyph it follows: a line may start with a letter as tall as two, or hold a banner's.
            fun follows(other: Positioned) = abs(glyph.span.start - other.span.end) <= tolerance && abs(glyph.y - y) <= other.span.size * RAISED_OFFSET &&
                (glyph.span.size <= other.span.size * RAISED_SIZE || glyph.span.text in ACCIDENTALS)
            ink.none { it.span.start < glyph.span.end - tolerance && it.span.end > glyph.span.start + tolerance } &&
                (ends.any { abs(glyph.span.start - it) <= tolerance } || glyphs.any(::follows)).also { if (it) ends += glyph.span.end }
        }
    }

    /** A raised [run] without the blanks before its first printed glyph, which starts where they did: a suffix typed ` Maj7` is its chord's all the same. */
    private fun withoutBlankLead(run: List<Positioned>): List<Positioned> {
        val sorted = run.sortedBy { it.span.start }
        val printed = sorted.dropWhile { it.span.text.isBlank() }
        return listOf(printed.first().let { it.copy(span = it.span.copy(start = sorted.first().span.start)) }) + printed.drop(1)
    }

    /**
     * The narrowest whitespace between columns, in ems of the text: well above the space between two words, and below
     * the gutter Campfire's own export leaves at its largest text size, 18 points at 20.
     */
    private const val GUTTER_WIDTH = 0.8

    private val bracketed = Regex("\\[([^\\]\\s]+)]")

    /** The gap, in ems, that parts a run set in monospace from one set in none on one baseline ([apart]). */
    private const val APART = 4.0

    /** How far beside a glyph, in ems, the same one drawn again is a second print of it. */
    private const val OVERPRINT = 0.1

    /** How far, in ems, a letter may be drawn back over the one before it in the same word. */
    private const val RUN_OVERLAP = 0.3

    /** How far apart two glyphs of one line may be set, and how near two rows of chords are one row, in ems. */
    private const val SAME_BASELINE = 0.22
    private const val UNEVEN_ROW = 0.5

    /** The gap between two glyphs that is a blank, in ems. */
    private const val WORD_GAP = 0.25

    /** How many lines of chords printed beside the words are no accident, whatever a few others beside them are. */
    private const val FEWEST_CHORDS_BESIDE = 3

    /** How many glyph comparisons the superscripts and subscripts of one set of lines may take. */
    private const val MAX_RAISED_WORK = 1L shl 24

    /** The largest share of its line's type a superscript or subscript is set in. */
    private const val RAISED_SIZE = 0.8

    /** The signs raised beside a letter without being set in smaller type. */
    private val ACCIDENTALS = setOf("\u266d", "\u266e", "\u266f")

    /** How far, in ems of its line's type, a superscript's or subscript's baseline lies from its line's at most: half of one, as Word raises a chord's suffix, and what rounding its place adds. */
    private const val RAISED_OFFSET = 0.55

    /** How far, in ems of its line's type, a superscript or subscript starts from the end of the text it follows at most. */
    private const val RAISED_ATTACHMENT = 0.15
}
