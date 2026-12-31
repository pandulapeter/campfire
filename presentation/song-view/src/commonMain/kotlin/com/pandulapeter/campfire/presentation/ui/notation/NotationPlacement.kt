/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Which page width a song's tunes are engraved for: the width the layout placed them at. A staff is never drawn wider
 * than it was engraved, only narrower (scaled down, its words with it), so a tune engraved for the widest column and
 * set in a narrower one came out smaller than the lyrics beside it. Which column the layout gives a tune depends on its
 * height, which depends on the width it was engraved for, so it is engraved first for the narrowest column the page can
 * have, where it is never scaled down, and then again for the width each tune's first system is placed at (the
 * narrowest of them, where tunes sit in columns of different widths), until the layout places it where it was engraved.
 *
 * Engraved for one width, a tune looks shorter at a narrower one (scaled down) than it will be once engraved for it, so
 * the layout can swing between widths, each one's engraving placing it at the next. A width placed at that was engraved
 * for before, since the page's width or the text size last changed, ends that. Where the swing holds a width whose
 * layout placed it no narrower than itself and one whose layout placed it narrower, the widest width that still fits is
 * between the two: it is searched for by halving that gap ([BoundarySearch]), each step engraved and placed, and the
 * tunes settle on the widest width found to fit, which its own layout holds unscaled and fills as nearly as the grid
 * allows. Without both (the placements not telling what they were engraved for), they settle on the narrowest width of
 * the swing, which every layout of it holds unscaled (each width of the swing was placed by the layout the one before it
 * made, so the narrowest one's layout placed it no narrower). Settled, they follow a column narrower than that down (a
 * fold, an edit, chords switched off), never back up, so a settled tune is never scaled below the text size. Nothing is
 * engraved wider than the widest column, which the text before the first engraving, its lines unwrapped, would ask for.
 *
 * Main thread only. What the layout reports is state, so a new width composes the request again; the rest is the
 * bookkeeping of one composition after another, and gives the same answer however often a composition repeats.
 */
internal class NotationPlacement {

    private var placedWidths by mutableStateOf(emptyMap<AbcTune, Placed>())
    private var context: Any? = null
    private var arrangement: Any? = null

    /** The width whose placement is waited for since the page's arrangement changed: any other is of the one before. */
    private var awaitedWidth: Int? = null
    private val engravedWidths = mutableSetOf<Int>()

    /** [engravedWidths] in the order engraved, a width repeated at once counted once, which tells a swing's widths. */
    private val engravedOrder = mutableListOf<Int>()

    /** Where each width's own engraving was placed, in units, as far as the placements say what they were engraved for. */
    private val placedFor = mutableMapOf<Int, Int>()
    private var search: BoundarySearch? = null
    private var lastWidth: Int? = null

    /** Whether the tunes stay at the width they have, which ended a swing, whatever wider column the layout gives them. */
    var isSettled = false
        private set
    private var settledWidth = 0

    /** The width the swing ended at, which [settledWidth] is until it follows a narrower column down. */
    private var swingEndWidth = 0

    /** Whether the tunes are settled below where their swing ended, for a column that a fold, say, narrows for now. */
    val isFollowingDown get() = isSettled && settledWidth < swingEndWidth

    /** Whether the last [widthFor] knew nothing of where the tunes go, and answered the narrowest column only for that. */
    var isGuessing = false
        private set

    /**
     * Where the layout placed [tune]'s first system: a column [widthPx] pixels wide, holding its engraving for
     * [engravedFor] units, null where it is still drawn as its text.
     */
    fun place(tune: AbcTune, widthPx: Int, engravedFor: Int? = null) {
        val placed = Placed(widthPx, engravedFor)
        if (placedWidths[tune] != placed) placedWidths = placedWidths + (tune to placed)
    }

    /**
     * The page width, in SVG units of [unitSize] pixels, to engrave [tunes] for on a page [availableWidth] pixels wide
     * whose narrowest column holds [narrowestWidth] units and widest [widestWidth], starting from [remembered] (where
     * the song last came to rest, on this page at this size) where nothing has been placed yet: one the tunes had settled
     * on is settled on again, or the swing it ended would be gone through anew. Never outside the two
     * columns' widths, but where the page is narrower than the narrowest column: both are then the page's.
     *
     * Another [arrangement] of the page (one column, pages, a strip) starts over too, from [remembered] or the
     * narrowest column: a tune that fills the only column of one can hold a wide column of the next as well, and would
     * keep it there though the song opened that way has two.
     */
    fun widthFor(
        tunes: Set<AbcTune>,
        narrowestWidth: Int,
        widestWidth: Int,
        availableWidth: Int,
        unitSize: Float,
        remembered: PlacedNotationWidth?,
        arrangement: Any? = null,
    ): Int {
        val context = listOf(narrowestWidth, widestWidth, availableWidth, unitSize, arrangement)
        if (context != this.context) {
            this.context = context
            engravedWidths.clear()
            engravedOrder.clear()
            placedFor.clear()
            search = null
            isSettled = false
            remembered?.takeIf { it.isSettled }?.let { settleOn(it.width) }
            lastWidth = remembered?.width
            // One still waited for is of the page as it was, and may be a width this one never asks for.
            if (arrangement != this.arrangement || awaitedWidth != null) {
                awaitedWidth = (remembered?.width ?: narrowestWidth).coerceIn(narrowestWidth, maxOf(narrowestWidth, widestWidth)).takeIf { placedWidths.any { (tune, placed) -> tune in tunes && placed.engravedFor != null } }
                this.arrangement = arrangement
            }
        }
        fun unitsOf(placed: Placed) = (placed.widthPx / unitSize).toInt().coerceAtLeast(narrowestWidth)
        val shown = placedWidths.filterKeys { it in tunes }.values
        if (shown.any { it.engravedFor == awaitedWidth }) awaitedWidth = null
        shown.mapNotNull { placed -> placed.engravedFor?.let { it to unitsOf(placed) } }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .forEach { (engraved, units) -> placedFor[engraved] = units.min() }
        val placed = shown.minOfOrNull(::unitsOf)
        isGuessing = placed == null && lastWidth == null && !isSettled
        search?.let { current ->
            placedFor[current.probe]?.let(current::record)
            if (current.isDone) {
                search = null
                settleOn(current.fitting)
            }
        }
        val width = awaitedWidth ?: search?.probe ?: when {
            // A placement of another engraving than the one settled on is one the layout has not yet replaced, and one of the
            // text, whose height is not the staff's, may be in a column the staff is never given.
            isSettled -> minOf(settledWidth, shown.filter { it.engravedFor == settledWidth }.minOfOrNull(::unitsOf) ?: settledWidth)
                .also { settledWidth = it }
            placed == null -> lastWidth ?: narrowestWidth
            placed != lastWidth && placed in engravedWidths -> {
                val swing = engravedOrder.subList(engravedOrder.indexOf(placed), engravedOrder.size)
                search = boundarySearchOf(swing, placedFor)
                search?.probe ?: swing.min().also(::settleOn)
            }
            else -> placed
        }.coerceIn(narrowestWidth, maxOf(narrowestWidth, widestWidth))
        engravedWidths += width
        if (engravedOrder.lastOrNull() != width) engravedOrder += width
        lastWidth = width
        return width
    }

    private fun settleOn(width: Int) {
        settledWidth = width
        swingEndWidth = width
        isSettled = true
    }

    private data class Placed(val widthPx: Int, val engravedFor: Int?)
}

/** The page width the tunes of a song came to rest at, and whether by ending a swing ([NotationPlacement.isSettled]). */
data class PlacedNotationWidth(val width: Int, val isSettled: Boolean)
