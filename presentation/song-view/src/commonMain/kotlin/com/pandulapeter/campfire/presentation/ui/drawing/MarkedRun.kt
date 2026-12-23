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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import com.pandulapeter.campfire.chordpro.model.LyricMark

/** Where the pieces and rows of a run are at the width it is given, asked by every part of the run that is drawn on. */
internal class RunGeometry(
    val pieces: List<RunPiece>,
    val fontSize: Float,
    private val slotCount: Int,
    private val whole: RunPiece.Place,
    private val rowsOf: (RunPiece.Place, width: Int) -> RunRows,
) {
    private var width = -1
    private lateinit var placed: Pair<RunRows, List<PlacedRunPiece>>

    private fun at(width: Int): Pair<RunRows, List<PlacedRunPiece>> {
        if (width != this.width) {
            val rows = rowsOf(whole, width)
            placed = rows to pieces.map { piece -> PlacedRunPiece(piece, rows, piece.before.map { rowsOf(it, width) }, gap = fontSize * PlacedRunPiece.GAP_IN_EM) }
            this.width = width
        }
        return placed
    }

    fun rowsAt(width: Int) = at(width).first

    fun pieceAt(index: Int, width: Int) = at(width).second[index]

    /** The rows drawn in the slot [slot]: the one, or in the last slot every one left; none where the run has none there. */
    fun rowsIn(slot: Int, width: Int): IntRange {
        val last = rowsAt(width).tops.lastIndex - 1
        return if (slot == slotCount - 1) slot..last else slot..minOf(slot, last)
    }
}

/**
 * The slot [slot] of a run as the strokes on the [piece]-th of its pieces see it, in the slot's own coordinates: from its left
 * edge, or in a right-to-left song ([isAtEnd]) its right one, where the music stands.
 */
internal class MarkedRun(private val geometry: RunGeometry, private val piece: Int, private val slot: Int, private val isAtEnd: Boolean) : MarkedPlace {

    override var coordinates: LayoutCoordinates? = null

    override val fontSize get() = geometry.fontSize

    private val width get() = coordinates?.size?.width

    /** The rows of the piece in the slot, null where there are none. */
    private fun rowsAt(width: Int): IntRange? {
        val shown = geometry.pieceAt(piece, width).shown
        val inSlot = geometry.rowsIn(slot, width)
        return (maxOf(shown.first, inSlot.first)..minOf(shown.last, inSlot.last)).takeIf { !it.isEmpty() }
    }

    override val bounds: Rect?
        get() {
            val width = width ?: return null
            val rows = rowsAt(width) ?: return null
            val tops = geometry.rowsAt(width).tops
            return Rect(left = 0f, top = tops[rows.first] - tops[slot], right = width.toFloat(), bottom = tops[rows.last + 1] - tops[slot])
        }

    override fun piecesOf(mark: LyricMark): List<StrokePiece> {
        val width = width ?: return emptyList()
        val rows = rowsAt(width) ?: return emptyList()
        val placed = geometry.pieceAt(piece, width)
        val row = placed.rowAt(mark.middleIn(fontSize) - placed.offset)
        return if (row == null || row !in rows) emptyList() else listOf(StrokePiece(row, mark.pointsFrom(anchorAt(width, placed), fontSize)))
    }

    /** Moved, where its middle is past the rows of the slot into others, just far enough to stay the slot's. */
    override fun markOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color): LyricMark? {
        val width = width ?: return null
        val rows = rowsAt(width) ?: return null
        val placed = geometry.pieceAt(piece, width)
        val slotTop = geometry.rowsAt(width).tops[slot]
        val reach = placed.reachOf(rows)
        val middle = boundsOf(points).center.y + slotTop
        val margin = fontSize * MARGIN_IN_EM
        val moved = Offset(0f, middle.coerceAtLeast(reach.start + margin).coerceAtMost(reach.endInclusive - margin) - middle)
        val anchor = anchorAt(width, placed)
        return LyricMark(tool = tool, color = color, position = null, path = strokePathOf(points.map { (it + moved - anchor) / fontSize * PATH_UNITS_PER_EM }))
    }

    private fun anchorAt(width: Int, placed: PlacedRunPiece) = Offset(x = if (isAtEnd) width.toFloat() else 0f, y = -placed.offset - geometry.rowsAt(width).tops[slot])

    private companion object {
        /** What a stroke's middle may move by as its points are rounded and thinned. */
        const val MARGIN_IN_EM = 0.05f
    }
}

/** The height of its middle under where it is counted from, in lyrics of [fontSize]. */
internal fun LyricMark.middleIn(fontSize: Float) = boundsOf(pointsFrom(Offset.Zero, fontSize)).center.y
