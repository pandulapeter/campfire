/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.presentation.ui.drawing.PiecePlaces
import com.pandulapeter.campfire.presentation.ui.drawing.RunLayout
import com.pandulapeter.campfire.presentation.ui.drawing.RunPlace
import com.pandulapeter.campfire.presentation.ui.drawing.RunRow

/**
 * Where the bars of the [pieces] of a grid stand, its lines placed as [lines] one under the other from [left], in boxes
 * [boxHeight] tall; [blockHeights] are the heights of what it is drawn as.
 */
internal fun gridRunLayout(lines: List<GridLinePlacement>, pieces: List<IntRange>, blockHeights: List<Float>, boxHeight: Float, left: Float): RunLayout {
    val tops = lines.runningFold(0f) { top, line -> top + line.height }
    val rows = lines.mapIndexed { index, line ->
        // A row holding only what is written after the last bar has nothing a stroke is drawn along.
        line.bars.groupBy { it.row }.mapValues { (row, bars) ->
            val top = tops[index] + line.rowTops[row]
            RunRow(left = left + bars.first().x, right = left + bars.last().let { it.x + it.width }, top = top, bottom = top + boxHeight)
        }
    }
    return RunLayout(
        blockHeights = blockHeights,
        rows = rows.flatMap { it.values },
        pieces = pieces.map { piece ->
            PiecePlaces(
                music = piece.flatMap { index -> lines[index].bars.map { it to rows[index].getValue(it.row) } }
                    .mapIndexed { number, (bar, row) -> number to RunPlace(x = left + bar.x + bar.width / 2, y = row.top + boxHeight / 2, row = row) }.toMap(),
                lines = piece.mapIndexed { number, index -> number to RunPlace(x = left, y = tops[index] + lines[index].height / 2) }.toMap(),
            )
        },
    )
}
