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
    // Where each word begins, and its chord ends, were the line one endless row. Added up in doubles, a line may be a whole song.
    val lefts = DoubleArray(size + 1)
    forEachIndexed { index, word -> lefts[index + 1] = lefts[index] + word.width + word.space }
    val rights = DoubleArray(size) { lefts[it] + this[it].width + this[it].overhang }
    fun roomOf(row: Int) = (if (row == 1) limit else limit - CONTINUATION_INDENT) + ROUNDING

    // Where a row can end at all: no further than the rows up to it can be filled, and not so early that the rest needs more
    // rows than there are. In the fewest rows there is little between the two, so a long line is not tried word against word.
    val latest = IntArray(rowCount + 1)
    for (row in 1..rowCount) {
        var end = latest[row - 1]
        while (end < size && rights[end] - lefts[latest[row - 1]] <= roomOf(row)) end++
        latest[row] = end
    }
    val earliest = IntArray(rowCount + 1)
    earliest[rowCount] = size
    for (row in rowCount downTo 2) {
        var start = earliest[row]
        var right = Double.NEGATIVE_INFINITY
        while (start > row - 1) {
            right = max(right, rights[start - 1])
            if (right - lefts[start - 1] > roomOf(row)) break
            start--
        }
        earliest[row - 1] = start
    }
    if ((1..rowCount).any { earliest[it] > latest[it] }) return null

    // costs[row][end - earliest[row]]: the least cost of the words before `end` in `row` rows; starts: where the last of them begins.
    val costs = Array(rowCount + 1) { FloatArray(latest[it] - earliest[it] + 1) { Float.POSITIVE_INFINITY } }
    val starts = Array(rowCount + 1) { IntArray(latest[it] - earliest[it] + 1) }
    costs[0][0] = 0f
    for (row in 1..rowCount) {
        val room = roomOf(row) - ROUNDING
        for (end in earliest[row]..latest[row]) {
            var right = Double.NEGATIVE_INFINITY
            for (start in end - 1 downTo earliest[row - 1]) {
                right = max(right, rights[start])
                val width = (right - lefts[start]).toFloat()
                if (width > room + ROUNDING) break
                if (start > latest[row - 1]) continue
                val before = costs[row - 1][start - earliest[row - 1]]
                if (before == Float.POSITIVE_INFINITY) continue
                val slack = (room - width) / room
                val breakCost = when {
                    end == size || this[end - 1].endsPhrase -> 0f
                    this[end - 1].space > 0f -> MID_PHRASE_COST
                    else -> MID_WORD_COST
                }
                val cost = before + slack * slack + breakCost
                if (cost < costs[row][end - earliest[row]]) {
                    costs[row][end - earliest[row]] = cost
                    starts[row][end - earliest[row]] = start
                }
            }
        }
    }
    if (costs[rowCount][0] == Float.POSITIVE_INFINITY) return null
    val rows = ArrayDeque<IntRange>()
    var end = size
    for (row in rowCount downTo 1) {
        val start = starts[row][end - earliest[row]]
        rows.addFirst(start until end)
        end = start
    }
    return rows
}

/** What breaking within a phrase costs beside the squares of the rows' slack: as much as a row left a third empty. */
private const val MID_PHRASE_COST = 0.1f

/** And within what may be a word, in a script that writes no blanks between most of them but does between phrases. */
private const val MID_WORD_COST = 0.25f

/** The widths are added up in another order than [rowCount] does, which must not make a row it fits too wide. */
private const val ROUNDING = 0.001f
