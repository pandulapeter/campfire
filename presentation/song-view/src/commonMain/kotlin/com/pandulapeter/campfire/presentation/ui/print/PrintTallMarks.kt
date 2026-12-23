/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.drawing.StackedLine
import com.pandulapeter.campfire.presentation.ui.drawing.StrokePiece
import com.pandulapeter.campfire.presentation.ui.drawing.StrokeStack
import com.pandulapeter.campfire.presentation.ui.drawing.heightAbove
import com.pandulapeter.campfire.presentation.ui.drawing.pointsFrom
import com.pandulapeter.campfire.presentation.ui.drawing.sliceOn

/** The [rows] of a [line] of a run of lyrics, none where the options hide it; [marks] says where its words are in them. */
internal class PrintedLine(val line: ChordProLine, val rows: List<Row>, val marks: PrintLyricMarks? = null)

/**
 * The rows of a run of lyrics with the strokes going down over several of its lines ([LyricMark.fall]) on them: each row holds
 * the part level with it, as each line does on screen, so that the page may be cut between any two.
 */
internal fun List<PrintedLine>.rowsWithTallMarks(): List<Row> {
    if (none { it.marks?.tallMarks?.isNotEmpty() == true }) return flatMap { it.rows }
    val rows = map { it.rows.toMutableList() }
    forEachIndexed { first, line ->
        val places = line.marks ?: return@forEachIndexed
        places.tallMarks.forEach { mark ->
            val fall = mark.fall ?: return@forEach
            val below = (first + 1..lastIndex).filter { this[it].line is ChordProLine.Lyrics }.take(fall.lines)
            val last = below.lastOrNull { this[it].marks != null } ?: first
            val lastPlaces = this[last].marks ?: return@forEach
            val start = places.startOf(mark.position)
            val from = if (fall.position == null) places.firstRow else start
            fun add(line: Int, row: Int, piece: StrokePiece) {
                rows[line][row] = rows[line][row].let { it.copy(marks = it.marks + PrintMark(mark, piece, places.fontSize)) }
            }
            if (last == first) {
                add(first, from.row, StrokePiece(row = 0, points = mark.pointsFrom(Offset(start.x, from.baseline), places.fontSize)))
                return@forEach
            }
            // One the options hid the last line of ends on the last row of the line above it.
            val to = fall.position?.takeIf { last == below.last() }?.let(lastPlaces::startOf) ?: lastPlaces.lastRow
            val stacked = (first..last).flatMap { index -> rows[index].indices.map { index to it } }
            val lines = stacked.map { (index, row) -> StackedLine(height = rows[index][row].height, width = 0f) }
            val stack = StrokeStack(lines, firstBaseline = from.baseline + lines.heightAbove(from.row), lastBaseline = to.baseline + lines.heightAbove(stacked.indexOf(last to to.row)))
            stacked.forEachIndexed { index, (line, row) -> add(line, row, mark.sliceOn(stack, index, start = start.x, fontSize = places.fontSize, isRightToLeft = false)) }
        }
    }
    return rows.flatten()
}
