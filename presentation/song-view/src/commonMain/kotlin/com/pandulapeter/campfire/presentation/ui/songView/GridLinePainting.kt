/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.pandulapeter.campfire.presentation.ui.songLayout.GridEdge
import com.pandulapeter.campfire.presentation.ui.songLayout.GridLinePlacement
import com.pandulapeter.campfire.presentation.ui.songLayout.GridMetrics
import com.pandulapeter.campfire.presentation.ui.songLayout.GridSegment
import com.pandulapeter.campfire.presentation.ui.songLayout.PlacedGridBar
import com.pandulapeter.campfire.presentation.ui.songLayout.gridSegmentLabel
import com.pandulapeter.campfire.presentation.ui.songLayout.repeatSpan

/**
 * The colours of a drawn grid, all from the theme's scheme so that both themes and every theme colour work: the [box]
 * outline on its [fill], the [divider]s between a bar's chords, the [chord] names and their [hold] line, the [sign]s
 * (edges, dots, repeats, voltas), and the [text] around the bars.
 */
internal data class GridColors(
    val box: Color,
    val fill: Color,
    val divider: Color,
    val chord: Color,
    val hold: Color,
    val sign: Color,
    val text: Color,
    val lit: Color,
)

/** What a drawn grid's texts are laid out as: a [chord] name or sign, a margin or trailing [text], a [volta] number. */
internal class GridTextLayouts(
    val chord: (String) -> TextLayoutResult,
    val text: (String) -> TextLayoutResult,
    val volta: (String) -> TextLayoutResult,
)

/**
 * Draws one placed grid line ([GridLinePlacement]) left to right from the start of the scope, whatever its direction. A
 * lit bar ([litAlphaOf]) is filled from its left edge as far as it is heard ([litFillOf], [gridBarFillEndOf]) over a
 * fainter box of the same colour, the track it fills; music is always drawn left to right, so the fill runs as its chords
 * do in a right-to-left song too. Its chords' names are drawn as opaque as [chordAlphaOf] says, on backgrounds where it
 * [hasChordBackgrounds]; a strum's arrows are no names and have none.
 */
internal fun DrawScope.drawGridLine(
    placement: GridLinePlacement,
    metrics: GridMetrics,
    texts: GridTextLayouts,
    colors: GridColors,
    litAlphaOf: (bar: Int) -> Float,
    litFillOf: (bar: Int) -> Float,
    hasChordBackgrounds: Boolean = false,
    chordAlphaOf: () -> Float = { 1f },
) {
    val stroke = maxOf(metrics.strokeWidth, 1f)
    placement.margin?.let { drawCentred(texts.text(it), x = 0f, top = placement.rowTops.first(), metrics, colors.text) }
    placement.bars.forEachIndexed { index, placed ->
        val top = placement.rowTops[placed.row]
        val isBoxed = placed.bar.isBoxed
        if (isBoxed) drawRoundRect(colors.fill, Offset(placed.x, top), Size(placed.width, metrics.boxHeight), CornerRadius(metrics.cornerRadius))
        val litAlpha = litAlphaOf(index)
        if (litAlpha > 0f) drawLitBar(placed, top, metrics, colors.lit, litAlpha, litFillOf(index))
        if (isBoxed) placed.segments.drop(1).forEach { segment ->
            drawLine(colors.divider, Offset(segment.x, top + stroke), Offset(segment.x, top + metrics.boxHeight - stroke), stroke)
        }
        placed.segments.forEach { segment ->
            when (val drawn = segment.segment) {
                is GridSegment.Chord -> {
                    val layout = texts.chord(gridSegmentLabel(drawn)!!)
                    val topLeft = centredIn(layout, segment.x + metrics.segmentPadding, top, metrics)
                    if (hasChordBackgrounds && drawn.strokes == null) {
                        drawChordOnBackground(layout, topLeft, colors.chord, chordAlphaOf())
                    } else {
                        drawText(layout, color = colors.chord, topLeft = topLeft, alpha = chordAlphaOf())
                    }
                }
                is GridSegment.Hold -> {
                    val y = top + metrics.boxHeight / 2
                    val end = segment.x + segment.width - metrics.segmentPadding
                    if (end > segment.x + metrics.segmentPadding) {
                        drawLine(colors.hold, Offset(segment.x + metrics.segmentPadding, y), Offset(end, y), metrics.holdWidth)
                    }
                }
                is GridSegment.Repeat -> {
                    val layout = texts.chord(gridSegmentLabel(drawn)!!)
                    val span = placement.repeatSpan(index, segment)
                    drawCentred(layout, (span.start + span.endInclusive - layout.size.width) / 2, top, metrics, colors.sign)
                }
            }
        }
        if (!isBoxed) return@forEachIndexed
        drawEdges(placed, top, metrics, colors.sign)
        drawRoundRect(colors.box, Offset(placed.x, top), Size(placed.width, metrics.boxHeight), CornerRadius(metrics.cornerRadius), style = Stroke(stroke))
        placed.bar.volta?.let { drawVolta(texts.volta(it), placed, top, metrics, colors.sign, stroke) }
    }
    placement.trailing?.let { drawCentred(texts.text(it.text), it.x, placement.rowTops[it.row], metrics, colors.text) }
}

/**
 * The bars of a placed grid line that are played, each bar's box (with its volta's bracket) and how dimmed it is
 * ([playedDimmingWithin]): the bars before the one [light] is on, and every bar the light has left once the [line] itself
 * is played, as far as the line's own fade has not dimmed them yet. Those not dimmed at all are left out.
 */
internal fun playedGridBarsOf(placement: GridLinePlacement, metrics: GridMetrics, light: GridBarLight<Int>, line: PlayedDimming?): List<Pair<Rect, Float>> {
    val lit = buildList { light.forEachLit { bar, alpha -> add(bar to alpha) } }
    val isLinePlayed = line?.isPlayed == true
    if (lit.isEmpty() && !isLinePlayed) return emptyList()
    val lineAlpha = line?.opacity ?: 1f
    // The outline is drawn on the box's edge, half of it outside.
    val outline = maxOf(metrics.strokeWidth, 1f) / 2
    return placement.bars.mapIndexedNotNull { index, placed ->
        val dimming = playedDimmingWithin(
            isLinePlayed = isLinePlayed,
            lineAlpha = lineAlpha,
            lit = lit.sumOf { (bar, alpha) -> if (bar == index) alpha.toDouble() else 0.0 }.toFloat(),
            litAfter = playedDimmingOf(index, lit),
        )
        if (dimming <= 0f) return@mapIndexedNotNull null
        val top = placement.rowTops[placed.row]
        Rect(
            left = placed.x - outline,
            top = top - (if (placed.bar.volta != null) metrics.voltaHeight else outline),
            right = placed.x + placed.width + outline,
            bottom = top + metrics.boxHeight + outline,
        ) to dimming
    }
}

private fun DrawScope.drawLitBar(placed: PlacedGridBar, top: Float, metrics: GridMetrics, color: Color, alpha: Float, fill: Float) {
    val topLeft = Offset(placed.x, top)
    val size = Size(placed.width, metrics.boxHeight)
    val corner = CornerRadius(metrics.cornerRadius)
    if (fill < 1f) drawRoundRect(color, topLeft, size, corner, alpha = alpha * LIT_TRACK_ALPHA)
    val end = gridBarFillEndOf(placed, fill)
    // Clipped rather than drawn as narrower boxes, so the fill keeps the box's corners at its start and a straight edge
    // where it has got to.
    if (end > placed.x) {
        clipRect(left = placed.x, top = top, right = end, bottom = top + metrics.boxHeight) {
            drawRoundRect(color, topLeft, size, corner, alpha = alpha)
        }
    }
}

private fun DrawScope.drawCentred(layout: TextLayoutResult, x: Float, top: Float, metrics: GridMetrics, color: Color) =
    drawText(layout, color = color, topLeft = centredIn(layout, x, top, metrics))

private fun centredIn(layout: TextLayoutResult, x: Float, top: Float, metrics: GridMetrics) = Offset(x, top + (metrics.boxHeight - layout.size.height) / 2)

/**
 * A heavy edge as a bar standing inside the box's side, and a repeat's two dots inside that; drawn under the outline, so
 * that the rounded corners stay the box's.
 */
private fun DrawScope.drawEdges(placed: PlacedGridBar, top: Float, metrics: GridMetrics, color: Color) {
    fun edge(edge: GridEdge, side: Float, inwards: Float) {
        if (edge == GridEdge.PLAIN) return
        val inset = metrics.edgeInset
        val barX = if (inwards > 0) side else side - metrics.heavyWidth
        drawRect(color, Offset(barX, top + inset), Size(metrics.heavyWidth, metrics.boxHeight - inset * 2))
        if (edge == GridEdge.REPEAT) {
            val dotX = side + inwards * metrics.repeatDotOffset
            metrics.repeatDotCentres.forEach { y -> drawCircle(color, metrics.dotRadius, Offset(dotX, top + y)) }
        }
    }
    edge(placed.bar.opening, side = placed.x, inwards = 1f)
    edge(placed.bar.closing, side = placed.x + placed.width, inwards = -1f)
}

/** A volta's bracket over its bar, a line along its top with a tick down at its start, numbered under the line. */
private fun DrawScope.drawVolta(label: TextLayoutResult, placed: PlacedGridBar, top: Float, metrics: GridMetrics, color: Color, stroke: Float) {
    val y = metrics.voltaTopOf(top, stroke)
    val bottom = metrics.voltaBottomOf(top)
    drawLine(color, Offset(placed.x, y), Offset(placed.x + placed.width, y), stroke)
    drawLine(color, Offset(placed.x, y), Offset(placed.x, bottom), stroke)
    drawText(label, color = color, topLeft = Offset(placed.x + metrics.segmentPadding, y + (bottom - y - label.size.height) / 2))
}

/** How strong the track of a bar heard is against its fill, in a song's grid and in a style's lane alike. */
internal const val LIT_TRACK_ALPHA = 0.4f
