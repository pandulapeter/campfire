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

/** Where a run in [pieces] is laid out at the width it is given ([layoutAt]), asked by every slot of it that is drawn on. */
internal class RunGeometry(val pieces: List<RunPiece>, val fontSize: Float, private val slotCount: Int, private val layoutAt: (width: Int) -> RunLayout) {

    private var width = -1
    private lateinit var layout: RunLayout

    fun at(width: Int): RunLayout {
        if (width != this.width) {
            layout = layoutAt(width)
            this.width = width
        }
        return layout
    }

    /** The blocks drawn in the slot [slot]: the one, or in the last slot every one left; none where the run has none there. */
    fun blocksIn(slot: Int, width: Int): IntRange {
        val last = at(width).tops.lastIndex - 1
        return if (slot == slotCount - 1) slot..last else slot..minOf(slot, last)
    }
}

/** The slot [slot] of a run as the strokes on the [piece]-th of its pieces see it, in the slot's own coordinates. */
internal class MarkedRun(private val geometry: RunGeometry, private val piece: Int, private val slot: Int) : MarkedPlace {

    override var coordinates: LayoutCoordinates? = null

    override val fontSize get() = geometry.fontSize

    private val width get() = coordinates?.size?.width

    override val bounds: Rect?
        get() {
            val width = width ?: return null
            val layout = geometry.at(width)
            val blocks = layout.blocksOf(piece, geometry.blocksIn(slot, width)) ?: return null
            return Rect(left = 0f, top = layout.tops[blocks.first] - layout.tops[slot], right = width.toFloat(), bottom = layout.tops[blocks.last + 1] - layout.tops[slot])
        }

    override fun piecesOf(mark: LyricMark): List<StrokePiece> {
        val width = width ?: return emptyList()
        val layout = geometry.at(width)
        val blocks = geometry.blocksIn(slot, width)
        return layout.piecesOf(mark, piece, geometry.pieces[piece], fontSize).filter { it.row in blocks }.map { stroke ->
            StrokePiece(row = stroke.row, points = stroke.points.map { it - Offset(0f, layout.tops[slot]) }, left = stroke.left, right = stroke.right)
        }
    }

    override fun markOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color): LyricMark? {
        val width = width ?: return null
        val layout = geometry.at(width)
        val blocks = geometry.blocksIn(slot, width)
        if (blocks.isEmpty()) return null
        return layout.markOf(points.map { it + Offset(0f, layout.tops[slot]) }, piece, geometry.pieces[piece], blocks, fontSize, tool, color)
    }
}
