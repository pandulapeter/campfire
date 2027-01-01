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

import com.pandulapeter.campfire.presentation.ui.songView.SongSectionsLayout
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import com.pandulapeter.campfire.presentation.ui.rendering.MAX_CUT_SECTION_COUNT
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/** What the search knows of a unit of the song: its size at the reader's own text size, measured once and kept. */
internal interface SectionMetrics {

    /** The height of the unit at [index] laid out [width] wide. */
    fun height(index: Int, width: Int): Int

    /** The narrowest the unit at [index] can be laid out without breaking a line that does not wrap. */
    fun minWidth(index: Int): Int

    /** The width of the widest line of the unit at [index], unwrapped. */
    fun maxWidth(index: Int): Int
}

/**
 * Searches the grid [SongSectionsLayout] lays the [units] of a song out in, from the [metrics] of every unit and the
 * dimensions of the [spec], without a measurement pass of its own.
 *
 * The columns are made as wide (and therefore as few) as possible while the whole song still fits into
 * [availableHeight] so that the lyrics wrap as little as they can and the vertical space is actually used: a song
 * that needs three columns is not squeezed into five just because the window is wide enough for five. That is the
 * fewest columns that fit the song in a single row, wherever some number of them does, rather than fewer that fit it in
 * rows stepped through one at a time (see [searchColumnCount]). Songs that do not fit no matter what get as many
 * columns as the width allows in each row. Column widths stay between
 * [minColumnWidth] and [maxColumnWidth] and the whole block is centered, so a short
 * song does not end up as one screen-wide column of short lines; only a song with a line of lyrics wider than that gets
 * columns as wide as the line wherever the width has the room, up to half as wide again ([WIDEST_COLUMN_WIDTH_PERCENT]), so that a line
 * is never wrapped beside empty space it would have fitted. Within it a row narrower than the widest one is
 * centered too, a row of a single column included.
 *
 * What it places are the chunks of [units]: every section whole, or as the chunks it may be cut into, which follow each
 * other in one cell unless the grid cuts between them. Where the song is not read whole in a single row with its
 * sections whole and [canCutSections], it is flowed like a magazine instead, every column filled down to the screen and
 * a section running on into the next column or row (see [flowLikeAMagazine]). Of every number of columns the width
 * allows, and of the sections whole, the layout taken is the one of the fewest pages and then of the lowest score (see
 * [LayoutScoring]), the sections whole keeping a full tie and the most columns the rest. The cards of the sections
 * drawn on one are placed here, one behind every piece, from as many as each section could be cut into ([cardKeys]).
 *
 * A song that is stepped through all the same may be set in columns narrower than [minColumnWidth], down to
 * [narrowColumnWidth], wherever its lines mostly fit them and that takes a page away, or nearly all of them do beside
 * a single readable column - read without stepping at all where the fewest of them hold it in one row (see [withNarrowColumns]). A
 * song of shorter lines still may be set in columns as narrow as its widest line, down to [leastColumnWidth], which wrap
 * nothing, and only where they take yet another page or step away. The text is always set at the reader's own
 * size: a song set smaller to save a page could only be fitted once a change held still, at two or three more layouts
 * a frame, and would then rearrange itself after the reader had stopped.
 *
 * The candidate column counts are evaluated with the sections' intrinsic heights (they are only measured once, with
 * the width that won), starting from a single column and jumping straight to the smallest count that could possibly
 * fit whenever the current one does not, and a window with room for a single column asks for none of them, since it
 * is paged instead or, where it is not, is the same grid whatever the heights are.
 *
 * Whether the song is read whole, and what it leaves to the buttons that step through it otherwise, is [decide]'s.
 *
 * Where the song is [SongGridSpec.turnsByColumn] and would be stepped through, it is set as a strip instead (see
 * [flowIntoStrip]): as many columns on screen as the width has room for, each the height of the screen, the strip
 * running on past the end edge, laid out as a scrolling song is, clear of the buttons and of a column gap at its reading
 * end, which it is faded out over. A song with something too tall
 * for a column and impossible to cut is paged as before.
 */
internal class SongGridSearch(
    val units: SongUnits,
    val metrics: SectionMetrics,
    val spec: SongGridSpec,
) {
    private val unitCount = units.unitSections.size
    private val sectionCount = units.sectionStarts.size - 1
    private val columnGapPx = spec.columnGap
    private val sectionGapPx = spec.sectionGap
    private val rowGapPx = spec.rowGap
    private val availableHeightPx = spec.availableHeight
    private val maxRowHeightPx = spec.maxRowHeight
    val piecePadding = IntArray(sectionCount) { if (units.cardStarts[it] >= 0) spec.cardPadding else 0 }
    private val lineHeightPx = 2 * spec.lyricsLineHeight
    private val isPagedBySections = spec.isSingleColumn

    // Never the editor's Visual pane, nor a songbook.
    private val canCutSections = spec.canCutSections && units.writtenSectionCount <= MAX_CUT_SECTION_COUNT
    private fun widthColumnCountFor(totalWidth: Int) = if (isPagedBySections) {
        1
    } else {
        ((totalWidth + columnGapPx) / (spec.minColumnWidth + columnGapPx)).coerceAtLeast(1)
    }
    // Columns narrower than a readable one are only ever set where a song is cut into pages, since that is where they
    // can save one.
    private fun narrowColumnCountFor(totalWidth: Int) = if (isPagedBySections || !canCutSections) {
        widthColumnCountFor(totalWidth)
    } else {
        maxOf(widthColumnCountFor(totalWidth), (totalWidth + columnGapPx) / (spec.narrowColumnWidth + columnGapPx))
    }

    // How many columns there is room for where they may be as narrow as the song's widest line. The first section that needs
    // a narrow column ends the search for it, so a song of longer lines is not measured for this. The notice of a song cut
    // short is a sentence, which wraps as one does.
    private fun unwrappedColumnCountFor(totalWidth: Int): Int {
        val narrowColumnCount = narrowColumnCountFor(totalWidth)
        if (isPagedBySections || !canCutSections) return narrowColumnCount
        return maxOf(narrowColumnCount, (totalWidth + columnGapPx) / (unwrappedColumnWidthPx + columnGapPx))
    }
    private val unwrappedColumnWidthPx by lazy(LazyThreadSafetyMode.NONE) {
        var widest = spec.leastColumnWidth
        for (unit in 0 until units.sectionStarts[units.writtenSectionCount]) {
            if (units.isDrawn(units.unitSections[unit])) widest = spec.narrowColumnWidth
            if (widest >= spec.narrowColumnWidth) break
            widest = maxOf(widest, maxWidthOf(unit))
        }
        minOf(widest, spec.narrowColumnWidth)
    }
    private fun columnWidthFor(totalWidth: Int, columnCount: Int): Int {
        val share = ((totalWidth - columnGapPx * (columnCount - 1)) / columnCount).coerceAtLeast(0)
        // The song's own limit is only asked for by a share past the readable one, since it takes the width of every line.
        return if (share <= spec.maxColumnWidth) share else share.coerceAtMost(maxColumnWidthPx)
    }
    private fun unitsOf(section: Int) = units.sectionStarts[section] until units.sectionStarts[section + 1]
    fun maxWidthOf(unit: Int) = metrics.maxWidth(unit)

    // The widest a column of this song may be: the widest readable one, or as wide as the song's widest line of lyrics
    // where that is wider, so that shrinking the text brings a long line onto one row rather than narrowing the column
    // with it. Never past half as wide again, some hundred letters, past which a line is prose and wraps like it (a song
    // pasted without its line breaks is one line), and never where nothing is cut either (the editor's Visual pane, a
    // songbook): a column there would move sideways as its longest line is typed.
    private val maxColumnWidthPx by lazy(LazyThreadSafetyMode.NONE) {
        if (!canCutSections) {
            spec.maxColumnWidth
        } else {
            val widestLine = (0 until unitCount).maxOfOrNull { if (units.lineCount[it] > 0) maxWidthOf(it) else 0 } ?: 0
            widestLine.coerceIn(spec.maxColumnWidth, spec.maxColumnWidth * WIDEST_COLUMN_WIDTH_PERCENT / 100)
        }
    }

    // Asked for by every unit of a section at every width tried, so each is worked out once, when first asked for: over
    // the section's units every time, a section of a whole song would cost its length squared.
    private val sectionMaxWidths = arrayOfNulls<Int>(sectionCount)
    private val sectionMinWidths = arrayOfNulls<Int>(sectionCount)
    fun sectionMaxWidthOf(section: Int) =
        sectionMaxWidths[section] ?: unitsOf(section).maxOf(::maxWidthOf).also { sectionMaxWidths[section] = it }
    private fun sectionMinWidthOf(section: Int) =
        sectionMinWidths[section] ?: unitsOf(section).maxOf(metrics::minWidth).also { sectionMinWidths[section] = it }

    // A card is as wide as its widest line, up to the width of its column, so that a short chorus does not stretch a wide
    // empty surface across the column, and every chunk of it is laid out at that width, so that its pieces are as wide
    // as each other. A line that is wider still wraps at the column.
    fun unitWidthFor(unit: Int, columnWidth: Int): Int {
        val section = units.unitSections[unit]
        if (units.cardStarts[section] < 0) return columnWidth
        return minOf(columnWidth, sectionMaxWidthOf(section))
    }

    // The width of a row the section has to itself, or null where that would be no
    // wider than a column: a section can be narrower than its minimum intrinsic width only by breaking the lines that
    // do not wrap (a staff of tablature, the bars of a grid), while everything else in it wraps as a column's would.
    private fun wideWidthFor(section: Int, totalWidth: Int) = sectionMinWidthOf(section)
        .takeIf { it > maxColumnWidthPx && totalWidth > maxColumnWidthPx }
        ?.let { minOf(it, totalWidth) }

    // A section is narrow where every line of it fits half the column without wrapping, so that setting it beside
    // another costs it nothing. A change of tempo or time is never one: it says how what is under it is played, so
    // nothing stands beside it.
    private fun isNarrowSection(section: Int, halfColumnWidth: Int) = !units.isTiming(section) && sectionMaxWidthOf(section) <= halfColumnWidth

    // A wide row is a single column in which every section is as wide as it needs: the ones whose lines do not wrap as
    // wide as those lines, and the rest as wide as a single column, so that what wraps is not read in lines longer
    // than a column's because a staff of tablature shares the row.
    fun SectionGrid.columnWidthOf(unit: Int, totalWidth: Int) = when {
        isStrip -> stripColumnWidthOf(unit, totalWidth - columnGapPx, stripColumns)
        wideRows[rows[unit]] -> wideWidthFor(units.unitSections[unit], totalWidth) ?: columnWidthFor(totalWidth, 1)
        else -> columnWidthFor(totalWidth, columnCounts[rows[unit]])
    }

    // A column of a strip holding a section whose lines do not wrap - a staff of tablature - is as wide as those lines,
    // up to the screen less a gap, so a step slides the strip by that column's own width rather than breaking the staff.
    private fun stripColumnWidthOf(unit: Int, totalWidth: Int, columnCount: Int) = maxOf(
        columnWidthFor(totalWidth, columnCount),
        sectionMinWidthOf(units.unitSections[unit]).coerceAtMost(totalWidth - columnGapPx),
    )

    // A row a line wraps onto counts twice where it holds a chord, as its row of chords is another. A line no wider than
    // its column wraps nothing, which is what most lines are, and is not measured again to find that out.
    private fun wrappedLinesOf(unit: Int, columnWidth: Int): Int {
        if (units.lineCount[unit] == 0 || spec.lyricsLineHeight <= 0) return 0
        val width = unitWidthFor(unit, columnWidth)
        val maxWidth = maxWidthOf(unit)
        if (maxWidth <= width) return 0
        val wrappedHeight = metrics.height(unit, width)
        val unwrappedHeight = metrics.height(unit, maxWidth)
        return ((wrappedHeight - unwrappedHeight).toFloat() / spec.lyricsLineHeight).roundToInt().coerceAtLeast(0)
    }

    // Whether columns of the width break next to none of the song's lines, and no staff or grid at all, and draw every
    // picture and tune at its full width.
    private fun breaksNextToNothingAt(columnWidth: Int) =
        (0 until sectionCount).all { (if (units.isDrawn(it)) sectionMaxWidthOf(it) else sectionMinWidthOf(it)) <= columnWidth } &&
        fitsNarrowColumns(units.lineCount, SPARE_WRAPPING_SHARE) { wrappedLinesOf(it, columnWidth) }

    fun gridKey(settledWidth: Int) = SectionGridKey(
        settledWidth = settledWidth,
        availableHeight = availableHeightPx,
        maxRowHeight = maxRowHeightPx,
        narrowColumnCount = narrowColumnCountFor(settledWidth).coerceAtMost(maxOf(1, unitCount)),
        endInset = spec.endInset,
        bottomInset = spec.bottomInset,
        keepsInsets = spec.keepsInsets,
        turnsByColumn = spec.turnsByColumn,
    )

    // The grid of the whole song, [totalWidth] wide. A change of tempo or time is a line where it stands, laid out as any
    // other section is, since the click follows what most of the screen is played in rather than the page.
    fun searchGrid(totalWidth: Int): SegmentLayout {
        val readableColumnCount = widthColumnCountFor(totalWidth)
        val maxColumnCount = readableColumnCount.coerceAtMost(maxOf(1, sectionCount))

        fun unitHeightAt(unit: Int, columnWidth: Int) = metrics.height(unit, unitWidthFor(unit, columnWidth))

        fun wrappedLinesAt(unit: Int, columnWidth: Int) = wrappedLinesOf(unit, columnWidth)

        fun sectionHeightAt(section: Int, columnWidth: Int) =
            (units.sectionStarts[section] until units.sectionStarts[section + 1]).sumOf { unitHeightAt(it, columnWidth) }

        fun heightAt(section: Int, columnCount: Int) = sectionHeightAt(section, columnWidthFor(totalWidth, columnCount))

        fun wideHeightAt(section: Int) = wideWidthFor(section, totalWidth)?.let { sectionHeightAt(section, it) }

        fun SectionGrid.unitColumnWidth(unit: Int) = columnWidthOf(unit, totalWidth)

        fun gridFor(columnCount: Int) = when {
            // A single column is every section stacked in its order, however tall each of them is, so it is the one
            // grid that is known without an intrinsic measurement. Asking for the heights anyway lays every line of
            // the song out once for a number nobody reads and then once more to be drawn, and where nothing is paged -
            // the editor's Visual pane, a songbook - a window too narrow for a second column has no other grid.
            columnCount == 1 -> singleColumnGrid(sectionCount)
            else -> flowIntoRows(
                sectionCount = sectionCount,
                maxColumnCount = columnCount,
                heightAt = ::heightAt,
                wideHeightAt = ::wideHeightAt,
                sectionGap = sectionGapPx,
                maxRowHeight = maxRowHeightPx,
            )
        }.expandedTo(units.unitSections)

        fun SectionGrid.unitHeights() = IntArray(unitCount) { unitHeightAt(it, unitColumnWidth(it)) }

        fun SectionGrid.height() = arrange(
            heights = unitHeights(),
            sectionGap = sectionGapPx,
            rowGap = rowGapPx,
            unitSections = units.unitSections,
            piecePadding = piecePadding,
        ).height

        fun SectionGrid.pageCount(heights: IntArray = unitHeights()) = pageCount(
            heights = heights,
            sectionGap = sectionGapPx,
            maxRowHeight = maxRowHeightPx,
            unitSections = units.unitSections,
            piecePadding = piecePadding,
        )

        val scoring = LayoutScoring(
            sectionStarts = units.sectionStarts,
            lineHeight = lineHeightPx,
            lineCount = { units.lineCount[it] },
            isStanzaBreakBefore = { units.isStanzaBreakBefore[it] },
            pageHeight = maxRowHeightPx,
            isKeptWithNext = units::isKeptWithNext,
        )

        fun SectionGrid.scored(): ScoredGrid {
            val heights = unitHeights()
            return ScoredGrid(
                grid = this,
                pageCount = pageCount(heights),
                score = score(heights, scoring, piecePadding, sectionGapPx, maxRowHeightPx) { wrappedLinesAt(it, unitColumnWidth(it)) },
                turnCutCount = turnCutCount(units.unitSections),
                cutCount = cutCount(units.unitSections),
                isWrapping = (0 until unitCount).any { wrappedLinesAt(it, unitColumnWidth(it)) > 0 },
            )
        }

        fun SearchedGrid.laidOut(pageCount: Int = grid.pageCount()) = SegmentLayout(this, pageCount)

        fun SectionGrid.wrappedLines() = (0 until unitCount).sumOf { wrappedLinesAt(it, unitColumnWidth(it)) }

        // Every count a search weighs is compared with the same grid of the fewest columns, so its wrapping is summed once.
        var fewestGrid: SectionGrid? = null
        var fewestWrappedLines = 0
        fun SectionGrid.wrappedLinesOnce(): Int {
            if (this !== fewestGrid) {
                fewestGrid = this
                fewestWrappedLines = wrappedLines()
            }
            return fewestWrappedLines
        }

        // How unevenly a grid of a single row fills the page: the share of the width its columns fill against the share
        // of the height its tallest one does, the columns as wide as the widest thing in them, the way they are drawn.
        // A grid that wraps more lines than the one of the fewest columns is no candidate, since wider lines read better
        // than a better filled page looks.
        fun SectionGrid.imbalance(height: Int, fewest: SectionGrid): Double? {
            if (this !== fewest && wrappedLines() > fewest.wrappedLinesOnce()) return null
            val cellWidths = Array(columnCounts.size) { row -> IntArray(columnCounts[row]) }
            for (unit in 0 until unitCount) {
                val contentWidth = minOf(unitColumnWidth(unit), unitWidthFor(unit, unitColumnWidth(unit)), maxWidthOf(unit))
                cellWidths[rows[unit]][columns[unit]] = maxOf(cellWidths[rows[unit]][columns[unit]], contentWidth)
            }
            // The gaps between the columns are filled as much as the columns are: what the eye sees is the block they make.
            val filledWidth = (0 until columnCounts.size).maxOf { row -> cellWidths[row].sum() + columnGapPx * (columnCounts[row] - 1) }
            if (filledWidth <= 0 || height <= 0 || totalWidth <= 0) return null
            return abs(ln(filledWidth.toDouble() / totalWidth) - ln(height.toDouble() / availableHeightPx))
        }

        fun ScoredGrid.laidOut(): SegmentLayout {
            val height = if (grid.pageCount == 1) grid.height() else Int.MAX_VALUE
            return SearchedGrid(grid, fits = height <= availableHeightPx, height = height).laidOut(pageCount)
        }

        fun magazine(columnCount: Int) = flowLikeAMagazine(
            sectionStarts = units.sectionStarts,
            columnCount = columnCount,
            heightAt = { unit, columns -> unitHeightAt(unit, columnWidthFor(totalWidth, columns)) },
            isCuttableBefore = { unit -> units.isCuttableBefore[unit] },
            piecePadding = piecePadding,
            sectionGap = sectionGapPx,
            maxRowHeight = maxRowHeightPx,
            lineHeight = lineHeightPx,
            lineCount = { unit -> units.lineCount[unit] },
            isStanzaBreakBefore = { unit -> units.isStanzaBreakBefore[unit] },
            isKeptWithNext = units::isKeptWithNext,
        )

        fun wholeIn(columnCounts: Iterable<Int>) = columnCounts.filter { it <= sectionCount }.firstNotNullOfOrNull { columnCount ->
            val grid = gridFor(columnCount)
            val height = if (grid.pageCount == 1) grid.height() else Int.MAX_VALUE
            if (height <= availableHeightPx) SearchedGrid(grid, fits = true, height = height).laidOut(pageCount = 1) else null
        }

        // A song set in readable columns but still stepped through may be set in narrower ones that its lines fit, where
        // that takes a page away or the readable one is a single column (see withNarrowColumns): read whole in one row of
        // them, the sections whole, wherever the fewest such columns hold it so, and otherwise cut like a magazine.
        fun withNarrowColumns(readable: ScoredGrid): SegmentLayout {
            val narrowColumnCount = narrowColumnCountFor(totalWidth).coerceAtMost(unitCount)
            // On a single page only a pair standing under a section set across it, its tops low, gives way to columns.
            val hasLowPair = readable.grid.run { columnCounts.indices.any { joinsPrevious[it] && columnCounts[it] > columnCounts[it - 1] } }
            if (narrowColumnCount <= readableColumnCount || readable.pageCount <= 1 && !hasLowPair) return readable.laidOut()
            val fittingCounts = (readableColumnCount + 1..narrowColumnCount).filter { columnCount ->
                val columnWidth = columnWidthFor(totalWidth, columnCount)
                if (readable.pageCount <= 1) breaksNextToNothingAt(columnWidth) else fitsNarrowColumns(units.lineCount) { wrappedLinesAt(it, columnWidth) }
            }
            wholeIn(fittingCounts)?.let { return it }
            // A single readable column of short lines leaves half of the width empty, so narrow ones that fit them are taken
            // there even where they save no page, unless its pages are two sections side by side, which are columns already.
            val spareCounts = if (readableColumnCount == 1 && !readable.grid.isInColumns) fittingCounts.filter { breaksNextToNothingAt(columnWidthFor(totalWidth, it)) } else emptyList()
            val best = withNarrowColumns(readable, spareCounts.map { magazine(it).scored() }, isTieTaken = true)
            return withNarrowColumns(best, (fittingCounts - spareCounts.toSet()).reversed().map { magazine(it).scored() }).laidOut()
        }

        // Columns as narrow as the widest line, which wrap nothing, only where the wider ones leave a page to save.
        fun withUnwrappedColumns(wider: SegmentLayout): SegmentLayout {
            val counts = narrowColumnCountFor(totalWidth) + 1..unwrappedColumnCountFor(totalWidth).coerceAtMost(unitCount)
            if (wider.pageCount <= 1 || counts.isEmpty()) return wider
            // No line of the song wraps in any of them, so more columns never take more pages, and the search ends at the first count that does.
            var best = magazine(counts.last).scored()
            if (best.pageCount >= wider.pageCount) return wider
            if (best.pageCount == 1) wholeIn(counts)?.let { return it }
            for (columnCount in counts.last - 1 downTo counts.first) {
                val candidate = magazine(columnCount).scored()
                if (candidate.pageCount > best.pageCount) break
                if (candidate.score <= best.score) best = candidate
            }
            return best.laidOut()
        }

        // A width with room for one column is stepped through a page at a time, the pages filled the way the rows of
        // several columns are below, so that a step turns a screen of the song rather than a section of it.
        if (canCutSections && availableHeightPx > 0 && readableColumnCount == 1) {
            val halfColumnWidth = columnWidthFor(totalWidth, 2)
            val paged = flowIntoPages(
                sectionStarts = units.sectionStarts,
                heightAt = { unit, columns -> unitHeightAt(unit, columnWidthFor(totalWidth, columns)) },
                isNarrow = { section -> isNarrowSection(section, halfColumnWidth) },
                hiddenHeight = { section -> units.hiddenRowsAt(section) * spec.lyricsLineHeight },
                isCuttableBefore = { unit -> units.isCuttableBefore[unit] },
                piecePadding = piecePadding,
                sectionGap = sectionGapPx,
                maxRowHeight = maxRowHeightPx,
                lineHeight = lineHeightPx,
                lineCount = { unit -> units.lineCount[unit] },
                isStanzaBreakBefore = { unit -> units.isStanzaBreakBefore[unit] },
                isKeptWhole = { unit -> units.isKeptWhole(units.unitSections[unit]) },
                isKeptWithNext = units::isKeptWithNext,
            )
            return withUnwrappedColumns(withNarrowColumns(paged.scored()))
        }

        val searched = if (availableHeightPx > 0) {
            searchColumnCount(
                maxColumnCount = maxColumnCount,
                availableHeight = availableHeightPx,
                stackedHeight = { (0 until sectionCount).sumOf { heightAt(it, 1) } + sectionGapPx * (sectionCount - 1).coerceAtLeast(0) },
                gridFor = ::gridFor,
                heightOf = { it.height() },
                imbalanceOf = { grid, height, fewest -> grid.imbalance(height, fewest) },
            )
        } else {
            SearchedGrid(gridFor(maxColumnCount), fits = false, height = Int.MAX_VALUE)
        }

        // A song read whole in a single row is never cut. Anything else is stepped through a page at a time, so it is
        // flowed the way a magazine is set wherever the width has room for two columns, since a page holds the most of
        // the song that way, and every page saved is one the reader does not have to turn.
        val cutColumnCount = readableColumnCount.coerceAtMost(unitCount)
        if (isReadWithoutStepping(searched.fits, searched.grid.pageCount)) return searched.laidOut(pageCount = 1)
        if (!canCutSections || availableHeightPx <= 0) return searched.laidOut()
        // The sections whole first, so that they keep a full tie: a song whose sections fill the columns as they are is
        // not cut to look the same. Then every count of columns, the most first, a narrower count being taken only
        // where its wider columns, which wrap less, score better.
        var best = searched.grid.scored()
        for (columnCount in cutColumnCount downTo 2) {
            val candidate = magazine(columnCount).scored()
            if (candidate.isBetterThan(best)) best = candidate
        }
        return withUnwrappedColumns(withNarrowColumns(best))
    }

    /**
     * Whether the song might be read whole [totalWidth] wide: whether its lines, wrapped as little as they ever are, are no
     * more than the most columns there hold. It stops at the first line past that, so that a song far too long for the screen
     * is told apart after a screen of it, rather than by a search of its own. A picture or a tune may be shorter in
     * a narrower column, so it is not counted. So may a line whose chords come to share a row there, by that one chord row:
     * a song read whole only for that is stepped through instead.
     */
    fun mightBeReadWhole(totalWidth: Int): Boolean {
        if (availableHeightPx <= 0) return false
        // Two sections may stand side by side in a single column too.
        val room = availableHeightPx.toLong() * maxOf(2, unwrappedColumnCountFor(totalWidth))
        val widestColumn = columnWidthFor(totalWidth, 1)
        var height = 0L
        for (unit in 0 until unitCount) {
            val section = units.unitSections[unit]
            if (units.isDrawn(section)) continue
            height += metrics.height(unit, unitWidthFor(unit, wideWidthFor(section, totalWidth) ?: widestColumn))
            if (height > room) return false
        }
        return true
    }

    // The strip of the readable columns the width has room for, or of narrower ones where their lines mostly fit them, as
    // all do in the narrowest, and that saves a step (see fitsNarrowColumns). Null where the song cannot be one, and is paged instead.
    fun stripFor(totalWidth: Int): SectionGrid? {
        if (!canCutSections || availableHeightPx <= 0 || isPagedBySections || unitCount == 0) return null
        val readableColumnCount = widthColumnCountFor(totalWidth)
        var best = stripOf(totalWidth, readableColumnCount) ?: return null
        fun SectionGrid.stepCount() = columnCounts[0] - stripColumns
        for (columnCount in readableColumnCount + 1..unwrappedColumnCountFor(totalWidth)) {
            if (best.stepCount() <= 0) break
            if (!fitsNarrowColumns(units.lineCount) { wrappedLinesOf(it, stripColumnWidthOf(it, totalWidth, columnCount)) }) continue
            val candidate = stripOf(totalWidth, columnCount) ?: continue
            if (candidate.stepCount() < best.stepCount()) best = candidate
        }
        return best
    }

    private fun stripOf(totalWidth: Int, columnCount: Int): SectionGrid? {
        val strip = flowIntoStrip(
            sectionStarts = units.sectionStarts,
            heights = IntArray(unitCount) { metrics.height(it, unitWidthFor(it, stripColumnWidthOf(it, totalWidth, columnCount))) },
            isCuttableBefore = { units.isCuttableBefore[it] },
            piecePadding = piecePadding,
            sectionGap = sectionGapPx,
            maxColumnHeight = maxRowHeightPx,
            lineHeight = lineHeightPx,
            lineCount = { units.lineCount[it] },
            isStanzaBreakBefore = { units.isStanzaBreakBefore[it] },
            isKeptWithNext = units::isKeptWithNext,
        ) ?: return null
        return SectionGrid(rows = IntArray(unitCount), columns = strip.columns, columnCounts = intArrayOf(strip.columnCount), stripColumns = columnCount)
    }
}

/** How wide a column may grow for a line of lyrics wider than the widest readable column, in percents of that one. */
private const val WIDEST_COLUMN_WIDTH_PERCENT = 150
