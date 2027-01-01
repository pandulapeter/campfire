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
 * The grid of the song in a layout that settles [settledWidth] wide. **A song read whole has no buttons to step through it,
 * so none are left room for**: whether it is, is found first and with all of the page, however the song is turned, and only
 * a song that is not leaves the buttons their room ([SongGridSpec.endInset], [SongGridSpec.bottomInset]) - one that
 * would be read whole without them and stepped through beside them is read whole. Where the buttons are there whatever the
 * song is ([SongGridSpec.keepsInsets]) it always leaves it.
 */
internal fun SongGridSearch.decide(settledWidth: Int): DecidedGrid {
    val hasInsets = spec.endInset > 0 || spec.bottomInset > 0
    val isWholeSought = hasInsets && !spec.keepsInsets
    if (isWholeSought) wholeWithoutInsets(settledWidth)?.let { return DecidedGrid(it, isInset = false, isReadWhole = true) }
    val width = settledWidth - spec.endInset
    if (!spec.turnsByColumn) return decided(searchGrid(width), isInset = hasInsets)
    // What all of the page does not hold, less of it hardly ever does (see mightBeReadWhole), so that is not searched for again.
    val paged = if (isWholeSought) null else searchGrid(width)
    val strip = if (paged?.isReadWithoutStepping() == true) null else stripFor(width - spec.columnGap)
    if (strip != null) return DecidedGrid(strip, isInset = hasInsets, isReadWhole = false)
    return decided(paged ?: searchGrid(width), isInset = hasInsets)
}

// A song in one column scrolls by itself, and has its buttons whether it fits the screen or not.
private fun SongGridSearch.decided(layout: SegmentLayout, isInset: Boolean) =
    DecidedGrid(layout.searched.grid, isInset = isInset, isReadWhole = !spec.isSingleColumn && layout.isReadWithoutStepping())

/** The grid the song is read whole in with all of the page to itself, or null where it is stepped through even so. */
private fun SongGridSearch.wholeWithoutInsets(settledWidth: Int): SectionGrid? {
    val search = if (spec.bottomInset == 0) this else SongGridSearch(units = units, metrics = metrics, spec = spec.withoutBottomInset())
    if (!search.mightBeReadWhole(settledWidth)) return null
    return search.searchGrid(settledWidth).takeIf { it.isReadWithoutStepping() }?.searched?.grid
}

private fun SongGridSpec.withoutBottomInset() = copy(
    availableHeight = if (availableHeight > 0) availableHeight + bottomInset else availableHeight,
    maxRowHeight = if (maxRowHeight < Int.MAX_VALUE) maxRowHeight + bottomInset else maxRowHeight,
    bottomInset = 0,
)

/**
 * What the song was set as: its grid, and how many pages it takes as [pageCount]
 * counts them.
 */
internal class SegmentLayout(
    val searched: SearchedGrid,
    val pageCount: Int,
) {

    /** Whether the song is read whole, with nothing to step through. */
    fun isReadWithoutStepping() = isReadWithoutStepping(searched.fits, searched.grid.pageCount)
}
