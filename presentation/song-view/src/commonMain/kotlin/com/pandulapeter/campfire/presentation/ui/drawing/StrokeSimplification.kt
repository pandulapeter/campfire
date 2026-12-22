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

/**
 * [points] without those a line between their neighbours passes within [tolerance] of (Ramer, Douglas, and Peucker's), so
 * that a stroke written into a song's file is a few numbers rather than one a frame. The ends are always kept. Walks a stack
 * of its own rather than recursing, since a long scribble would recurse once a point.
 */
internal fun simplifiedStroke(points: List<Offset>, tolerance: Float): List<Offset> {
    if (points.size < 3) return points
    val isKept = BooleanArray(points.size)
    isKept[0] = true
    isKept[points.lastIndex] = true
    val ranges = ArrayDeque(listOf(0 to points.lastIndex))
    while (ranges.isNotEmpty()) {
        val (first, last) = ranges.removeLast()
        val furthest = (first + 1 until last).maxByOrNull { distanceToSegment(points[it], points[first], points[last]) } ?: continue
        if (distanceToSegment(points[furthest], points[first], points[last]) <= tolerance) continue
        isKept[furthest] = true
        ranges += first to furthest
        ranges += furthest to last
    }
    return points.filterIndexed { index, _ -> isKept[index] }
}

/** How far [point] is from the nearest place of the line from [start] to [end]. */
internal fun distanceToSegment(point: Offset, start: Offset, end: Offset): Float {
    val direction = end - start
    val length = direction.getDistanceSquared()
    if (length == 0f) return (point - start).getDistance()
    val along = (((point.x - start.x) * direction.x + (point.y - start.y) * direction.y) / length).coerceIn(0f, 1f)
    return (point - start - direction * along).getDistance()
}
