/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import com.pandulapeter.campfire.presentation.ui.screens.audience.MeasuredPage.MeasuredWord
import kotlin.math.max

/** How far the rows a line goes on in are set in, so that a line broken by the screen is not taken for two of the song's. */
internal const val CONTINUATION_INDENT = 0.9f

/** What the words of [range] take on one row, a chord that reaches past the words after its own included. */
internal fun List<MeasuredWord>.rowWidth(range: IntRange): Float {
    var left = 0f
    var width = 0f
    for (index in range) {
        val word = this[index]
        width = max(width, left + word.width + word.overhang)
        left += word.width + word.space
    }
    return width
}

/** The fewest rows of [limit] this line fits in, or null where one of its words is wider than that. */
internal fun List<MeasuredWord>.rowCount(limit: Float): Int? {
    var rows = 1
    var x = 0f
    forEach { word ->
        if (x > 0f && x + word.width + word.overhang > limit) {
            rows++
            x = CONTINUATION_INDENT
        }
        if (x + word.width + word.overhang > limit) return null
        x += word.width + word.space
    }
    return rows
}

/**
 * This line in the fewest rows of [limit] it fits in, and of all the ways to break it into that many the most even one,
 * which leaves no single word on a row of its own and breaks after a phrase where one ends near the middle. Null where a
 * word is wider than [limit].
 */
internal fun List<MeasuredWord>.balancedRows(limit: Float): List<IntRange>? {
    val rowCount = rowCount(limit) ?: return null
    if (rowCount == 1) return listOf(indices)
    // costs[row][end]: the least cost of the words before `end` in `row` rows; starts[row][end]: where the last of them begins.
    val costs = Array(rowCount + 1) { FloatArray(size + 1) { Float.POSITIVE_INFINITY } }
    val starts = Array(rowCount + 1) { IntArray(size + 1) }
    costs[0][0] = 0f
    for (row in 1..rowCount) {
        val room = if (row == 1) limit else limit - CONTINUATION_INDENT
        for (end in row..size) {
            for (start in end - 1 downTo row - 1) {
                val width = rowWidth(start until end)
                if (width > room + ROUNDING) break
                if (costs[row - 1][start] == Float.POSITIVE_INFINITY) continue
                val slack = (room - width) / room
                val breakCost = when {
                    end == size || this[end - 1].endsPhrase -> 0f
                    this[end - 1].space > 0f -> MID_PHRASE_COST
                    else -> MID_WORD_COST
                }
                val cost = costs[row - 1][start] + slack * slack + breakCost
                if (cost < costs[row][end]) {
                    costs[row][end] = cost
                    starts[row][end] = start
                }
            }
        }
    }
    if (costs[rowCount][size] == Float.POSITIVE_INFINITY) return null
    val rows = ArrayDeque<IntRange>()
    var end = size
    for (row in rowCount downTo 1) {
        rows.addFirst(starts[row][end] until end)
        end = starts[row][end]
    }
    return rows
}

/** What breaking within a phrase costs beside the squares of the rows' slack: as much as a row left a third empty. */
private const val MID_PHRASE_COST = 0.1f

/** And within what may be a word, in a script that writes no blanks between most of them but does between phrases. */
private const val MID_WORD_COST = 0.25f

/** The widths are added up in another order than [rowCount] does, which must not make a row it fits too wide. */
private const val ROUNDING = 0.001f
