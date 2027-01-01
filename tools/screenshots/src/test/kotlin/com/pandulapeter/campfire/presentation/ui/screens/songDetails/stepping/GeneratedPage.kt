/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.heightBetween
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionMetrics
import com.pandulapeter.campfire.presentation.ui.songView.grid.SongGridSearch
import com.pandulapeter.campfire.presentation.ui.songView.grid.SongGridSpec
import com.pandulapeter.campfire.presentation.ui.songView.grid.decide
import com.pandulapeter.campfire.presentation.ui.songView.grid.placeSections
import com.pandulapeter.campfire.presentation.ui.songView.grid.sectionWidthsOf
import com.pandulapeter.campfire.presentation.ui.songView.grid.songRowsOf
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * A line of a made-up song: how wide each of its [words] is at a text size of one, and which of them have a chord, over
 * whose rows alone there is a row more. A staff of tablature is one word of seven rows, which wraps nowhere.
 */
internal data class GeneratedLine(val words: List<Int>, val chords: Set<Int>, val isTab: Boolean) {

    /**
     * How many rows high the line is in a column [width] wide at [fontScale]: no fewer the narrower that is, but for the
     * chords of two rows coming to stand over one.
     */
    fun rowsAt(width: Int, fontScale: Float): Int {
        if (isTab) return TAB_ROWS
        var chordedRow = -1
        var chordedRowCount = 0
        var row = 0
        var end = 0
        words.forEachIndexed { index, word ->
            if (index > 0 && ((end + word) * fontScale).roundToInt() > width) {
                row++
                end = 0
            }
            end += word
            if (index in chords && chordedRow != row) {
                chordedRow = row
                chordedRowCount++
            }
        }
        return row + 1 + chordedRowCount
    }
}

/** How a song is shown: the room of its page, the text size, and the way it is read. */
internal data class GeneratedSetup(
    val width: Int,
    val height: Int,
    val fontScale: Float,
    val turnsByColumn: Boolean,
    val isContinuous: Boolean,
    val isFullscreen: Boolean,
    /** Whether the buttons are there whatever the song is, as in a setlist or beside a backing's button. */
    val keepsButtons: Boolean,
    /** What the paddings of the page are off a whole pixel by, as at a fractional density. */
    val paddingFraction: Float,
)

/** Every third song has nothing but lines shorter than a narrow column. */
internal fun generatedSections(random: Random, widest: Int = if (random.nextInt(3) == 0) random.nextInt(60, 280) else 620): List<List<GeneratedLine>> = List(random.nextInt(1, 12)) {
    val isTab = widest > 500 && random.nextInt(10) == 0
    List(if (random.nextInt(6) == 0) random.nextInt(12, 50) else random.nextInt(1, 9)) {
        // One word may be most of the line, as a few are in a narrow column.
        val cuts = List(WORDS - 1) { random.nextInt(1, 100) }.sorted()
        val width = if (isTab) 500 else random.nextInt(40, widest)
        val words = if (isTab) listOf(width) else (listOf(0) + cuts + 100).map { it * width / 100 }.zipWithNext { start, end -> end - start }
        GeneratedLine(words = words, chords = if (isTab || random.nextBoolean()) emptySet() else words.indices.filter { random.nextInt(3) == 0 }.toSet(), isTab = isTab)
    }
}

/** A window as low as a few lines is left out: with half a line to a page nothing can be shown whole. */
internal fun generatedSetup(random: Random, isContinuous: Boolean = random.nextInt(5) == 0): GeneratedSetup {
    val fontScale = random.nextInt(7, 21) / 10f
    return GeneratedSetup(
        width = random.nextInt(320, 1_600),
        height = random.nextInt(100 + (LEAST_LINES * LINE_HEIGHT * fontScale).roundToInt(), 1_100),
        fontScale = fontScale,
        turnsByColumn = !isContinuous && random.nextBoolean(),
        isContinuous = isContinuous,
        isFullscreen = random.nextBoolean(),
        keepsButtons = random.nextInt(3) == 0,
        paddingFraction = random.nextInt(-4, 5) / 10f,
    )
}

/**
 * A made-up song laid out by the app's own search and placement as its page has them, without text to measure: a line is as
 * wide as it says and wraps by its width. What the layout reports is what the song is stepped, flung, and reflowed by.
 */
internal class GeneratedPage(sections: List<List<GeneratedLine>>, val setup: GeneratedSetup, leastColumnWidth: Int = 144) {

    val rows: SongRows
    val maxValue: Int
    val window: ReadingWindow

    /** Whether the song leaves the step buttons their room. */
    val hasButtonRoom: Boolean

    /** How many places the song is stepped through. */
    val stopCount get() = if (maxValue == 0) 1 else rows.stepOffsets.size

    /** The columns every line stands in, and whether any wraps there. */
    val columns: List<Pair<Int, Int>>
    val isWrapping: Boolean

    /** How long the screen is the way the song scrolls. */
    val viewport: Int

    init {
        val lines = sections.flatten()
        val lineHeight = (LINE_HEIGHT * setup.fontScale).roundToInt()
        val density = Density(1f)
        val top = (TOP_PADDING + setup.paddingFraction).dp
        val bottom = (PAGE_PADDING + setup.paddingFraction).dp
        val topPadding = with(density) { top.roundToPx() }
        val bottomPadding = with(density) { bottom.roundToPx() }
        val stepRow = if (setup.turnsByColumn && !setup.isFullscreen) STEP_ROW else 0.dp
        val pageHeight = with(density) { heightBetween(setup.height.toDp(), top, bottom) }
        val width = setup.width - 2 * PAGE_PADDING
        val availableHeight = if (setup.isContinuous) 0 else with(density) { (pageHeight - stepRow).roundToPx() }
        val bottomInset = if (setup.isContinuous) 0 else with(density) { pageHeight.roundToPx() } - availableHeight
        val units = unitsOf(sections)
        val metrics = object : SectionMetrics {
            override fun height(index: Int, width: Int) = lines[index].rowsAt(width, setup.fontScale) * lineHeight
            override fun minWidth(index: Int) = lines[index].let { line -> if (line.isTab) minOf(maxWidth(index), width) else (line.words.max() * setup.fontScale).roundToInt() }
            override fun maxWidth(index: Int) = (lines[index].words.sum() * setup.fontScale).roundToInt()
        }
        val endInset = if (setup.turnsByColumn || setup.isFullscreen) 0 else END_INSET
        val search = SongGridSearch(
            units = units,
            metrics = metrics,
            spec = SongGridSpec(
                minColumnWidth = (384 * setup.fontScale).roundToInt(),
                narrowColumnWidth = (288 * setup.fontScale).roundToInt(),
                leastColumnWidth = (leastColumnWidth * setup.fontScale).roundToInt(),
                maxColumnWidth = (560 * setup.fontScale).roundToInt(),
                columnGap = GAP,
                sectionGap = if (setup.isContinuous) GAP else GAP / 2,
                rowGap = GAP,
                availableHeight = availableHeight,
                maxRowHeight = if (availableHeight > 0) availableHeight else Int.MAX_VALUE,
                endInset = endInset,
                bottomInset = bottomInset,
                keepsInsets = setup.isContinuous || setup.keepsButtons,
                cardPadding = 0,
                lyricsLineHeight = lineHeight,
                canCutSections = true,
                isSingleColumn = setup.isContinuous,
                turnsByColumn = setup.turnsByColumn,
            ),
        )
        val decided = search.decide(width)
        val (grid, isInset) = decided
        hasButtonRoom = isInset
        columns = grid.rows.zip(grid.columns)
        val roomUnder = if (isInset) bottomInset else 0
        val layoutWidth = if (isInset) width - endInset else width
        val widths = search.sectionWidthsOf(decided, layoutWidth)
        val heights = IntArray(lines.size) { metrics.height(it, widths.unitWidths[it]) }
        isWrapping = lines.indices.any { !lines[it].isTab && metrics.maxWidth(it) > widths.unitWidths[it] }
        val dividerHeight = if (grid.pageCount > 1) 1 else 0
        val placement = placeSections(
            grid = grid,
            widths = widths,
            unitHeights = heights,
            dividerHeight = dividerHeight,
            units = units,
            piecePadding = search.piecePadding,
            width = width,
            layoutWidth = layoutWidth,
            isInset = isInset,
            endInsetPx = endInset,
            columnGapPx = GAP,
            sectionGapPx = if (setup.isContinuous) GAP else GAP / 2,
            rowGapPx = GAP,
            availableHeightPx = availableHeight + bottomInset - roomUnder,
            rowViewportHeight = setup.height.takeUnless { setup.isContinuous },
            rowViewportTopPaddingPx = topPadding,
            rowViewportBottomPaddingPx = bottomPadding + roomUnder,
            layoutDirection = LayoutDirection.Ltr,
            isInsetAtLeft = false,
            maxExtraSectionGapPx = GAP / 2,
            heldSpreads = null,
            heldPageShifts = null,
        )
        rows = songRowsOf(grid, units, placement, heights, dividerHeight, FADE, LayoutDirection.Ltr).copy(roomUnder = roomUnder, isReadWhole = decided.isReadWhole).belowPadding(topPadding)
        val downWindow = ReadingWindow(top = FADE, bottom = 0, end = PAGE_PADDING, overlap = 2 * lineHeight)
        window = (if (rows.isAcross) downWindow.across(sides = 2 * PAGE_PADDING) else downWindow).above(rows)
        viewport = if (rows.isAcross) setup.width else setup.height
        val extent = if (rows.isAcross) placement.width + 2 * PAGE_PADDING else topPadding + placement.arrangement.height + roomUnder + bottomPadding
        maxValue = (extent - viewport).coerceAtLeast(0)
    }

    fun next(scroll: Int) = nextStepTarget(scroll, rows, viewport, window, maxValue)

    fun previous(scroll: Int) = previousStepTarget(scroll, rows, viewport, window, maxValue)

    fun restsOnTheWayOn() = generateSequence(0, ::next).take(MOST_STEPS).toList()

    fun restsOnTheWayBack() = generateSequence(maxValue, ::previous).take(MOST_STEPS).toList()

    fun rests() = (restsOnTheWayOn() + restsOnTheWayBack()).distinct()

    /** Whether the song scrolled to [scroll] rests on a stop. The end of a song in pages is up to a few pixels past its last one, which is the same place to its reader. */
    fun isStop(scroll: Int): Boolean {
        val reach = if (scroll == maxValue && !setup.isContinuous) window.end else 1
        return (rows.stepOffsets + 0).any { scroll - it.coerceAtLeast(0) in 0..reach }
    }

    /** Whether all of [piece] can be read at [scroll]: clear of the bars, and of the top edge's fade, which covers only what is scrolled past the row's top. */
    fun isWhole(piece: SongPiece, scroll: Int) = piece.start >= scroll + minOf(window.top, rows.scrolledIntoRow(scroll)) - ROUNDING && piece.end <= endOfView(scroll) + ROUNDING

    fun isPartlyInView(piece: SongPiece, scroll: Int) = piece.end > scroll + window.end && piece.start < endOfView(scroll)

    private fun endOfView(scroll: Int) = scroll + viewport - window.bottom - window.sides

    fun isTooTall(piece: SongPiece) = piece.end - piece.start > window.visibleHeight(viewport)

    /** Where a fling that would end at [scroll] leaves the song. */
    fun settled(scroll: Int) = settledScrollTarget(scroll, rows, viewport, window, maxValue)

    fun anchorAt(scroll: Int) = checkNotNull(readingAnchorOf(scroll, rows, window.top))

    /** The line the reader at [anchor] is at, wherever this layout has it, null above the song's first. */
    fun pieceOf(anchor: ReadingAnchor) = anchor.line?.let { line -> rows.pieces.single { it.section == line.section && it.items.first == line.item } }

    /** Where the reader at [anchor] is put in this layout. */
    fun placeOf(anchor: ReadingAnchor) = settled(checkNotNull(anchoredScrollOffset(anchor, rows, viewport, Int.MAX_VALUE, window)).coerceAtMost(maxValue))

    override fun toString() = "$setup scrolling ${if (rows.isAcross) "across" else "down"} to $maxValue with stops at ${rows.stepOffsets}"

    private fun unitsOf(sections: List<List<GeneratedLine>>): SongUnits {
        val starts = sections.runningFold(0) { start, section -> start + section.size }
        val count = starts.last()
        return SongUnits(
            sectionStarts = starts.toIntArray(),
            unitSections = sections.flatMapIndexed { section, lines -> lines.map { section } }.toIntArray(),
            itemRanges = sections.flatMap { lines -> lines.indices.map { it..it } },
            isCuttableBefore = BooleanArray(count) { it !in starts },
            lineCount = IntArray(count) { 1 },
            isStanzaBreakBefore = BooleanArray(count),
            cardStarts = IntArray(sections.size) { -1 },
            cardCount = 0,
        )
    }

    private companion object {
        const val GAP = 16
        const val FADE = 24
        const val PAGE_PADDING = 8
        const val TOP_PADDING = 5
        val STEP_ROW = 56.dp
        const val END_INSET = 56
        const val ROUNDING = 2
        const val MOST_STEPS = 1_000
    }
}

private const val LINE_HEIGHT = 24
private const val TAB_ROWS = 7
private const val WORDS = 6
private const val LEAST_LINES = 5
