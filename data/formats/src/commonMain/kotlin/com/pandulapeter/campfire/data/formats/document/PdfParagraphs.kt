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

import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Line
import kotlinx.coroutines.yield

/**
 * The blank lines a PDF draws only as space: a gap over [ABSOLUTE_GAP] ems whatever the document's leading (unless its
 * column is set that loosely throughout, as a page whose script has tall letters sets its every line), or one that
 * stands out from the step the document sets its lines at, so a tightly set songbook's stanza breaks are seen too. The
 * latter only parts two runs of [STANZA_LINES] lines or more each set at the usual step: a line or two set apart is a
 * field or a note of its own (a header's credit wrapped onto a second line, a chord diagram's name over its frets), which
 * blank lines would only cut off from what it belongs to.
 *
 * A line drawn with nothing but spaces is a blank line only where the printed lines around it leave room for one: an editor
 * as often draws an empty paragraph over a line of the song, or between two set as near as any others ([withoutUnseen]).
 */
internal object PdfParagraphs {
    /**
     * The document's [pages] of lines as the converter reads them, a blank line wherever a gap stands out. Steps are
     * measured in ems of the larger type of the two lines, so a heading's bigger type does not read as a gap.
     */
    suspend fun lines(pages: List<List<Line>>): List<List<ChordSheet.Line>> {
        val usual = usualStep(pages)
        return pages.map { page ->
            yield()
            val lines = withoutUnseen(page, usual)
            val columns = lines.mapNotNull { it.column }.distinct()
            val absoluteGaps = absoluteGaps(lines)
            val result = mutableListOf<ChordSheet.Line>()
            fun isGap(index: Int) = usual != null && step(lines[index - 1], lines[index]) > usual * RELATIVE_GAP
            fun isRun(index: Int) = index in 1..lines.lastIndex && lines[index - 1].column === lines[index].column &&
                lines[index].y > lines[index - 1].y && !isGap(index)
            fun partsStanzas(index: Int) = isGap(index) && (1..<STANZA_LINES).all { isRun(index - it) && isRun(index + it) }
            lines.forEachIndexed { index, line ->
                val previous = lines.getOrNull(index - 1)
                val isApart = listOfNotNull(previous, over(lines, index)).any { step(it, line) > absoluteGaps.getValue(line.column) }
                if (previous != null && (isApart || partsStanzas(index))) result += ChordSheet.Line(emptyList())
                result += ChordSheet.Line(line.spans, baseline = line.y, column = line.column?.let(columns::indexOf))
            }
            result
        }
    }

    /**
     * [lines] without the ones of spaces alone whose printed neighbours in the column stand no more than a tenth further
     * apart than the [usual] step, where nobody sees a blank line. The step is in ems of the smaller type here: under a
     * title, one drawn is meant.
     */
    private fun withoutUnseen(lines: List<Line>, usual: Double?): List<Line> {
        if (usual == null) return lines
        val nearest = minOf(usual * UNSEEN_GAP, ABSOLUTE_GAP)
        val above = lines.runningFold<Line, Line?>(null) { printed, line -> if (line.text.isBlank()) printed else line }
        val under = lines.reversed().runningFold<Line, Line?>(null) { printed, line -> if (line.text.isBlank()) printed else line }.reversed()
        return lines.filterIndexed { index, line ->
            val previous = above[index]
            val next = under[index + 1]
            line.text.isNotBlank() || previous == null || next == null || previous.column !== next.column || next.y <= previous.y || (next.y - previous.y) / minOf(sizeOf(previous), sizeOf(next)) > nearest
        }
    }

    /**
     * The step most of the document's lines are set at, in ems, or null for a document of too few lines to tell. A chord
     * sheet alternates two steps by design (a chord row sits closer to its lyric than to the lyric before it), so the
     * median can fall on the shorter one and a lyric followed by a chord row would read as a stanza break; a quantile
     * above the half lands on the longer one while gaps stay under two lines in five, as they do in any song. Only printed
     * lines set one over the other tell it, since one of spaces alone may stand anywhere between them, and the chords
     * printed right of the words on lines of their own at any height.
     */
    private fun usualStep(pages: List<List<Line>>): Double? {
        val steps = pages.flatMap { lines ->
            lines.zipWithNext()
                .filter { (previous, line) -> previous.column === line.column && line.y > previous.y && isOver(previous, line) }
                .map { (previous, line) -> step(previous, line) }
        }.sorted()
        return if (steps.size < MINIMUM_STEPS) null else steps[(steps.size * USUAL_QUANTILE).toInt()]
    }

    /**
     * The step over which a gap is a blank line in each column of a page: [ABSOLUTE_GAP], or a fifth more than the step
     * the column sets most of its lines at where that is already as wide, so a column whose leading is two ems and more
     * (Chrome sets an Indic script's lines that far apart, chord rows among them) is not read as a blank line a row.
     */
    private fun absoluteGaps(lines: List<Line>): Map<PdfBidi.Column?, Double> = lines.groupBy { it.column }.mapValues { (_, column) ->
        val steps = column.zipWithNext().filter { (previous, line) -> line.y > previous.y }.map { (previous, line) -> step(previous, line) }.sorted()
        val leading = if (steps.size < MINIMUM_STEPS) 0.0 else steps[(steps.size * USUAL_QUANTILE).toInt()]
        maxOf(ABSOLUTE_GAP, leading * LEADING_GAP)
    }

    /** The line that the one at [index] stands under, past the chords printed beside the two. */
    private fun over(lines: List<Line>, index: Int): Line? {
        if (lines[index].isBeside || lines.getOrNull(index - 1)?.isBeside != true) return null
        return (index - 1 downTo 0).firstOrNull { !lines[it].isBeside }?.let(lines::get)?.takeIf { it.text.isNotBlank() && it.column === lines[index].column && it.y < lines[index].y }
    }

    /** Whether the print of [above] and [line] shares any of the page's width. */
    private fun isOver(above: Line, line: Line): Boolean {
        val upper = above.spans.filter { it.text.isNotBlank() }
        val lower = line.spans.filter { it.text.isNotBlank() }
        return upper.isNotEmpty() && lower.isNotEmpty() && upper.minOf { it.start } < lower.maxOf { it.end } && lower.minOf { it.start } < upper.maxOf { it.end }
    }

    private fun step(previous: Line, line: Line) = (line.y - previous.y) / maxOf(sizeOf(previous), sizeOf(line))

    private fun sizeOf(line: Line) = line.spans.filter { it.text.isNotBlank() }.ifEmpty { line.spans }.maxOfOrNull { it.size } ?: 12.0

    private const val ABSOLUTE_GAP = 2.2
    private const val RELATIVE_GAP = 1.4
    private const val LEADING_GAP = 1.2
    private const val UNSEEN_GAP = 1.1
    private const val USUAL_QUANTILE = 0.6
    private const val MINIMUM_STEPS = 8
    private const val STANZA_LINES = 3
}
