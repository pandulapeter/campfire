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
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * [points] without those a line between their neighbours passes within [tolerance] of (Ramer, Douglas, and Peucker's), so
 * that a stroke written into a song's file is a few numbers rather than one a frame. The ends are always kept. Walks a stack
 * of its own rather than recursing, since a long scribble would recurse once a point, and goes a stretch of [MAX_STRETCH]
 * points at a time, whose ends are kept too, since one going back and forth is walked whole again for every point it keeps.
 */
internal fun simplifiedStroke(points: List<Offset>, tolerance: Float): List<Offset> {
    if (points.size < 3) return points
    val isKept = BooleanArray(points.size)
    isKept[0] = true
    val ranges = ArrayDeque((0 until points.lastIndex step MAX_STRETCH).map { it to minOf(it + MAX_STRETCH, points.lastIndex) })
    while (ranges.isNotEmpty()) {
        val (first, last) = ranges.removeLast()
        isKept[last] = true
        val furthest = (first + 1 until last).maxByOrNull { distanceToSegment(points[it], points[first], points[last]) } ?: continue
        if (distanceToSegment(points[furthest], points[first], points[last]) <= tolerance) continue
        isKept[furthest] = true
        ranges += first to furthest
        ranges += furthest to last
    }
    return points.filterIndexed { index, _ -> isKept[index] }
}

/**
 * [points], in the hundredths a stroke is written in, as its path: only those that change how it looks, no two the same, and
 * fewer the longer the stroke, since a file's stroke of more than [LyricMark.MAX_POINT_COUNT] is not read.
 */
internal fun strokePathOf(points: List<Offset>): List<Int> {
    var tolerance = TOLERANCE
    var simplified = points
    while (true) {
        // From what the last pass kept, never from all the points again: each pass keeps the ends of its stretches, so only
        // passes over fewer and fewer points come under the limit however long the stroke is.
        simplified = simplifiedStroke(simplified, tolerance)
        val kept = simplified.map { it.x.roundToInt() to it.y.roundToInt() }
        val path = kept.filterIndexed { index, point -> index == 0 || point != kept[index - 1] }
        if (path.size <= LyricMark.MAX_POINT_COUNT) return path.flatMap { (x, y) -> listOf(x, y) }
        tolerance *= 2
    }
}

/**
 * The two ends of the straight stroke that [points], drawn over lyrics of [fontSize] pixels, were meant as; null for a stroke
 * too short to tell, or one that strays from the line between its ends.
 */
internal fun straightened(points: List<Offset>, fontSize: Float): List<Offset>? {
    if (points.size < 2) return null
    val start = points.first()
    val end = points.last()
    val length = (end - start).getDistance()
    if (length < fontSize * MIN_STRAIGHT_LENGTH_IN_EM || points.any { distanceToSegment(it, start, end) > length * MAX_STRAYING_PART }) return null
    return listOf(start, levelled(start, end))
}

/** [end], or the place beside it that makes the line from [start] exactly horizontal or vertical where it nearly is. */
internal fun levelled(start: Offset, end: Offset): Offset {
    val width = abs(end.x - start.x)
    val height = abs(end.y - start.y)
    return when {
        height <= width * MAX_LEVELLED_SLOPE -> Offset(end.x, start.y)
        width <= height * MAX_LEVELLED_SLOPE -> Offset(start.x, end.y)
        else -> end
    }
}

/** How far [point] is from the nearest place of the line from [start] to [end]. */
internal fun distanceToSegment(point: Offset, start: Offset, end: Offset): Float {
    val direction = end - start
    val length = direction.getDistanceSquared()
    if (length == 0f) return (point - start).getDistance()
    val along = (((point.x - start.x) * direction.x + (point.y - start.y) * direction.y) / length).coerceIn(0f, 1f)
    return (point - start - direction * along).getDistance()
}

/** Finer than a pen's line is thick, so what is left out is never seen. */
private const val TOLERANCE = 3f

private const val MIN_STRAIGHT_LENGTH_IN_EM = 1f

/** How far from the line between its ends, as a part of that line's length, a stroke meant as straight goes. */
private const val MAX_STRAYING_PART = 0.15f

/** The tangent of 5 degrees. */
private const val MAX_LEVELLED_SLOPE = 0.08748866f

/** Two seconds or more of drawing: long enough that the ends it keeps are few, and short enough to be walked once a point. */
private const val MAX_STRETCH = 256
