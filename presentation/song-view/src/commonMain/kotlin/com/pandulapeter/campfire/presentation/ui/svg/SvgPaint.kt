/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.svg

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.pandulapeter.campfire.chordpro.svg.SvgInk

/** An `SvgPicture` ready to draw ([drawSvg]), [width] by [height] of its own units large, made by [SvgPainter]. */
internal class SvgPaint(val width: Float, val height: Float, val marks: List<Mark>) {

    /** One thing drawn, in units of its own that [placement] places in the picture. */
    sealed interface Mark {
        val placement: Matrix
    }

    class Shape(override val placement: Matrix, val path: Path, val fill: SvgInk?, val line: Stroke?, val lineInk: SvgInk?) : Mark

    class Words(override val placement: Matrix, val runs: List<Run>) : Mark

    /** Words laid out [scale] times smaller than they are drawn, their baseline starting at [start]. */
    class Run(val layout: TextLayoutResult, val scale: Float, val start: Offset, val ink: SvgInk)
}

/**
 * Draws [paint] into the box [size] large at [topLeft], and nothing past its edges, each color of it as [colorOf] has it
 * (null being that of the text the picture stands in). Each outline is stroked in its own units and then placed, as a
 * transform that is not even also bends its line's width.
 */
internal fun DrawScope.drawSvg(paint: SvgPaint, topLeft: Offset, size: Size, colorOf: (color: Int?) -> Color) {
    if (paint.width <= 0f || paint.height <= 0f || size.isEmpty()) return
    fun colorOf(ink: SvgInk) = colorOf(ink.color).let { it.copy(alpha = it.alpha * ink.opacity) }
    withTransform({
        translate(topLeft.x, topLeft.y)
        clipRect(0f, 0f, size.width, size.height)
        scale(size.width / paint.width, size.height / paint.height, pivot = Offset.Zero)
    }) {
        paint.marks.forEach { mark ->
            withTransform({ transform(mark.placement) }) {
                when (mark) {
                    is SvgPaint.Shape -> {
                        mark.fill?.let { drawPath(mark.path, colorOf(it)) }
                        if (mark.line != null && mark.lineInk != null) drawPath(mark.path, colorOf(mark.lineInk), style = mark.line)
                    }
                    is SvgPaint.Words -> mark.runs.forEach { run ->
                        withTransform({
                            translate(run.start.x, run.start.y)
                            scale(run.scale, run.scale, pivot = Offset.Zero)
                        }) {
                            drawText(run.layout, color = colorOf(run.ink), topLeft = Offset(0f, -run.layout.firstBaseline))
                        }
                    }
                }
            }
        }
    }
}

/** An SVG color as a [Color], [text] where it is none. */
internal fun svgColorOf(color: Int?, text: Color) = if (color == null) text else Color(0xFF000000.toInt() or color)
