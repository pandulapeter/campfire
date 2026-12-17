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
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens

/**
 * A grid's chord lane, read from a ChordPro text and edited in it: the written bars of one `{start_of_grid}`, never the
 * bars as heard, each edit writing standard grid syntax into the lines that hold the bar and keeping every other line,
 * and every other character of the lines it touches, as written; a bar added or removed breaks the lines from its own to
 * its run's end as every grid's are broken ([ChordProGridRowBreaks]), every line above kept. A grid is named by its environment, as
 * [PlayableGrid.environment] and [com.pandulapeter.campfire.chordpro.model.ChordProLine.Grid.environment] number it, and
 * a bar by its line and its index there, as [barsOf] gives them; an edit naming no such bar gives the text back.
 *
 * Each edit is read back by [ChordProGridBars] and [ChordProGridPlayback] as given, and making it again changes nothing.
 * Chord names are written with their whitespace, `|`, and `~` taken out; one that would read as a sign (`.`, `%`, `/`)
 * holds the chord before.
 */
public object ChordProGridWriter {

    private const val HOLD = "."
    private const val ONE_BAR_REPEAT = "%"
    private val signs = setOf(".", "%", "%%", "/")

    /** The written bars of the chord lines of grid [environment] of [text], in order; empty where the text has no such grid. */
    public fun barsOf(text: String, environment: Int): List<GridLaneBar> = barsOf(GridEdit(text, environment))

    /** The written bars of the chord lines of the grid [edit] reads, as [barsOf] gives them. */
    internal fun barsOf(edit: GridEdit): List<GridLaneBar> {
        val written = edit.written
        return written.flatMapIndexed { line, writtenLine ->
            if (writtenLine.isStrumRow) emptyList() else writtenLine.bars.mapIndexed { bar, writtenBar -> GridLaneBar(line, bar, cellsOf(writtenBar), writtenBar) }
        }
    }

    /**
     * [text] with the bar at [line] and [bar] holding [cells] ([GridLaneBar.cells]); unchanged where it already reads so.
     * Its bar lines, a volta, and a repeat around it stay. Where a strum row plays the bar, the cells are written spread
     * over as many cells as its strum bar has, where they divide it (`C G` over four strokes is `C . G .`), so that every
     * stroke keeps its place; it sounds the same. The bar a `%%` covers, written over, makes the sign a `%`.
     */
    public fun withBar(text: String, environment: Int, line: Int, bar: Int, cells: List<List<String>>): String {
        val edit = GridEdit(text, environment)
        if (!edit.isChordLine(line) || bar !in edit.written[line].bars.indices) return text
        val wanted = normalized(cells)
        if (cellsOf(edit.written[line].bars[bar]) == wanted) return text
        edit.uncover(line, bar)
        val lineText = edit.textOf(line) ?: return text
        val span = lineText.bars[bar]
        val spread = spread(wanted, edit.strumCellsOf(line, bar))
        val isOpenEnded = span.opening == null || span.closing == null
        val words = spread.mapIndexed { index, cell ->
            // A cell that already says this keeps its spelling: a `/` stays a `/`.
            val old = span.cells.elementAtOrNull(index)?.takeIf { spread.size == span.cells.count() }?.let(lineText.tokens::get)
            if (old != null && old !is GridToken.Repeat && cellOf(old) == cell) lineText.words[span.cells.first + index].value else wordOf(cell)
        }.ifEmpty { if (isOpenEnded) listOf(HOLD) else emptyList() }
        edit.write(line, lineText.withCells(bar, words, closesOpenEnds = isOpenEnded && !words.all(ChordProTokens::isMarginCell)))
        return edit.applied()
    }

    /**
     * [text] with a bar of [cells] added before the bar at [line] and [bar], taking its place and its opening bar line, or
     * at the end of the line where [bar] is the line's number of bars, inside its closing bar line (`| C :|` gains a bar
     * inside the repeat). A strum row playing the line gains a copy of the strum bar the new bar stands beside, the cells
     * spread over it as [withBar] spreads them. The lines from its own to its run's end are broken again
     * ([ChordProGridRowBreaks]).
     */
    public fun withBarAdded(text: String, environment: Int, line: Int, bar: Int, cells: List<List<String>>): String {
        val edit = GridEdit(text, environment)
        if (!edit.isChordLine(line) || bar !in 0..edit.written[line].bars.size) return text
        if (bar < edit.written[line].bars.size) edit.uncover(line, bar)
        val lineText = edit.textOf(line) ?: return text
        val strumRow = edit.strumRowUnder(line)?.let { strumLine -> edit.textOf(strumLine)?.takeIf { it.isBarredStrumRow }?.let { strumLine to it } }
        val strumBar = strumRow?.second?.bars?.getOrNull(bar.coerceAtMost(lineText.bars.lastIndex))
        val spread = spread(normalized(cells), strumBar?.cells?.count())
        val isOpenEnded = if (bar < lineText.bars.size) lineText.bars[bar].opening == null else lineText.bars.last().closing == null
        val words = spread.map(::wordOf).ifEmpty { if (isOpenEnded) listOf(HOLD) else emptyList() }
        val closesOpenEnds = isOpenEnded && !words.all(ChordProTokens::isMarginCell)
        edit.write(line, lineText.editedTo(lineText.bars.size + 1) { it.withBarAdded(bar, words, closesOpenEnds) })
        if (strumRow != null && strumBar != null && bar <= strumRow.second.bars.size) {
            val strokes = strumBar.cells.map { strumRow.second.words[it].value }
            edit.write(strumRow.first, strumRow.second.withBarAdded(bar, strokes, closesOpenEnds = false))
        }
        return ChordProGridRowBreaks.withRunReflowed(edit.applied(), environment, line)
    }

    /**
     * [text] without the bar at [line] and [bar] ([GridLineText.withBarRemoved] says which bar line stays), and without
     * its strum bar; a line left with no bar goes, with the strum row under it. The grid's last bar is never removed,
     * since a grid with no line would be no grid and would renumber the ones after it. The lines from its own to its run's
     * end are broken again ([ChordProGridRowBreaks]).
     */
    public fun withBarRemoved(text: String, environment: Int, line: Int, bar: Int): String {
        val edit = GridEdit(text, environment)
        if (!edit.isChordLine(line) || bar !in edit.written[line].bars.indices || edit.chordBarCount <= 1) return text
        edit.uncover(line, bar)
        val lineText = edit.textOf(line) ?: return text
        val removed = lineText.editedTo(lineText.bars.size - 1) { it.withBarRemoved(bar) }
        edit.write(line, removed)
        edit.strumRowUnder(line)?.let { strumLine ->
            val strumText = edit.textOf(strumLine) ?: return@let
            when {
                removed == null -> edit.write(strumLine, null)
                strumText.isBarredStrumRow && bar in strumText.bars.indices -> edit.write(strumLine, strumText.withBarRemoved(bar))
            }
        }
        return ChordProGridRowBreaks.withRunReflowed(edit.applied(), environment, line)
    }

    /** Where the bar at [line] and [bar] is the one a `%%` covers, the sign made a `%`, so that the bar is its own. */
    private fun GridEdit.uncover(line: Int, bar: Int) {
        if (!written[line].bars[bar].isCoveredByRepeat) return
        val (signLine, signBar) = barBefore(line, bar) ?: return
        val signText = textOf(signLine) ?: return
        write(signLine, signText.withCells(signBar, listOf(ONE_BAR_REPEAT), closesOpenEnds = false))
    }

    /** How many cells the strum bar playing the bar at [line] and [bar] has, or null where no strum row with bar lines does. */
    private fun GridEdit.strumCellsOf(line: Int, bar: Int) = strumRowUnder(line)
        ?.let(::textOf)?.takeIf { it.isBarredStrumRow }?.bars?.getOrNull(bar)?.cells?.count()

    private fun cellsOf(bar: GridWrittenBar) = if (bar.repeatedBars > 0) emptyList() else bar.cells.map(::cellOf)

    private fun cellOf(token: GridToken) = (token as? GridToken.Chord)?.name?.let(ChordProTokens::cellChords).orEmpty()

    private fun normalized(cells: List<List<String>>) = cells.map { cell ->
        cell.map { name -> name.filterNot { it.isWhitespace() || it == '|' || it == '~' } }.filter { it.isNotEmpty() && it !in signs }
    }

    /** How a cell of [cells] is written: its chords joined by `~`, or `.` holding the chord before. */
    internal fun wordOf(cell: List<String>) = if (cell.isEmpty()) HOLD else cell.joinToString(ChordProTokens.GRID_CELL_CHORD_SEPARATOR)

    /**
     * [cells] written over [target] cells where they divide it, each cell's chords sharing its new cells evenly; as they
     * are where they do not, or where a cell's chords cannot share them evenly.
     */
    private fun spread(cells: List<List<String>>, target: Int?): List<List<String>> {
        if (target == null || cells.isEmpty() || target <= cells.size || target % cells.size != 0) return cells
        val factor = target / cells.size
        if (cells.any { it.isNotEmpty() && factor % it.size != 0 }) return cells
        return cells.flatMap { cell ->
            if (cell.isEmpty()) List(factor) { emptyList() } else cell.flatMap { chord -> listOf(listOf(chord)) + List(factor / cell.size - 1) { emptyList() } }
        }
    }
}
