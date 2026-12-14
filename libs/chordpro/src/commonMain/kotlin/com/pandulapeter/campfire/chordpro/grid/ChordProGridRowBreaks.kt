/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * Where a grid's written lines break: [ROW_BARS] bars to a line, or the measures its start line's shape names
 * (`{start_of_grid: 8x4}`), whatever the time signature, filled from the top of each run of plain chord lines, the last
 * line of a run holding the rest. A run is the consecutive lines of plain bars of one grid, ended by anything else (a
 * blank line, a `#` line, a directive, a line continued over several) and by a line that is never joined or split: one
 * with a label in its margin, text or a count after its bars (a count repeats its own line), a chord line a strum row
 * plays and that strum row, and one leaving out an outer bar line. Two lines join where their bar lines make one
 * (`|` and `|` a `|`, `:|` and `|:` a `:|:`), and a line split at a bar line writes its closing half above and its opening
 * half, a volta's number with it, below (`:|2` is `:|` and `|2`); a pair that makes no one bar line (`||` and `|:`) stays
 * a break. What is heard is the same either way, and a grid already so written is kept byte for byte.
 */
public object ChordProGridRowBreaks {

    /** How many bars a written line of a grid holds where its shape names no measures. */
    public const val ROW_BARS: Int = 4

    private val voltaRegex = Regex("(:?)\\|(\\d+)")

    /** [text] with every grid's lines broken as the standard says: what the editor's Prettify writes. */
    public fun withStandardRows(text: String): String {
        val replacements = mutableMapOf<Int, Replacement>()
        GridEnvironmentSpan.spansOf(text).forEach { span ->
            replacementsOf(span, fromLine = 0, isOneRun = false).associateByTo(replacements) { it.start }
        }
        return applied(text, replacements)
    }

    /** [text] with every line of the grid [environment] broken as the standard says: what a writer of all its lines calls. */
    internal fun withStandardRows(text: String, environment: Int): String = withRows(text, environment, fromLine = 0, isOneRun = false)

    /**
     * [text] with the lines of the grid [environment] from its line [fromLine] (a line as [GridEdit] numbers them) to the
     * end of that line's run broken as the standard says, every other line kept: what a writer calls after an edit of
     * that line.
     */
    internal fun withRunReflowed(text: String, environment: Int, fromLine: Int): String = withRows(text, environment, fromLine, isOneRun = true)

    /** How many bars a written line of the grid started with [directiveValue] holds. */
    internal fun barsPerRowOf(directiveValue: String?) = GridShapes.measuresOf(directiveValue) ?: ROW_BARS

    private fun withRows(text: String, environment: Int, fromLine: Int, isOneRun: Boolean): String {
        val span = GridEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        return applied(text, replacementsOf(span, fromLine, isOneRun).associateBy { it.start })
    }

    /** The written lines from [start], [count] of them, to be written as [lines]. */
    private class Replacement(val start: Int, val count: Int, val lines: List<String>)

    /** A plain line's bar lines (one more than its bars) and the cells between each two, as written. */
    private class PlainLine(val index: Int, val raw: String, val barLines: List<String>, val bodies: List<String>)

    /** The lines of [span] to be written otherwise, from its line [fromLine] to its end, or to the end of that line's run. */
    private fun replacementsOf(span: GridEnvironmentSpan, fromLine: Int, isOneRun: Boolean): List<Replacement> {
        val written = ChordProGridBars.linesOf(span.lines.map { it.text.tokens })
        val perRow = barsPerRowOf(span.directiveValue)
        val replacements = mutableListOf<Replacement>()
        var segment = mutableListOf<PlainLine>()
        fun flush() {
            if (segment.isNotEmpty()) reflowed(segment, perRow)?.let(replacements::add)
            segment = mutableListOf()
        }
        for (line in fromLine.coerceAtLeast(0) until span.lines.size) {
            val plain = plainLineOf(span.lines[line], written[line], written.getOrNull(line + 1))
            val previous = segment.lastOrNull()
            val endsRun = plain == null || (previous != null && previous.index + 1 != plain.index)
            if (endsRun && isOneRun && line > fromLine) break
            if (plain == null) {
                flush()
                continue
            }
            if (endsRun || (previous != null && joined(previous.barLines.last(), plain.barLines.first()) == null)) flush()
            segment += plain
        }
        flush()
        return replacements
    }

    /** [textLine] read as a line a run may join or split, or null where it is none. */
    private fun plainLineOf(textLine: GridTextLine, line: GridWrittenLine, next: GridWrittenLine?): PlainLine? {
        if (textLine.writtenLineCount != 1 || line.isStrumRow || next?.isStrumRow == true || line.bars.isEmpty()) return null
        if (line.margin != null || line.trailing != null) return null
        val text = textLine.text
        val barLines = listOf(text.bars.first().opening ?: return null) + text.bars.map { it.closing ?: return null }
        if (barLines.any { halvesOf(text.words[it].value) == null }) return null
        val bodies = text.bars.map { bar ->
            if (bar.cells.isEmpty()) "" else text.raw.substring(text.words[bar.cells.first].range.first, text.words[bar.cells.last].range.last + 1)
        }
        return PlainLine(textLine.index, text.raw, barLines.map { text.words[it].value }, bodies)
    }

    /**
     * The lines of [segment] (lines that join, one after another) rewritten [perRow] bars to a line, or null where they
     * already are. A line holding the same bars as before is kept as written, as its bar lines are the same.
     */
    private fun reflowed(segment: List<PlainLine>, perRow: Int): Replacement? {
        val sizes = segment.map { it.bodies.size }
        val total = sizes.sum()
        // Counted from the bars rather than by rounding up, which overflows for a shape naming more measures than an Int holds.
        val wanted = (0 until total step perRow).map { minOf(perRow, total - it) }
        if (sizes == wanted) return null
        val barLines = mutableListOf(segment.first().barLines.first())
        val bodies = mutableListOf<String>()
        val kept = mutableMapOf<Int, PlainLine>()
        segment.forEachIndexed { index, line ->
            if (index > 0) barLines[barLines.lastIndex] = joined(barLines.last(), line.barLines.first())!!
            kept[bodies.size] = line
            barLines += line.barLines.drop(1)
            bodies += line.bodies
        }
        val indent = segment.first().raw.takeWhile { it.isWhitespace() }
        var from = 0
        val lines = wanted.map { count ->
            val to = from + count
            val keptLine = kept[from]?.takeIf { it.bodies.size == count }
            val opening = if (from == 0) barLines.first() else halvesOf(barLines[from])!!.second
            val words = listOf(opening) + (from until to).flatMap { bar ->
                val closing = barLines[bar + 1].let { if (bar + 1 == to && to < total) halvesOf(it)!!.first else it }
                listOfNotNull(bodies[bar].takeIf { it.isNotEmpty() }, closing)
            }
            from = to
            keptLine?.raw ?: (indent + words.joinToString(" "))
        }
        return Replacement(start = segment.first().index, count = segment.size, lines = lines)
    }

    /**
     * The bar line [barLine] as the closing half a line ends with and the opening half the next one starts with, were the
     * line broken there, or null for one that is never broken or joined (`|2>`).
     */
    private fun halvesOf(barLine: String): Pair<String, String>? = when (barLine) {
        "|" -> "|" to "|"
        "||" -> "||" to "|"
        "|." -> "|." to "|"
        "|:" -> "|" to "|:"
        ":|" -> ":|" to "|"
        ":|:" -> ":|" to "|:"
        else -> voltaRegex.matchEntire(barLine)?.let { match -> (if (match.groupValues[1].isEmpty()) "|" else ":|") to "|${match.groupValues[2]}" }
    }

    /**
     * The one bar line that a line ending in [closing] and the next starting with [opening] make, or null where they make
     * none: the bar line [halvesOf] splits into those two halves.
     */
    private fun joined(closing: String, opening: String): String? {
        val isVolta = opening.startsWith("|") && voltaRegex.matches(opening)
        return when {
            closing == "|" && (opening == "|" || opening == "|:" || isVolta) -> opening
            opening == "|" && (closing == "||" || closing == "|." || closing == ":|") -> closing
            closing == ":|" && opening == "|:" -> ":|:"
            closing == ":|" && isVolta -> ":$opening"
            else -> null
        }
    }

    private fun applied(text: String, replacements: Map<Int, Replacement>): String {
        if (replacements.isEmpty()) return text
        val written = ChordProLines.splitLines(text)
        val output = ArrayList<String>(written.size)
        var index = 0
        while (index < written.size) {
            val replacement = replacements[index]
            if (replacement == null) {
                output += written[index++]
            } else {
                output += replacement.lines
                index += replacement.count
            }
        }
        return ChordProLines.joinLines(output, text)
    }
}
