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
import com.pandulapeter.campfire.presentation.ui.drawing.PlacedRunPiece
import com.pandulapeter.campfire.presentation.ui.drawing.RunPiece
import com.pandulapeter.campfire.presentation.ui.drawing.RunRows
import com.pandulapeter.campfire.presentation.ui.drawing.StrokePiece
import com.pandulapeter.campfire.presentation.ui.drawing.middleIn
import com.pandulapeter.campfire.presentation.ui.drawing.pointsFrom
import com.pandulapeter.campfire.presentation.ui.drawing.runPieces
import com.pandulapeter.campfire.presentation.ui.songLayout.foldableKind

/**
 * The strokes drawn on the tabs, grids, and notation of a section, set on their printed rows as on screen: every run of the
 * section's [lines] (`groupIntoRuns`) that is one is handed its rows by [marked], in order, one that prints none too. The strokes
 * are in lyrics of [fontSize], counted from [startX], the side of the line the song is read from.
 */
internal class PrintRunMarks(lines: List<List<ChordProLine>>, private val fontSize: Float, private val startX: Float) {

    private val places = lines.mapNotNull { run -> run.first().foldableKind()?.let { RunPiece.Place(run, it, tune = null) } }
    private val pieces = places.runPieces()
    private val printed = mutableListOf<RunRows>()

    fun marked(rows: List<Row>): List<Row> {
        val index = printed.size
        val runRows = RunRows(heights = rows.map { it.height }, lines = rows.map { it.line })
        printed += runRows
        if (rows.isEmpty()) return rows
        val marked = rows.toMutableList()
        pieces[index].filter { it.marks.isNotEmpty() }.forEach { piece ->
            val before = piece.before.map { place -> printed[places.indexOfFirst { it.run === place.run }] }
            val placed = PlacedRunPiece(piece, runRows, before, gap = fontSize * PlacedRunPiece.GAP_IN_EM)
            piece.marks.forEach { mark ->
                val at = placed.rowAt(mark.middleIn(fontSize) - placed.offset) ?: return@forEach
                // The gap between two systems is a row of its own, left out where a column ends.
                val row = if (at > 0 && rows[at].isGap) at - 1 else at
                val stroke = StrokePiece(row, mark.pointsFrom(Offset(startX, -placed.offset - runRows.tops[row]), fontSize))
                marked[row] = marked[row].let { it.copy(marks = it.marks + PrintMark(mark.tool, mark.color, stroke.points, fontSize, stroke.left, stroke.right)) }
            }
        }
        return marked
    }

    private val Row.isGap get() = parts.isEmpty() && notations.isEmpty()
}
