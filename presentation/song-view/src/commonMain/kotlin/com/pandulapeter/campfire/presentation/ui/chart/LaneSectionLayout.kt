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

import kotlin.math.ceil
import kotlin.math.floor

/**
 * A bar of a section placed among its written line's rows: drawn as [layout], [width] wide, [x] from the line's start
 * on its [row].
 */
internal data class PlacedLaneBar(
    val layout: LaneBarLayout,
    val row: Int,
    val x: Float,
    val width: Float,
)

/**
 * Where the bars of a section stand, by written line ([lines], each bar its cells' text widths at the lane's text
 * size), in rows [maxWidth] wide with [gap] between two bars: every bar is as wide as the section's widest
 * ([laneBarLayoutOf]), so that its bars are as long to the eye as they are in time and stand in columns down its rows
 * and lines. No bar is wider than another to hold its names, whatever rows that costs the section: a bar as wide as
 * two reads as twice as long, and leaves a gap at a row's end or a bar stranded under it.
 *
 * A written line that needs several rows shares its bars out among them evenly, so four bars that fit three to a row
 * are two and two.
 */
internal fun laneSectionLayoutOf(lines: List<List<List<Float>>>, maxWidth: Float, gap: Float, metrics: LaneBarMetrics): List<List<PlacedLaneBar>> {
    val own = lines.map { line -> line.map { laneBarLayoutOf(textWidths = it, maxWidth = maxWidth, metrics = metrics) } }
    fun LaneBarLayout.width() = cellWidths.sum() + metrics.barPadding * 2
    val unit = own.flatten().maxOfOrNull { it.width() } ?: return lines.map { emptyList() }
    val columns = floor((maxWidth + gap) / (unit + gap) + ROUNDING).toInt().coerceAtLeast(1)
    return own.map { line ->
        // As few rows as hold the line, and as many bars on each.
        val perRow = ceil(line.size / ceil(line.size / columns.toFloat())).toInt().coerceAtLeast(1)
        line.mapIndexed { index, layout ->
            val extra = (unit - layout.width()) / layout.cellWidths.size.coerceAtLeast(1)
            PlacedLaneBar(
                layout = layout.copy(cellWidths = layout.cellWidths.map { it + extra }),
                row = index / perRow,
                x = index % perRow * (unit + gap),
                width = unit,
            )
        }
    }
}

/** What a width may be off by after its sums, so that bars exactly filling a row are not counted as one too many. */
private const val ROUNDING = 0.001f
