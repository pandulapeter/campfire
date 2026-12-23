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
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.svg.SvgAnchor
import com.pandulapeter.campfire.chordpro.svg.SvgMark
import com.pandulapeter.campfire.chordpro.svg.SvgPicture
import com.pandulapeter.campfire.chordpro.svg.SvgStroke
import com.pandulapeter.campfire.chordpro.svg.SvgTransform
import com.pandulapeter.campfire.chordpro.svg.SvgWordRun

/**
 * Turns an [SvgPicture] into what a canvas draws at any size ([SvgPaint]), its words in [fontFamily] whatever typeface the
 * picture names, as no other is on every device.
 */
internal class SvgPainter(private val textMeasurer: TextMeasurer, private val fontFamily: FontFamily?) {
    private val pathParser = PathParser()

    fun paint(picture: SvgPicture) = SvgPaint(
        width = picture.width,
        height = picture.height,
        marks = picture.marks.map { mark ->
            when (mark) {
                is SvgMark.Shape -> paint(mark)
                is SvgMark.Words -> paint(mark)
            }
        },
    )

    private fun paint(shape: SvgMark.Shape) = SvgPaint.Shape(
        placement = shape.transform.toMatrix(),
        path = pathParser.parsePathString(shape.path).toPath().also { pathParser.clear() }.apply {
            fillType = if (shape.isEvenOdd) PathFillType.EvenOdd else PathFillType.NonZero
        },
        fill = shape.fill,
        line = shape.stroke?.toStroke(),
        lineInk = shape.stroke?.ink,
    )

    private fun paint(words: SvgMark.Words): SvgPaint.Words {
        val runs = words.runs.map { run -> run to layout(run) }
        val widths = runs.map { (run, layout) -> (layout.getLineRight(0) - layout.getLineLeft(0)) * run.size / LAYOUT_SIZE }
        val length = widths.sum() + words.runs.sumOf { it.dx.toDouble() }.toFloat()
        var x = words.x - when (words.anchor) {
            SvgAnchor.START -> 0f
            SvgAnchor.MIDDLE -> length / 2
            SvgAnchor.END -> length
        }
        return SvgPaint.Words(
            placement = words.transform.toMatrix(),
            runs = runs.mapIndexed { index, (run, layout) ->
                x += run.dx
                SvgPaint.Run(layout = layout, scale = run.size / LAYOUT_SIZE, start = Offset(x, words.y + run.dy), ink = run.ink).also { x += widths[index] }
            },
        )
    }

    /** The words at one size whatever theirs is, as a picture's own units may make a letter a fraction of a pixel or thousands. */
    private fun layout(run: SvgWordRun) = textMeasurer.measure(
        text = run.text,
        style = TextStyle(
            fontFamily = fontFamily,
            fontSize = LAYOUT_SIZE.sp,
            fontWeight = if (run.isBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
        ),
        softWrap = false,
        maxLines = 1,
        density = Density(1f, 1f),
    )

    private fun SvgStroke.toStroke() = Stroke(
        width = width,
        miter = miterLimit,
        cap = when (cap) {
            SvgStroke.Cap.BUTT -> StrokeCap.Butt
            SvgStroke.Cap.ROUND -> StrokeCap.Round
            SvgStroke.Cap.SQUARE -> StrokeCap.Square
        },
        join = when (join) {
            SvgStroke.Join.MITER -> StrokeJoin.Miter
            SvgStroke.Join.ROUND -> StrokeJoin.Round
            SvgStroke.Join.BEVEL -> StrokeJoin.Bevel
        },
        pathEffect = if (dashes.isEmpty()) null else PathEffect.dashPathEffect(dashes.toFloatArray(), dashOffset),
    )

    private fun SvgTransform.toMatrix() = Matrix().also {
        it[0, 0] = a
        it[0, 1] = b
        it[1, 0] = c
        it[1, 1] = d
        it[3, 0] = x
        it[3, 1] = y
    }

    private companion object {
        const val LAYOUT_SIZE = 64f
    }
}
