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
 * Whether a song whose units hold [lineCount] lines of lyrics each, and wrap into [wrappedLines] line heights more each
 * at the width of a column narrower than a readable one, fits such a column well enough to be set in it: no more than a
 * quarter of its lines may wrap there, or one in [wrappingShare]. A song of short lines reads as well in a narrow column as in a wide one, while
 * one whose every line is a sentence would be read in halves.
 */
internal fun fitsNarrowColumns(lineCount: IntArray, wrappingShare: Int = NARROW_WRAPPING_SHARE, wrappedLines: (unit: Int) -> Int): Boolean {
    var lines = 0
    var wrappingLines = 0
    for (unit in lineCount.indices) {
        if (lineCount[unit] == 0) continue
        lines += lineCount[unit]
        wrappingLines += minOf(lineCount[unit], wrappedLines(unit))
    }
    return wrappingLines * wrappingShare <= lines
}

/**
 * The grid a stretch of the song is set in, of the best one in readable columns, [readable], and the ones in columns
 * narrower than that, [narrow]: the best of those only where it takes strictly fewer pages, since a narrow column is only
 * worth what it saves - or as many, where [isTieTaken] says that they cost next to nothing and they
 * read no worse (see [readsNoWorseThan]).
 */
internal fun withNarrowColumns(readable: ScoredGrid, narrow: List<ScoredGrid>, isTieTaken: Boolean = false): ScoredGrid {
    var best: ScoredGrid? = null
    narrow.forEach { if (it.isBetterThan(best)) best = it }
    return best?.takeIf {
        it.pageCount < readable.pageCount || isTieTaken && it.pageCount == readable.pageCount && it.readsNoWorseThan(readable)
    } ?: readable
}

/** Whether every page of this grid but the last is a single row of several columns, which all start at its top then. */
internal val SectionGrid.isInColumns get() = joinsPrevious.none { it } && columnCounts.dropLast(1).all { it > 1 }

/**
 * Whether the pages of this grid turn inside fewer sections than those of [other], or inside as many while it does not
 * both wrap lines and cut sections more often: either is a fair price for columns that start at the top, both are not.
 */
private fun ScoredGrid.readsNoWorseThan(other: ScoredGrid) = turnCutCount < other.turnCutCount ||
    turnCutCount == other.turnCutCount && (!isWrapping || cutCount <= other.cutCount)

/** One in how many lines of lyrics may wrap for a song to be set in narrow columns. */
private const val NARROW_WRAPPING_SHARE = 4

/**
 * One in how many may for a song to be set so where it saves no page, beside a single readable column that would leave
 * half of the width empty: next to none, but not none, or one long line would decide how the whole song is set.
 */
internal const val SPARE_WRAPPING_SHARE = 12
