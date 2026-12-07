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

    private fun List<GridToken>.toLine(): GridWrittenLine {
        val isLabel = { token: GridToken -> token is GridToken.Text && token.text != CHORD_POSITION }
        val firstCell = indexOfFirst { !isLabel(it) }.let { if (it < 0) size else it }
        val lastCell = indexOfLast { !isLabel(it) }
        val bars = mutableListOf<GridWrittenBar>()
        var opening = GridBarLineKind.SINGLE
        var voltaLabel: String? = null
        var cells = mutableListOf<GridToken>()
        var isOpen = false
        for (index in firstCell..lastCell) {
            val token = this[index]
            if (token is GridToken.Bar) {
                val kind = kindOf(token.text)
                if (isOpen) bars += bar(opening, voltaLabel, cells, closing = kind, before = bars.lastOrNull())
                opening = kind
                voltaLabel = token.text.filter { it.isDigit() }.takeIf { it.isNotEmpty() }
                cells = mutableListOf()
                isOpen = true
            } else {
                cells += token
                isOpen = true
            }
        }
        // A line's last bar line opens no bar: only cells written after it (a line without its closing bar line) make one.
        if (cells.isNotEmpty()) bars += bar(opening, voltaLabel, cells, closing = GridBarLineKind.SINGLE, before = bars.lastOrNull())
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

    private val GridWrittenBar?.isTwoBarRepeat get() = (this?.cells?.singleOrNull() as? GridToken.Repeat)?.text == TWO_BAR_REPEAT

    /** The kind of the bar line [text] writes, its volta number, its `>`, and a strum row's `S` set aside. */
    private fun kindOf(text: String) = when (text.trimEnd('>', 'S', 's').trimEnd { it.isDigit() }) {
        "||" -> GridBarLineKind.DOUBLE
        "|." -> GridBarLineKind.FINAL
        "|:" -> GridBarLineKind.REPEAT_START
        ":|" -> GridBarLineKind.REPEAT_END
        ":|:" -> GridBarLineKind.REPEAT_BOTH
        else -> GridBarLineKind.SINGLE
    }

    private fun List<GridToken>.labelText() = filterIsInstance<GridToken.Text>().joinToString(" ") { it.text }.takeIf { it.isNotEmpty() }
}
