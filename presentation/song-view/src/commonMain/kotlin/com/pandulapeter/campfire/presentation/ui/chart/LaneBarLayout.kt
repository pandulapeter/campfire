/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

/**
 * The sizes a bar of the chord lane is laid out with, in whatever unit the caller measures in: no bar narrower than
 * [minBarWidth], so that four plain bars fill a row at 360 dp; no cell narrower than [minCellWidth]; [cellPadding] on
 * either side of a cell's text and [barPadding] inside the bar's ends.
 */
internal data class LaneBarMetrics(
    val minBarWidth: Float,
    val minCellWidth: Float,
    val cellPadding: Float,
    val barPadding: Float,
)

/**
 * How a bar of the chord lane is drawn: its texts at [textScale] of the lane's text size, each cell [cellWidths] wide,
 * and whether the texts break onto more lines ([isWrapping]), which only a bar that fits no row at the smallest text does.
 */
internal data class LaneBarLayout(
    val textScale: Float,
    val cellWidths: List<Float>,
    val isWrapping: Boolean,
)

/**
 * How a bar whose cells' texts are [textWidths] wide at the lane's text size is drawn in a row [maxWidth] wide. A bar is
 * as wide as its texts and their padding, at least [LaneBarMetrics.minBarWidth], the extra shared among its cells
 * equally, so a bar of several parts or halves is wider than a bar of one chord and no name is ever cut. Only a bar too
 * wide for a whole row shrinks its text, to [MIN_LANE_TEXT_SCALE] at the least; one that fits no row even then is as
 * wide as the row, its cells sharing it by their texts, and its names break onto more lines rather than lose a letter.
 */
internal fun laneBarLayoutOf(textWidths: List<Float>, maxWidth: Float, metrics: LaneBarMetrics): LaneBarLayout {
    fun ownWidthsAt(scale: Float) = textWidths.map { maxOf(metrics.minCellWidth, it * scale + metrics.cellPadding * 2) }
    val inner = maxWidth - metrics.barPadding * 2
    val scale = LANE_TEXT_SCALES.firstOrNull { ownWidthsAt(it).sum() <= inner }
    if (scale == null) {
        val ownWidths = ownWidthsAt(MIN_LANE_TEXT_SCALE)
        val total = ownWidths.sum()
        return LaneBarLayout(textScale = MIN_LANE_TEXT_SCALE, cellWidths = ownWidths.map { inner * it / total }, isWrapping = true)
    }
    val ownWidths = ownWidthsAt(scale)
    val extra = (metrics.minBarWidth - metrics.barPadding * 2 - ownWidths.sum()).coerceAtLeast(0f) / ownWidths.size.coerceAtLeast(1)
    return LaneBarLayout(textScale = scale, cellWidths = ownWidths.map { it + extra }, isWrapping = false)
}

/** The smallest share of the lane's text size a name is drawn at, which still reads on a phone. */
internal const val MIN_LANE_TEXT_SCALE = 0.75f

private val LANE_TEXT_SCALES = listOf(1f, 0.95f, 0.9f, 0.85f, 0.8f, MIN_LANE_TEXT_SCALE)

/**
 * Where the fill of a bar [width] wide ends, [fraction] of the way through it: through its cells ([cellWidths], laid
 * from [padding] inside its start) by their parts rather than its width, every part of a bar being as long, so the fill
 * crosses each chord while it is heard however long its name. The first part starts at the bar's edge and the last one
 * ends at the other, the room kept for repeat signs included.
 */
internal fun laneBarFillEndOf(width: Float, padding: Float, cellWidths: List<Float>, fraction: Float): Float {
    val heard = fraction.coerceIn(0f, 1f)
    if (cellWidths.isEmpty()) return width * heard
    val part = heard * cellWidths.size
    val index = part.toInt().coerceAtMost(cellWidths.lastIndex)
    val start = if (index == 0) 0f else padding + cellWidths.take(index).sum()
    val end = if (index == cellWidths.lastIndex) width else padding + cellWidths.take(index + 1).sum()
    return start + (end - start) * (part - index)
}
