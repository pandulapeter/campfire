/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * The side panel's diagrams wrapped into lines [gap] apart both ways, each item centred in its line's height, the block
 * as wide as its widest line, or as the room it is given where an item is a header ([DOCK_PANEL_HEADER]), which takes a
 * line of its own all that room wide ([dockPanelGridOf] places them).
 */
@Composable
internal fun DockPanelGrid(
    modifier: Modifier = Modifier,
    gap: Dp,
    content: @Composable () -> Unit,
) = Layout(modifier = modifier, content = content) { measurables, constraints ->
    val gapPx = gap.roundToPx()
    val headers = measurables.indices.filterTo(mutableSetOf()) { measurables[it].layoutId == DOCK_PANEL_HEADER }
    val placeables = measurables.mapIndexed { index, measurable ->
        measurable.measure(Constraints(minWidth = if (index in headers) constraints.maxWidth else 0, maxWidth = constraints.maxWidth))
    }
    val grid = dockPanelGridOf(widths = placeables.map { it.width }, headers = headers, maxWidth = constraints.maxWidth, gap = gapPx)
    val lineHeights = grid.lines.map { line -> line.maxOf { placeables[it.index].height } }
    val height = lineHeights.sum() + gapPx * (lineHeights.size - 1).coerceAtLeast(0)
    layout(grid.width, height) {
        var y = 0
        grid.lines.forEachIndexed { lineIndex, line ->
            line.forEach { item ->
                val placeable = placeables[item.index]
                placeable.placeRelative(item.x, y + (lineHeights[lineIndex] - placeable.height) / 2)
            }
            y += lineHeights[lineIndex] + gapPx
        }
    }
}

/** The layout ID of an item of [DockPanelGrid] that heads the items after it. */
internal const val DOCK_PANEL_HEADER = "header"

/** Where [dockPanelGridOf] puts the items: its [lines] in order, and the block's [width]. */
internal data class DockPanelGridPlacement(
    val width: Int,
    val lines: List<List<Item>>,
) {
    /** The item at [index] of the content, [x] from the block's start. */
    data class Item(
        val index: Int,
        val x: Int,
    )
}

/**
 * Wraps items of [widths] into lines no wider than [maxWidth], [gap] apart, as wide as the widest line. A line of
 * several starts at the block's start, so the diagrams read as columns. An item alone on its line is centred, as a
 * chord whose long name keeps it from sharing a line would otherwise hang at one side of the panel, except an odd last
 * chord no wider than the one above it, which stays in that column rather than standing apart from the grid; under
 * [headers], the last of each header's.
 *
 * The items at the indices of [headers] take a line of their own, [maxWidth] wide whatever their width. The block is then
 * that wide too, its other lines centred in it together, so that the columns run on from one header to the next.
 */
internal fun dockPanelGridOf(widths: List<Int>, headers: Set<Int>, maxWidth: Int, gap: Int): DockPanelGridPlacement {
    val lines = mutableListOf<MutableList<Int>>()
    var lineWidth = 0
    widths.forEachIndexed { index, width ->
        val line = lines.lastOrNull()
        if (line != null && index !in headers && line[0] !in headers && lineWidth + gap + width <= maxWidth) {
            line += index
            lineWidth += gap + width
        } else {
            lines += mutableListOf(index)
            lineWidth = width
        }
    }
    val lineWidths = lines.map { line -> line.sumOf { widths[it] } + gap * (line.size - 1) }
    val columnsWidth = lineWidths.filterIndexed { lineIndex, _ -> lines[lineIndex][0] !in headers }.maxOrNull() ?: 0
    val blockWidth = if (headers.isEmpty()) columnsWidth else maxWidth
    val columnsStart = (blockWidth - columnsWidth) / 2
    return DockPanelGridPlacement(
        width = blockWidth,
        lines = lines.mapIndexed { lineIndex, line ->
            val above = lines.getOrNull(lineIndex - 1)
            val isLastOfItsHeader = lineIndex == lines.lastIndex || lines[lineIndex + 1][0] in headers
            val staysInColumn = line.size > 1 ||
                (isLastOfItsHeader && above != null && above.size > 1 && widths[line[0]] <= widths[above[0]])
            var x = when {
                line[0] in headers -> 0
                staysInColumn -> columnsStart
                else -> columnsStart + (columnsWidth - lineWidths[lineIndex]) / 2
            }
            line.map { index ->
                DockPanelGridPlacement.Item(index = index, x = x).also { x += widths[index] + gap }
            }
        },
    )
}
