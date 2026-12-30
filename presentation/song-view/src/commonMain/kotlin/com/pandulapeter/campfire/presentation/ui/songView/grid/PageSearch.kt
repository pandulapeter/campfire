/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.grid

/**
 * Where the pages of [flowIntoPages] end: the fewest pages, and then the lowest score of [scoring]. [walk] hands over
 * every block of the page starting at a unit and every place it may end, and [holeAt] says how much a pair starting at a
 * unit leaves empty where it is an uneven one.
 */
internal class PageSearch(
    private val unitCount: Int,
    private val maxRowHeight: Int,
    private val scoring: LayoutScoring,
    private val holeAt: (unit: Int) -> Int,
    private val walk: (
        from: Int,
        setsUnevenPairs: Boolean,
        onBlock: (isPair: Boolean, start: Int, end: Int) -> Unit,
        onEnd: (end: Int, height: Long, runsOver: Boolean) -> Unit,
    ) -> Unit,
) {

    /** What the places [pages] end at cost by the sections they cut. */
    fun cutCost(pages: List<FlowedPage>) = pages.sumOf { scoring.columnCost(it.start, it.end) }

    /** The pages of the song, each of them with its uneven pairs side by side or stacked, as [pairings] allow. */
    fun pages(pairings: List<Boolean>): List<FlowedPage> {
        // The fewest pages, and then the lowest score, any setting of the units before each place a page may end takes, and
        // the last page of that setting. A page that runs on past the screen counts as every page it is paged through in.
        val pageCounts = IntArray(unitCount + 1) { Int.MAX_VALUE }.also { it[0] = 0 }
        val costs = DoubleArray(unitCount + 1) { Double.POSITIVE_INFINITY }.also { it[0] = 0.0 }
        val lastPages = arrayOfNulls<FlowedPage>(unitCount + 1)
        for (from in 0 until unitCount) {
            if (pageCounts[from] == Int.MAX_VALUE) continue
            for (setsUnevenPairs in pairings) {
                // Paid for on the last page too, whose foot is free: it is a hole in the middle of the song. Where every pair
                // is set side by side there is nothing to weigh it against.
                var holeCost = 0.0
                walk(from, setsUnevenPairs, { isPair, start, _ -> if (isPair && pairings.size > 1) holeCost += scoring.emptyCost(holeAt(start)) }) { end, height, runsOver ->
                    val pageCount = pageCounts[from] + if (runsOver) pagesOf(height.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), maxRowHeight) else 1
                    // The last page leaves the rest of the screen to the end of the song, which costs nothing.
                    val emptyCost = if (runsOver || end == unitCount) 0.0 else scoring.emptyCost((maxRowHeight - height).toInt())
                    val cost = costs[from] + scoring.columnCost(from, end) + emptyCost + holeCost
                    // Of two that cost the same, the one whose first pages hold more.
                    if (pageCount < pageCounts[end] || pageCount == pageCounts[end] && cost <= costs[end]) {
                        pageCounts[end] = pageCount
                        costs[end] = cost
                        lastPages[end] = FlowedPage(from, end, setsUnevenPairs)
                    }
                }
            }
        }
        return generateSequence(lastPages[unitCount]) { lastPages[it.start] }.toList().reversed()
    }
}
