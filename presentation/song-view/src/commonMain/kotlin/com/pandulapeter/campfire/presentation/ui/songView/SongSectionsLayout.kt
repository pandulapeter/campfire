/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.songView.model.CardKey
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import com.pandulapeter.campfire.presentation.ui.songView.model.UnitKey
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionPlacement
import com.pandulapeter.campfire.presentation.ui.songView.grid.DecidedGrid
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionGrid
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionMeasurements
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionMetrics
import com.pandulapeter.campfire.presentation.ui.songView.grid.SongGridSearch
import com.pandulapeter.campfire.presentation.ui.songView.grid.SongGridSpec
import com.pandulapeter.campfire.presentation.ui.songView.grid.arrange
import com.pandulapeter.campfire.presentation.ui.songView.grid.decide
import com.pandulapeter.campfire.presentation.ui.songView.grid.flowIntoPages
import com.pandulapeter.campfire.presentation.ui.songView.grid.flowIntoRows
import com.pandulapeter.campfire.presentation.ui.songView.grid.flowIntoStrip
import com.pandulapeter.campfire.presentation.ui.songView.grid.pageCount
import com.pandulapeter.campfire.presentation.ui.songView.grid.placeSections
import com.pandulapeter.campfire.presentation.ui.songView.grid.placeStrip
import com.pandulapeter.campfire.presentation.ui.songView.grid.sectionWidthsOf
import com.pandulapeter.campfire.presentation.ui.songView.grid.songRowsOf
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DividerDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE

/**
 * Flows its children (the song sections, followed by the cards the sections on one are drawn on) into columns, and
 * draws the dividers between rows of them.
 *
 * The sections are read across the columns, the way the systems of sheet music are, rather than filling the columns
 * top to bottom and sending the reader on to the top of the next one: they are packed into rows, so that a song that
 * needs to be scrolled never sends the reader back to the top of
 * the next column, since whatever has been scrolled past has been played. Every row gets as many columns as its own
 * sections fill, so a row of two sections is split in two wider columns rather than leaving a hole where a third one
 * would go, and the rows are chosen to take as few pages as possible, the first ones as full as they can be (see
 * [flowIntoRows]). A row of several columns is never taller
 * than [maxRowHeight], the whole of the screen, since the reader could not reach the top of its next column without
 * scrolling back past what was just played, and a section taller than the screen gets a row of its own - but up to
 * that its columns are as tall as they need, so a song that fits the screen in columns is laid out exactly
 * as it would be read top to bottom (see [flowIntoRows]). A section with lines that do not wrap - a staff of tablature
 * longer than a column - may have a row of its own as wide as those lines, where that makes the song shorter. The rows
 * are told apart by a divider drawn in the gap between them. A width with room for a single column is cut into pages
 * the same way, a pair of narrow sections side by side on one unless they are too uneven (see [flowIntoPages]); where nothing
 * is paged - the editor's Visual pane, a songbook - it is laid out as a plain column, without dividers.
 *
 * The [SectionGrid] is decided for the width the layout settles at ([extraWidth]), the columns themselves are laid
 * out in the width that is available right now, so that a layout that is still being resized keeps its sections
 * where they are and only lets them grow into the space as it arrives. Width it is about to lose (the dock's side panel
 * sliding in) is never used: the columns, centered in it, would sway out and back.
 *
 * A section glides to a new place ([sectionGlides]), followed by its first line of text: where it was placed before and
 * where it is placed now are measured in the lookahead pass, and the approach pass places it that far from its new place, the distance running
 * down to nothing, its size and content already the new ones. A single change glides every section that moved
 * ([glidesEveryMove]); a change that keeps coming only glides where the grid changes, since only that moves a section by
 * more than the frame's own change, and everything else is followed as it comes. The dividers between the rows glide
 * with them, and the cards grow and shrink with them ([SectionCards]). A tune's first rendering ([arrival]) is data
 * arriving, and the pass that lays it out places everything.
 *
 * The layout is measured on every frame of a navigation transition and of a window being resized, so what the search
 * finds is kept in [sectionMeasurements]: the intrinsic height of every section at every width it was asked about,
 * and the grid decided for the last settled width, which is the same on every frame of a transition.
 *
 * [onRowsPlaced] is handed where the scroll rests on each row (the bottom edge of its divider) and where each ends as they settle,
 * every time the layout is measured ahead, which is before any of them is animated to its place, along with the stops
 * the song is stepped through: its pages wherever the song is read in rows or pages and scrolls, however many
 * sections a column of them holds, or otherwise a stop above every section.
 *
 * Where the scroll comes to rest on those dividers ([rowViewportHeight]) and the song scrolls - where it is taller than
 * the screen, or is several rows - every row read across is followed by as much empty space as it leaves of the
 * viewport, so that a row is read with nothing but itself on the screen, and the last one can be brought to the top
 * like the others: the next row peeking in under one would be read as part of it, which is what the dividers are there
 * to prevent. A song of a single row that fits the screen gets none, since it is read whole. The sections are [sectionGap]
 * apart as the grid is decided, and as much as [SECTION_GAP] where a page has room left. The rest of that room stays
 * under a page of a song that scrolls, and is split above and below a song read whole, in what the screen shows between
 * [rowViewportTopPadding] and [rowViewportBottomPadding] (see [SectionGrid.arrange]).
 *
 * The layout is laid out in the song's direction (the `LocalLayoutDirection` [SongLyrics] provides it with), which
 * orders its columns, while the room at the end of [stepButtonRoom] is on the end edge of the screen around it,
 * [screenLayoutDirection].
 *
 * Where [turnsByColumn] and the song is stepped through, it is laid out as a strip of columns as tall as the screen
 * instead, wider than it, which scrolls sideways (see [flowIntoStrip], [placeStrip]); such a scroll hands it no width of
 * its own, so it is told the viewport's ([viewportWidth]). A song no longer stepped through so may be measured once more as
 * that scroll did, with no width, and then takes this one too.
 *
 * [lyricsLineHeight] is the height of one line of lyrics in pixels, at the size the song is drawn at, with half of what the
 * reader's Chord distance adds to a chorded line: twice it is the height of that, which the flows are handed as what the empty space of a column is counted in, and a unit
 * wraps a line more wherever a width makes it a line of lyrics taller than at the width that wraps nothing.
 */
@Composable
internal fun SongSectionsLayout(
    modifier: Modifier = Modifier,
    minColumnWidth: Dp,
    narrowColumnWidth: Dp,
    maxColumnWidth: Dp,
    columnGap: Dp,
    sectionGap: Dp,
    rowGap: Dp,
    availableHeight: Dp,
    maxRowHeight: Dp,
    rowViewportHeight: () -> Dp,
    rowViewportTopPadding: Dp,
    rowViewportBottomPadding: Dp,
    stepButtonRoom: StepButtonRoom,
    screenLayoutDirection: LayoutDirection,
    extraWidth: Dp,
    units: SongUnits,
    unitKeys: List<UnitKey>,
    cardKeys: List<CardKey>,
    cardPadding: Dp,
    canCutSections: Boolean,
    isSingleColumn: Boolean,
    turnsByColumn: Boolean,
    viewportWidth: Dp,
    sectionGlides: SectionGlides?,
    glidesEveryMove: Boolean,
    arrival: Any?,
    sectionMeasurements: SectionMeasurements,
    lyricsLineHeight: Int,
    centeringHold: ColumnCenteringHold?,
    onRowsPlaced: (SongRows) -> Unit,
    content: @Composable () -> Unit,
) {
    // Read in composition, so that a theme cross-fade draws the dividers again in its new color.
    val dividerColor = DividerDefaults.color
    // State rather than a plain field: a measure that moves the tops without changing the layout's size (a centering
    // hold released, a fold elsewhere in the row) does not otherwise draw this node again.
    val dividerTops = remember { mutableStateOf(emptyList<Int>()) }
    Layout(
        modifier = modifier.drawWithContent {
            // After the content, so that the dividers stay over the cards and the sections, their layers included.
            drawContent()
            val thickness = DividerDefaults.Thickness.toPx()
            val dividerHeight = DividerDefaults.Thickness.roundToPx()
            dividerTops.value.forEachIndexed { index, top ->
                // Through the middle of a divider of the rounded thickness centred on the top. It spans the whole width
                // rather than the rows, which are as wide as the text size makes the columns, and is never scaled with them:
                // a divider that grew and shrank with a pinch would read as part of the song rather than as the page's own.
                val glide = sectionGlides?.offsetOf(DividerKey(index))?.y ?: 0
                val y = top + glide - dividerHeight / 2 + thickness / 2
                drawLine(color = dividerColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = thickness)
            }
        },
        content = content,
    ) { allMeasurables, constraints ->
        val unitCount = units.unitSections.size
        val measurables = allMeasurables.take(unitCount)
        val liveWidth = if (turnsByColumn || !constraints.hasBoundedWidth) viewportWidth.roundToPx() else constraints.maxWidth
        val settledWidth = liveWidth + extraWidth.roundToPx()
        val width = if (turnsByColumn || !constraints.hasBoundedWidth) liveWidth else minOf(liveWidth, settledWidth)
        val columnGapPx = columnGap.roundToPx()
        val sectionGapPx = sectionGap.roundToPx()
        val rowGapPx = rowGap.roundToPx()
        val availableHeightPx = if (availableHeight.isSpecified) availableHeight.roundToPx() else 0
        val endInsetPx = stepButtonRoom.atEnd.roundToPx()
        // What is left of both rounded as one, or a song read whole could be a pixel taller than the page and scroll by it.
        val bottomInsetPx = if (availableHeight.isSpecified) (availableHeight + stepButtonRoom.atBottom).roundToPx() - availableHeightPx else 0
        // The measurables are only valid inside the pass that hands them over, so the search is built anew on every one.
        val search = SongGridSearch(
            units = units,
            metrics = MeasuredSections(sectionMeasurements, measurables),
            spec = SongGridSpec(
                minColumnWidth = minColumnWidth.roundToPx(),
                narrowColumnWidth = narrowColumnWidth.roundToPx(),
                maxColumnWidth = maxColumnWidth.roundToPx(),
                columnGap = columnGapPx,
                sectionGap = sectionGapPx,
                rowGap = rowGapPx,
                availableHeight = availableHeightPx,
                maxRowHeight = if (maxRowHeight.isSpecified && maxRowHeight > 0.dp) maxRowHeight.roundToPx() else Int.MAX_VALUE,
                endInset = endInsetPx,
                bottomInset = bottomInsetPx,
                keepsInsets = stepButtonRoom.isKept,
                cardPadding = cardPadding.roundToPx(),
                lyricsLineHeight = lyricsLineHeight,
                canCutSections = canCutSections,
                isSingleColumn = isSingleColumn,
                turnsByColumn = turnsByColumn,
            ),
        )
        val decidedGrid = sectionMeasurements.grid(search.gridKey(settledWidth)) { search.decide(settledWidth) }
        val (grid, isInset) = decidedGrid
        val roomUnder = if (isInset) bottomInsetPx else 0
        val layoutWidth = if (isInset) (width - endInsetPx).coerceAtLeast(0) else width
        val widths = search.sectionWidthsOf(decidedGrid, layoutWidth)
        val placeables = measurables.mapIndexed { index, measurable ->
            val unitWidth = widths.unitWidths[index]
            measurable.measure(Constraints(minWidth = unitWidth, maxWidth = unitWidth, maxHeight = constraints.maxHeight))
        }
        val unitHeights = IntArray(placeables.size) { placeables[it].height }
        // The height a divider takes between the rows, which decides the room of the last row and where a scroll rests.
        val dividerHeight = if (grid.pageCount > 1) DividerDefaults.Thickness.roundToPx() else 0
        val placement = placeSections(
            grid = grid,
            widths = widths,
            unitHeights = unitHeights,
            dividerHeight = dividerHeight,
            units = units,
            piecePadding = search.piecePadding,
            width = width,
            layoutWidth = layoutWidth,
            isInset = isInset,
            endInsetPx = endInsetPx,
            columnGapPx = columnGapPx,
            sectionGapPx = sectionGapPx,
            rowGapPx = rowGapPx,
            availableHeightPx = if (isInset) availableHeightPx else availableHeightPx + bottomInsetPx,
            rowViewportHeight = rowViewportHeight().takeIf { it.isSpecified }?.roundToPx(),
            rowViewportTopPaddingPx = rowViewportTopPadding.roundToPx(),
            rowViewportBottomPaddingPx = rowViewportBottomPadding.roundToPx() + roomUnder,
            layoutDirection = layoutDirection,
            isInsetAtLeft = screenLayoutDirection == LayoutDirection.Rtl,
            maxExtraSectionGapPx = (SECTION_GAP.roundToPx() - sectionGapPx).coerceAtLeast(0),
            heldSpreads = centeringHold?.heldSpreads(grid.columnCounts, grid.joinsPrevious),
            heldPageShifts = centeringHold?.heldPageShifts(grid.columnCounts, grid.joinsPrevious),
        )
        val arrangement = placement.arrangement
        val positions = placement.positions
        val cards = placement.cards
        if (isLookingAhead && centeringHold != null && !centeringHold.isHolding) {
            centeringHold.spreads = arrangement.columnSpreads
            centeringHold.pageShifts = arrangement.pageShifts
            centeringHold.columnCounts = grid.columnCounts
            centeringHold.joinsPrevious = grid.joinsPrevious
        }
        // The approach pass places the sections where their glides have got to, which is not where a scroll comes to
        // rest: a fold toggled a moment before a fling would otherwise have it snap to a divider still moving.
        // What is reported is the bottom edge of each divider, so a scroll resting there has the divider just above it.
        if (isLookingAhead) {
            onRowsPlaced(
                songRowsOf(
                    grid = grid,
                    units = units,
                    placement = placement,
                    unitHeights = unitHeights,
                    dividerHeight = dividerHeight,
                    fadePx = EDGE_FADE_SIZE.roundToPx(),
                    layoutDirection = layoutDirection,
                ).copy(roomUnder = roomUnder, isReadWhole = decidedGrid.isReadWhole),
            )
        }
        val cardPlaceables = cards.map { (card, bounds) -> allMeasurables[unitCount + card].measure(cardConstraints(bounds.width, bounds.height)) }
        val dividerTopsNow = arrangement.dividerTops.take((grid.pageCount - 1).coerceAtLeast(0))
        if (isLookingAhead && sectionGlides != null) {
            sectionGlides.followPlacement(
                unitKeys = unitKeys,
                cardKeys = cardKeys,
                grid = decidedGrid,
                placement = placement,
                placeables = placeables,
                dividerTops = dividerTopsNow,
                glidesEveryMove = glidesEveryMove,
                arrival = arrival,
                isRightToLeft = layoutDirection == LayoutDirection.Rtl,
            )
        }
        layout(placement.width, (arrangement.height + roomUnder).coerceIn(constraints.minHeight, constraints.maxHeight)) {
            // Read while placing, so that a glide only places the sections again on every frame it runs.
            fun glideOf(key: Any) = if (isLookingAhead || sectionGlides == null) IntOffset.Zero else sectionGlides.offsetOf(key)
            cardPlaceables.forEachIndexed { index, placeable ->
                val (card, bounds) = cards[index]
                placeable.place(bounds.topLeft + glideOf(cardKeys[card]), zIndex = CARD_Z_INDEX)
            }
            placeables.forEachIndexed { index, placeable ->
                val position = positions[index] + glideOf(unitKeys[index])
                placeable.place(position)
            }
            // Where they settle: the drawing adds how far each still has to glide.
            if (!isLookingAhead) dividerTops.value = dividerTopsNow
        }
    }
}

/** The [measurables] of one layout pass, measured no more often than [measurements] has to. */
private class MeasuredSections(private val measurements: SectionMeasurements, private val measurables: List<Measurable>) : SectionMetrics {
    override fun height(index: Int, width: Int) = measurements.height(index = index, width = width, measurable = measurables[index])
    override fun minWidth(index: Int) = measurements.minWidth(index, measurables[index]::minIntrinsicWidth)
    override fun maxWidth(index: Int) = measurements.maxWidth(index, measurables[index]::maxIntrinsicWidth)
}

/**
 * Hands the glides where the [placement] has the chunks of [unitKeys] ([placeables]), the cards, and the dividers at
 * [dividerTops] now, and how large the cards are.
 */
private fun SectionGlides.followPlacement(
    unitKeys: List<UnitKey>,
    cardKeys: List<CardKey>,
    grid: DecidedGrid,
    placement: SectionPlacement,
    placeables: List<Placeable>,
    dividerTops: List<Int>,
    glidesEveryMove: Boolean,
    arrival: Any?,
    isRightToLeft: Boolean,
) {
    val cards = placement.cards
    val unitCount = unitKeys.size
    val count = unitCount + cards.size + dividerTops.size
    follow(
        keys = unitKeys + cards.map { cardKeys[it.first] } + dividerTops.indices.map(::DividerKey),
        grid = grid,
        // A chunk is followed by its first line of text rather than by its top, so that a line whose chords come
        // or go, growing or shrinking above its lyrics, glides its words from where they were rather than sending
        // them a chord's height off first. One read from the right is followed by its right edge, which its words are at
        // however wide it is.
        positions = Array(count) {
            when {
                it < unitCount -> placement.positions[it] + IntOffset(if (isRightToLeft) placeables[it].width else 0, placeables[it][FirstBaseline].takeIf { baseline -> baseline != AlignmentLine.Unspecified } ?: 0)
                it < unitCount + cards.size -> cards[it - unitCount].second.topLeft
                else -> IntOffset(0, dividerTops[it - unitCount - cards.size])
            }
        },
        sizes = List(count) { cards.getOrNull(it - unitCount)?.second?.size },
        glidesEveryMove = glidesEveryMove,
        arrival = arrival,
    )
}

/** What the divider over the row after the [index]-th one glides by, among the keys of the sections' glides. */
private data class DividerKey(val index: Int)

/** Where the cards are drawn: under every chunk, those holding a picture included. */
internal const val CARD_Z_INDEX = -2f
