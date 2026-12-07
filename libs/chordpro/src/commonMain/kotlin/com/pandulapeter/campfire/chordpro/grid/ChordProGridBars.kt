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

import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * The bars of a grid as they are written, the one reading of where a grid line's bars begin and end that the song view
 * draws and [ChordProGridPlayback] plays, so that the two never disagree about a bar.
 */
public object ChordProGridBars {

    private const val CHORD_POSITION = "/"
    private const val DEFAULT_BAR_LENGTH = 4
    private const val TWO_BAR_REPEAT = "%%"

    /**
     * The lines of one run of a grid, each a line's tokens. A line that leaves out its outer bar lines (`G | D | Em | C`)
     * still has those cells as its first and last bars, and a line's last bar line opens no bar. A `%%` ending a line
     * covers the empty first bar of the next chord line, as it covers the empty bar after it on its own line.
     */
    public fun linesOf(run: List<List<GridToken>>): List<GridWrittenLine> {
        var before: GridWrittenBar? = null
        return run.map { tokens ->
            val line = tokens.toLine()
            if (line.isStrumRow || line.bars.isEmpty()) return@map line
            val first = line.bars.first()
            val covered = if (first.cells.isEmpty() && before.isTwoBarRepeat) {
                line.copy(bars = listOf(first.copy(isCoveredByRepeat = true)) + line.bars.drop(1))
            } else {
                line
            }
            before = covered.bars.last()
            covered
        }
    }

    /**
     * The bar length most of the timed bars of [lines] have ([GridWrittenBar.isTimed], counted in cells), the longer of two
     * as common, or four cells for lines with no bar to count: what an empty bar or a bar of a repeat sign lasts.
     */
    public fun commonBarLength(lines: List<GridWrittenLine>): Int = lines.flatMap { line -> line.bars.filter { it.isTimed }.map { it.cells.size } }
        .groupingBy { it }.eachCount().entries.maxWithOrNull(compareBy({ it.value }, { it.key }))?.key ?: DEFAULT_BAR_LENGTH

    /**
     * Where each bar of the line whose tokens are [tokens] stands among them, by the one rule [linesOf] reads bars by, so
     * that a writer edits exactly the bar a reader sees.
     */
    internal fun barTokensOf(tokens: List<GridToken>): List<GridBarTokens> {
        val lastCell = tokens.indexOfLast { !it.isLabel }
        val bars = mutableListOf<GridBarTokens>()
        var opening: Int? = null
        var cellsStart = tokens.indexOfFirst { !it.isLabel }.let { if (it < 0) tokens.size else it }
        var isOpen = false
        for (index in cellsStart..lastCell) {
            if (tokens[index] is GridToken.Bar) {
                if (isOpen) bars += GridBarTokens(opening = opening, cells = cellsStart until index, closing = index)
                opening = index
                cellsStart = index + 1
            }
            isOpen = true
        }
        // A line's last bar line opens no bar: only cells written after it (a line without its closing bar line) make one.
        if (cellsStart <= lastCell) bars += GridBarTokens(opening = opening, cells = cellsStart..lastCell, closing = null)
        return bars
    }

    private fun List<GridToken>.toLine(): GridWrittenLine {
        val firstCell = indexOfFirst { !it.isLabel }.let { if (it < 0) size else it }
        val lastCell = indexOfLast { !it.isLabel }
        val bars = mutableListOf<GridWrittenBar>()
        barTokensOf(this).forEach { span ->
            val opening = span.opening?.let { (this[it] as GridToken.Bar).text }
            bars += bar(
                opening = opening?.let(::kindOf) ?: GridBarLineKind.SINGLE,
                voltaLabel = opening?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() },
                cells = slice(span.cells),
                closing = span.closing?.let { kindOf((this[it] as GridToken.Bar).text) } ?: GridBarLineKind.SINGLE,
                before = bars.lastOrNull(),
            )
        }
        val strumMark = (firstOrNull() as? GridToken.Bar)?.text?.lastOrNull()?.takeIf { it == 'S' || it == 's' }
        return GridWrittenLine(
            margin = take(firstCell).labelText(),
            bars = bars,
            trailing = if (lastCell < 0) null else drop(lastCell + 1).labelText(),
            isStrumRow = strumMark != null,
            hasBarLines = strumMark != 's',
        )
    }

    private fun bar(opening: GridBarLineKind, voltaLabel: String?, cells: List<GridToken>, closing: GridBarLineKind, before: GridWrittenBar?) = GridWrittenBar(
        opening = opening,
        volta = voltaLabel?.toIntOrNull()?.takeIf { it > 0 },
        voltaLabel = voltaLabel,
        cells = cells,
        closing = closing,
        isCoveredByRepeat = cells.isEmpty() && before.isTwoBarRepeat,
    )

    private val GridToken.isLabel get() = this is GridToken.Text && text != CHORD_POSITION

    private val GridWrittenBar?.isTwoBarRepeat get() = (this?.cells?.singleOrNull() as? GridToken.Repeat)?.text == TWO_BAR_REPEAT

    /** The kind of the bar line [text] writes, its volta number, its `>`, and a strum row's `S` set aside. */
    internal fun kindOf(text: String) = when (text.trimEnd('>', 'S', 's').trimEnd { it.isDigit() }) {
        "||" -> GridBarLineKind.DOUBLE
        "|." -> GridBarLineKind.FINAL
        "|:" -> GridBarLineKind.REPEAT_START
        ":|" -> GridBarLineKind.REPEAT_END
        ":|:" -> GridBarLineKind.REPEAT_BOTH
        else -> GridBarLineKind.SINGLE
    }

    private fun List<GridToken>.labelText() = filterIsInstance<GridToken.Text>().joinToString(" ") { it.text }.takeIf { it.isNotEmpty() }
}
