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
import androidx.compose.ui.unit.toSize
import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * What is on the page being drawn on that strokes hang from, by the written line they stand above; a recalled chorus shows it
 * more than once.
 */
internal class MarkedLines {

    private val lines = LinkedHashMap<MarkedPlace, Int>()

    fun add(writtenLine: Int, line: MarkedPlace) {
        lines[line] = writtenLine
    }

    fun remove(line: MarkedPlace) {
        lines.remove(line)
    }

    /**
     * The stroke through [points] of [surface] as one of what its middle is nearest, and the written line it stands above; null
     * where the page shows nothing to hang it from.
     */
    fun markOf(points: List<Offset>, tool: LyricMark.Tool, color: LyricMark.Color, surface: LayoutCoordinates): Pair<Int, LyricMark>? {
        if (points.isEmpty()) return null
        val middle = boundsOf(points).center
        val (line, writtenLine) = shownOn(surface).minByOrNull { (line, _) -> line.distanceFrom(middle, surface) } ?: return null
        val onLine = points.map { checkNotNull(line.coordinates).localPositionOf(surface, it) }
        return (line as? MarkedLine)?.tallMarkOf(onLine, tool, color) ?: line.markOf(onLine, tool, color)?.let { writtenLine to it }
    }

    /** The strokes of [marksOn] each line that pass under [point] of [surface]. */
    fun marksAt(point: Offset, surface: LayoutCoordinates, marksOn: (Int) -> List<LyricMark>): Map<Int, List<LyricMark>> = buildMap {
        placedOn(surface).forEach { (line, writtenLine) ->
            val marks = marksOn(writtenLine)
            if (marks.isEmpty() && !line.isCrossed) return@forEach
            val onLine = checkNotNull(line.coordinates).localPositionOf(surface, point)
            val reachOf = { mark: LyricMark -> line.fontSize * (ERASER_REACH_IN_EM + mark.tool.widthInEm / 2) }
            line.strokesNear(onLine.y, marks, writtenLine, reachOf).forEach { stroke ->
                val reach = reachOf(stroke.mark)
                val isTouched = stroke.pieces.any { piece ->
                    onLine.x in piece.left - reach..piece.right + reach && onLine.y in piece.top - reach..piece.bottom + reach &&
                        if (piece.points.size == 1) {
                            (piece.points.first() - onLine).getDistance() <= reach
                        } else {
                            piece.points.zipWithNext().any { (start, end) -> distanceToSegment(onLine, start, end) <= reach }
                        }
                }
                if (isTouched && stroke.writtenLine != null) put(stroke.writtenLine, get(stroke.writtenLine).orEmpty() + stroke.mark)
            }
        }
    }

    /** How far apart an eraser's path is looked at: closer than it reaches either way. */
    val eraserStep get() = (lines.keys.firstOrNull { it.bounds != null }?.fontSize ?: Float.MAX_VALUE) * ERASER_REACH_IN_EM

    private fun placedOn(surface: LayoutCoordinates) = if (surface.isAttached) lines.entries.filter { it.key.coordinates?.isAttached == true && it.key.bounds != null }.map { it.key to it.value } else emptyList()

    /**
     * The lines seen through [surface]: the pages beside the one on screen are laid out too, and a stroke hanging from a line
     * of theirs would be on their page rather than on the one it was drawn on.
     */
    private fun shownOn(surface: LayoutCoordinates) = placedOn(surface).filter { (line, _) ->
        surface.localBoundingBoxOf(checkNotNull(line.coordinates), clipBounds = false).overlaps(Rect(Offset.Zero, surface.size.toSize()))
    }

    private fun MarkedPlace.distanceFrom(point: Offset, surface: LayoutCoordinates): Float {
        val room = checkNotNull(bounds)
        val onLine = checkNotNull(coordinates).localPositionOf(surface, point)
        val nearest = Offset(onLine.x.coerceIn(room.left, room.right), onLine.y.coerceIn(room.top, room.bottom))
        return (onLine - nearest).getDistance()
    }

    private companion object {
        const val ERASER_REACH_IN_EM = 0.4f
    }
}

internal fun boundsOf(points: List<Offset>) = Rect(left = points.minOf { it.x }, top = points.minOf { it.y }, right = points.maxOf { it.x }, bottom = points.maxOf { it.y })
