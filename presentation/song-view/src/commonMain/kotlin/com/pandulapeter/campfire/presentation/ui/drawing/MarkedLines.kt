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
import kotlin.math.roundToInt

/** The lines of lyrics on the page being drawn on, by written line; a recalled chorus shows one more than once. */
internal class MarkedLines {

    private val lines = LinkedHashMap<MarkedLine, Int>()

    fun add(writtenLine: Int, line: MarkedLine) {
        lines[line] = writtenLine
    }

    fun remove(line: MarkedLine) {
        lines.remove(line)
    }

    /**
     * The stroke through [points] of [surface] as one of the line its middle is nearest, and that line; null where the page
     * shows none.
     */
    fun markOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color, surface: LayoutCoordinates): Pair<Int, LyricMark>? {
        if (points.isEmpty()) return null
        val middle = boundsOf(points).center
        val (line, writtenLine) = placedOn(surface).minByOrNull { (line, _) -> line.distanceFrom(middle, surface) } ?: return null
        val onLine = points.map { checkNotNull(line.coordinates).localPositionOf(surface, it) }
        val position = line.positionNear(boundsOf(onLine).center) ?: return null
        val anchor = line.anchorOf(position) ?: return null
        val kept = simplifiedStroke(onLine, tolerance = line.fontSize * TOLERANCE_IN_EM)
        return writtenLine to LyricMark(
            tool = tool,
            color = color,
            position = position,
            path = kept.flatMap { listOf(it.x - anchor.x, it.y - anchor.y) }.map { (it / line.fontSize * PATH_UNITS_PER_EM).roundToInt() },
        )
    }

    /** The strokes of [marksOn] each line that pass under [point] of [surface]. */
    fun marksAt(point: Offset, surface: LayoutCoordinates, marksOn: (Int) -> List<LyricMark>): Map<Int, List<LyricMark>> = buildMap {
        placedOn(surface).forEach { (line, writtenLine) ->
            val onLine = checkNotNull(line.coordinates).localPositionOf(surface, point)
            val touched = marksOn(writtenLine).filter { mark ->
                val anchor = line.anchorOf(mark.position) ?: return@filter false
                val reach = line.fontSize * (ERASER_REACH_IN_EM + mark.tool.widthInEm / 2)
                val path = mark.pointsFrom(anchor, line.fontSize)
                if (path.size == 1) (path.first() - onLine).getDistance() <= reach else path.zipWithNext().any { (start, end) -> distanceToSegment(onLine, start, end) <= reach }
            }
            if (touched.isNotEmpty()) put(writtenLine, get(writtenLine).orEmpty() + touched)
        }
    }

    private fun placedOn(surface: LayoutCoordinates) = if (surface.isAttached) lines.entries.filter { it.key.coordinates?.isAttached == true && it.key.bounds != null }.map { it.key to it.value } else emptyList()

    private fun MarkedLine.distanceFrom(point: Offset, surface: LayoutCoordinates): Float {
        val room = checkNotNull(bounds)
        val onLine = checkNotNull(coordinates).localPositionOf(surface, point)
        val nearest = Offset(onLine.x.coerceIn(room.left, room.right), onLine.y.coerceIn(room.top, room.bottom))
        return (onLine - nearest).getDistance()
    }

    private companion object {
        /** Finer than a pen's line is thick, so what is left out is never seen. */
        const val TOLERANCE_IN_EM = 0.03f
        const val ERASER_REACH_IN_EM = 0.4f
    }
}

internal fun boundsOf(points: List<Offset>) = Rect(left = points.minOf { it.x }, top = points.minOf { it.y }, right = points.maxOf { it.x }, bottom = points.maxOf { it.y })
