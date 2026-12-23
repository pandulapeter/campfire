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
import com.pandulapeter.campfire.presentation.ui.drawing.RunPiece
import com.pandulapeter.campfire.presentation.ui.drawing.StrokePiece
import com.pandulapeter.campfire.presentation.ui.drawing.runPieces
import com.pandulapeter.campfire.presentation.ui.songLayout.foldableKind

/**
 * The strokes drawn on the tabs, grids, and notation of a section, set on their printed rows as on screen: every run of the
 * section's [lines] (`groupIntoRuns`) that is one is handed its rows by [marked], in order, one that prints none too. The strokes
 * are in lyrics of [fontSize], hanging from where [layouts] has their notes and bars.
 */
internal class PrintRunMarks(lines: List<List<ChordProLine>>, private val fontSize: Float, private val layouts: PrintRunLayouts) {

    private val places = lines.mapNotNull { run -> run.first().foldableKind()?.let { RunPiece.Place(run, it, tune = null) } }
    private val pieces = places.runPieces()
    private var next = 0

    fun marked(rows: List<Row>): List<Row> {
        val index = next++
        if (rows.isEmpty() || pieces[index].all { it.marks.isEmpty() }) return rows
        val layout = layouts.of(places[index], pieces[index].map { it.lines }, rows)
        val marked = rows.toMutableList()
        pieces[index].forEachIndexed { number, piece ->
            piece.marks.forEach { mark ->
                layout.piecesOf(mark, number, piece, fontSize).forEach { stroke ->
                    val points = stroke.points.map { it - Offset(0f, layout.tops[stroke.row]) }
                    marked[stroke.row] = marked[stroke.row].let { it.copy(marks = it.marks + PrintMark(mark, StrokePiece(stroke.row, points, stroke.left, stroke.right), fontSize)) }
                }
            }
        }
        return marked
    }
}
