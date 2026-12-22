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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.components.legibleOn

/** The points of the stroke where its character starts at [anchor], in lyrics of [fontSize] pixels. */
internal fun LyricMark.pointsFrom(anchor: Offset, fontSize: Float): List<Offset> =
    path.chunked(2) { (x, y) -> anchor + Offset(x.toFloat(), y.toFloat()) * (fontSize / PATH_UNITS_PER_EM) }

/** Draws [piece] of a stroke, a piece cut off at the edge of its row where the words go on in the next one. */
internal fun DrawScope.drawStrokePiece(piece: StrokePiece, tool: LyricMark.Tool, color: Color, fontSize: Float) {
    if (piece.left.isInfinite() && piece.right.isInfinite()) {
        drawStroke(piece.points, tool, color, fontSize)
    } else {
        // Far enough past the row for every stroke, and still a number a clip can hold.
        val room = fontSize * PATH_UNITS_PER_EM
        clipRect(left = maxOf(piece.left, -room), top = -room, right = minOf(piece.right, size.width + room), bottom = size.height + room) {
            drawStroke(piece.points, tool, color, fontSize)
        }
    }
}

/** Draws a stroke of [tool] through [points], smoothed, as thick as suits lyrics of [fontSize] pixels. */
internal fun DrawScope.drawStroke(points: List<Offset>, tool: LyricMark.Tool, color: Color, fontSize: Float) {
    if (points.isEmpty()) return
    val width = fontSize * tool.widthInEm
    if (points.size == 1) {
        // A pen's dot is wider than its line: a press meant as one, or made by accident, has to be seen.
        drawCircle(color = color, radius = if (tool == LyricMark.Tool.PEN) width else width / 2, center = points.first())
        return
    }
    drawPath(path = smoothPathOf(points), color = color, style = Stroke(width = width, cap = tool.cap, join = StrokeJoin.Round))
}

/** A curve bending at each of [points] but the ends, through the middles between them, so a few points still look drawn by hand. */
private fun smoothPathOf(points: List<Offset>) = Path().apply {
    moveTo(points.first().x, points.first().y)
    for (index in 1 until points.lastIndex) {
        val point = points[index]
        val middle = (point + points[index + 1]) / 2f
        quadraticTo(point.x, point.y, middle.x, middle.y)
    }
    lineTo(points.last().x, points.last().y)
}

/** The colour a stroke of [tool] is drawn in on [background]: a pen's reads on it, a highlighter's lets the words through. */
fun LyricMark.Color.on(background: Color, tool: LyricMark.Tool): Color {
    val hue = when (this) {
        LyricMark.Color.RED -> Color(0xFFE53935)
        LyricMark.Color.YELLOW -> Color(0xFFFFC107)
        LyricMark.Color.GREEN -> Color(0xFF43A047)
        LyricMark.Color.BLUE -> Color(0xFF1E88E5)
    }
    return if (tool == LyricMark.Tool.HIGHLIGHTER) hue.copy(alpha = HIGHLIGHTER_ALPHA) else legibleOn(background, hue, minimumContrast = PEN_CONTRAST)
}

internal val LyricMark.Tool.widthInEm
    get() = when (this) {
        LyricMark.Tool.PEN -> 0.12f
        LyricMark.Tool.HIGHLIGHTER -> 1.1f
    }

private val LyricMark.Tool.cap get() = if (this == LyricMark.Tool.HIGHLIGHTER) StrokeCap.Butt else StrokeCap.Round

internal const val PATH_UNITS_PER_EM = 100f
private const val HIGHLIGHTER_ALPHA = 0.35f

/** What WCAG asks of a drawing, less than of words. */
private const val PEN_CONTRAST = 3f
