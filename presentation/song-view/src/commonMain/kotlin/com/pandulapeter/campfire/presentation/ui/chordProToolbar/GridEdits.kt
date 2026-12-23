/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProGridRows
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks

/** An edit of a grid: [text] in place of [start] to [end], the caret then at [caret]. */
internal data class GridEdit(val start: Int, val end: Int, val text: String, val caret: Int)

/**
 * An empty strum row for the caret at [caret], its bar left open and the caret then in it: in a grid the row alone,
 * anywhere else in a grid of its own. It takes the place of an empty line, goes above a line (and its strokes) the caret is at the start of,
 * and below any other.
 */
internal fun strumPatternEdit(text: String, caret: Int): GridEdit {
    val offset = ChordProLyricMarks.ownLineOffset(text, caret)
    val isLineStart = offset == 0 || text[offset - 1] == '\n'
    val lineEnd = text.indexOf('\n', offset).takeIf { it >= 0 } ?: text.length
    // Asked of the line the row is about to be, since the one the caret is on may itself open or close the grid.
    val isInGrid = if (isLineStart) {
        ChordProGridRows.kindAt(text.replaceRange(offset, offset, "\n"), offset) != null
    } else {
        ChordProGridRows.kindAt(text.replaceRange(lineEnd, lineEnd, "\n"), lineEnd + 1) != null
    }
    val opening = if (isInGrid) STRUM_ROW_START else "{start_of_grid}\n$STRUM_ROW_START"
    val closing = if (isInGrid) "" else "\n{end_of_grid}"
    return when {
        isLineStart && lineEnd == offset -> GridEdit(offset, offset, opening + closing, offset + opening.length)
        isLineStart -> GridEdit(offset, offset, "$opening$closing\n", offset + opening.length)
        else -> GridEdit(lineEnd, lineEnd, "\n$opening$closing", lineEnd + 1 + opening.length)
    }
}

/**
 * [cell] in place of [start] to [end] of a grid's row, as a word of its own with the caret ready for the next one. After a
 * `~` it joins the cell before the caret, which is how two strokes share a beat.
 */
internal fun gridCellEdit(text: String, start: Int, end: Int, cell: String): GridEdit {
    val before = text.getOrNull(start - 1)
    val separator = if (before == null || before.isWhitespace() || before == '~') "" else " "
    val replacedEnd = if (text.getOrNull(end) == ' ') end + 1 else end
    val written = "$separator$cell "
    return GridEdit(start, replacedEnd, written, start + written.length)
}

internal fun TextFieldState.insertStrumPattern() {
    write(strumPatternEdit(text.toString(), selection.max))
    println("Editor: strum pattern added")
}

internal fun TextFieldState.insertGridCell(cell: String) = write(gridCellEdit(text.toString(), selection.min, selection.max, cell))

private fun TextFieldState.write(gridEdit: GridEdit) = edit {
    replace(gridEdit.start, gridEdit.end, gridEdit.text)
    selection = TextRange(gridEdit.caret)
}

private const val STRUM_ROW_START = "|S "
