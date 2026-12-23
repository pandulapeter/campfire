/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

/**
 * The rows a run is laid out in at a width, each as tall as [heights] says under the one before it, and the first of the run's
 * lines each shows ([lines]): the run's first for every row where that is not known.
 */
internal class RunRows(heights: List<Float>, private val lines: List<Int> = heights.map { 0 }) {

    /** Where each row starts from the run's top, and last where the run ends. */
    val tops = heights.runningFold(0f, Float::plus)

    /** The rows showing the lines [range]. */
    fun rowsOf(range: IntRange): IntRange {
        val first = lines.indexOfFirst { it >= range.first }.coerceAtLeast(0)
        val next = lines.indexOfFirst { it > range.last }.let { if (it < 0) lines.size else it }
        return first..maxOf(first, next - 1)
    }
}

/**
 * A [piece] of a tab, a grid, or notation as it is laid out in [rows], those of its run, and [before], those of the runs of the
 * pieces before it: which of the rows a stroke is drawn on, told by the height of its middle, so that it is drawn once however
 * the rows are parted among pages and columns. Between two pieces a room of [gap] is counted, whatever stands there, half
 * of it each one's, so that a stroke beside either is told from one on the other.
 */
internal class PlacedRunPiece(private val piece: RunPiece, private val rows: RunRows, before: List<RunRows>, private val gap: Float) {

    /** The rows of the piece among its run's. */
    val shown = rows.rowsOf(piece.lines)

    private val top = rows.tops[shown.first]
    private val bottom = rows.tops[(shown.last + 1).coerceAtMost(rows.tops.lastIndex)]
    private val isFirst = piece.before.isEmpty()

    /** How far under the top a stroke is counted from the top of the rows is, negative below it. */
    val offset = piece.before.zip(before).sumOf { (place, rows) ->
        val range = rows.rowsOf(place.lines)
        (rows.tops[(range.last + 1).coerceAtMost(rows.tops.lastIndex)] - rows.tops[range.first] + gap).toDouble()
    }.toFloat() - top

    /** The row a stroke is drawn on whose middle is [y] from the rows' top, null where it is another piece's. */
    fun rowAt(y: Float): Int? = when {
        shown.first >= rows.tops.lastIndex -> null
        y < top -> shown.first.takeIf { isFirst || y >= top - gap / 2 }
        y >= bottom -> shown.last.takeIf { piece.isLast || y < bottom + gap / 2 }
        else -> shown.last { rows.tops[it] <= y }
    }

    /** The heights from the rows' top a stroke's middle may be at to be drawn on one of the rows [among]. */
    fun reachOf(among: IntRange): ClosedFloatingPointRange<Float> {
        val from = if (among.first > shown.first) rows.tops[among.first] else if (isFirst) Float.NEGATIVE_INFINITY else top - gap / 2
        val to = if (among.last < shown.last) rows.tops[among.last + 1] else if (piece.isLast) Float.POSITIVE_INFINITY else bottom + gap / 2
        return from..to
    }

    companion object {

        /** The room counted between two pieces, in lyrics' font sizes: more than a comment between them takes. */
        const val GAP_IN_EM = 12f
    }
}
