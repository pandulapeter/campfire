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

import com.pandulapeter.campfire.presentation.ui.rendering.MAX_CUT_SECTION_COUNT
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongGridSearchTest {

    /** [count] sections of [lines] lines each, every line [lineWidth] wide, each section a single unit. */
    private fun song(count: Int, lines: Int, lineWidth: Int) = List(count) { listOf(List(lines) { lineWidth }) }

    private fun search(
        sections: List<List<List<Int>>>,
        spec: SongGridSpec,
        timingSections: Set<Int> = emptySet(),
        tabUnits: Set<Int> = emptySet(),
        metrics: FakeSectionMetrics = FakeSectionMetrics(unitLinesOf(sections), tabUnits),
    ) = SongGridSearch(songUnitsOf(sections, timingSections = timingSections), metrics, spec)

    private fun SectionGrid.cellOf(unit: Int) = rows[unit] to columns[unit]

    @Test
    fun `a song that fits one row takes the fewest columns that hold it`() {
        // Lines as wide as a column of two, so that two columns fill the width as they fill the height.
        val sections = song(count = 6, lines = 4, lineWidth = 550)
        val decided = search(sections, spec(availableHeight = 700)).decide(settledWidth = 1_200)
        assertEquals(listOf(2), decided.grid.columnCounts.toList())
        assertTrue(6 * 4 * LINE_HEIGHT / 2 + 5 * SECTION_GAP > 700)
    }

    @Test
    fun `a short wide song on a wide screen takes more columns than the fewest and wraps no line more`() {
        val sections = song(count = 4, lines = 4, lineWidth = 200)
        val metrics = FakeSectionMetrics(unitLinesOf(sections))
        val decided = search(sections, spec(availableHeight = 1_000), metrics = metrics).decide(settledWidth = 2_000)
        assertEquals(1, decided.grid.columnCounts.size)
        assertTrue(decided.grid.columnCounts.single() > 1)
        assertTrue(metrics.heightCalls.none { (_, width) -> width < 200 })
    }

    @Test
    fun `a window with room for one column that is not cut searches no other count`() {
        val sections = song(count = 8, lines = 6, lineWidth = 450)
        val metrics = FakeSectionMetrics(unitLinesOf(sections))
        val decided = search(sections, spec(availableHeight = 600, canCutSections = false), metrics = metrics)
            .decide(settledWidth = 500)
        assertTrue(decided.grid.columnCounts.all { it == 1 })
        assertTrue(metrics.heightCalls.all { (_, width) -> width == 500 })
    }

    @Test
    fun `the editor’s preview never cuts a section`() {
        val sections = List(6) { List(3) { List(4) { 300 } } }
        val decided = search(sections, spec(availableHeight = 700, canCutSections = false)).decide(settledWidth = 1_200)
        sections.indices.forEach { section ->
            val units = (section * 3 until section * 3 + 3).map { decided.grid.cellOf(it) }
            assertEquals(1, units.distinct().size)
        }
    }

    @Test
    fun `a song too long for one row is cut like a magazine - in no more pages than with its sections whole`() {
        val sections = List(7) { List(3) { List(3) { 300 } } }
        val cut = search(sections, spec(availableHeight = 800)).decide(settledWidth = 1_200).grid
        val whole = search(sections, spec(availableHeight = 800, canCutSections = false)).decide(settledWidth = 1_200).grid
        assertTrue(cut.pageCount <= whole.pageCount)
        assertTrue(sections.indices.any { section -> (section * 3 until section * 3 + 3).map { cut.cellOf(it) }.distinct().size > 1 })
    }

    @Test
    fun `a song that changes its tempo and fits the screen is read whole - laid out as if the change were any line`() {
        val sections = song(count = 2, lines = 3, lineWidth = 300) + listOf(listOf(listOf(300))) + song(count = 3, lines = 3, lineWidth = 300)
        val changing = search(sections, spec(availableHeight = 2_000), timingSections = setOf(2)).decide(settledWidth = 1_200).grid
        val plain = search(sections, spec(availableHeight = 2_000)).decide(settledWidth = 1_200).grid
        assertEquals(1, changing.pageCount)
        assertContentEquals(plain.rows, changing.rows)
        assertContentEquals(plain.columnCounts, changing.columnCounts)
    }

    @Test
    fun `a staff wider than a column gets a row as wide as it`() {
        val sections = listOf(listOf(List(12) { 900 })) + song(count = 6, lines = 4, lineWidth = 300)
        val grid = search(sections, spec(availableHeight = 800), tabUnits = setOf(0)).decide(settledWidth = 1_400).grid
        assertTrue(grid.wideRows.any { it })
    }

    @Test
    fun `a song of many verses is searched in proportion to its length`() = assertSearchedInProportion { lines -> List(50) { lines / 50 } }

    @Test
    fun `a single long section is searched in proportion to its length`() = assertSearchedInProportion { lines -> listOf(lines) }

    @Test
    fun `a single long section on a card is searched in proportion to its length`() = assertSearchedInProportion(isOnCard = true) { lines -> listOf(lines) }

    /** Searches songs of sections of [sizesOf] lines, on a screen so low that the short one is stepped through as well. */
    private fun assertSearchedInProportion(isOnCard: Boolean = false, sizesOf: (lines: Int) -> List<Int>) = listOf(false, true).forEach { turnsByColumn ->
        assertTakesTimeInProportion(
            wholeSize = 6_400,
            inputOf = { lines ->
                val sections = sizesOf(lines).map { size -> List(size) { line -> listOf(200 + line * 37 % 200) } }
                sections to songUnitsOf(sections, cardSections = if (isOnCard) sections.indices.toSet() else emptySet())
            },
            read = { (sections, units) ->
                val search = SongGridSearch(units, FakeSectionMetrics(unitLinesOf(sections)), spec(availableHeight = 500, turnsByColumn = turnsByColumn))
                search.sectionWidthsOf(search.decide(settledWidth = 1_300), layoutWidth = 1_300)
            },
        )
    }

    @Test
    fun `the card offering a backing shares the first page or strip column of a narrow window with the song`() = listOf(false, true).forEach { turnsByColumn ->
        // Every line is of two rows here. What is under the card fits a page of its own whole, but not one with the card.
        for (cardHeight in LINE_HEIGHT..3 * LINE_HEIGHT step LINE_HEIGHT / 2) for (lineCount in 2..8) {
            val sections = listOf(listOf(List(cardHeight / (LINE_HEIGHT / 2)) { 300 }), List(lineCount) { listOf(600) })
            val lowest = maxOf(lineCount * LINE_HEIGHT, cardHeight + SECTION_GAP + LINE_HEIGHT)
            (lowest until cardHeight + SECTION_GAP + lineCount * LINE_HEIGHT step 10).forEach { availableHeight ->
                val units = songUnitsOf(sections, startsWithBackingOffer = true)
                val grid = SongGridSearch(units, FakeSectionMetrics(unitLinesOf(sections)), spec(availableHeight = availableHeight, turnsByColumn = turnsByColumn))
                    .decide(settledWidth = 420).grid
                val isAlone = if (grid.isStrip) grid.columns[0] != grid.columns[1] else grid.startsPage(grid.rows[1]) && grid.rows[0] != grid.rows[1]
                assertFalse(isAlone, "A card $cardHeight high alone over $lineCount lines on a screen $availableHeight high, by column: $turnsByColumn")
            }
        }
    }

    @Test
    fun `narrow columns are taken only where they save a page`() {
        val narrowLines = search(song(count = 9, lines = 4, lineWidth = 250), spec(availableHeight = 700)).decide(settledWidth = 1_000).grid
        assertEquals(3, narrowLines.columnCounts.max())
        val wideLines = search(song(count = 9, lines = 4, lineWidth = 350), spec(availableHeight = 700)).decide(settledWidth = 1_000).grid
        assertTrue(wideLines.columnCounts.all { it <= 2 })
    }

    @Test
    fun `of the columns as narrow as the widest line those of the fewest pages and then of the lowest score are taken`() {
        val random = Random(1)
        var takenCount = 0
        repeat(2_000) {
            val widest = random.nextInt(80, 280)
            val sections = List(random.nextInt(1, 24)) { List(random.nextInt(1, 16)) { listOf(random.nextInt(40, widest + 1)) } }
            val spec = spec(availableHeight = random.nextInt(200, 1_000))
            val width = random.nextInt(600, 2_600)
            val units = songUnitsOf(sections)
            val metrics = FakeSectionMetrics(unitLinesOf(sections))
            val scoring = LayoutScoring(units.sectionStarts, 2 * spec.lyricsLineHeight, { units.lineCount[it] }, { false }, pageHeight = spec.maxRowHeight)
            val padding = IntArray(sections.size)
            fun rankOf(grid: SectionGrid): Pair<Int, Double> {
                // Nothing wraps in any column wide enough for the widest line, so every unit is as tall as it is written.
                val heights = IntArray(units.unitSections.size) { metrics.height(it, widest) }
                return grid.pageCount(heights, spec.sectionGap, spec.maxRowHeight, units.unitSections, padding) to grid.score(heights, scoring, padding, spec.sectionGap, spec.maxRowHeight) { 0 }
            }
            val wider = SongGridSearch(units, metrics, spec.copy(leastColumnWidth = spec.narrowColumnWidth)).searchGrid(width)
            val taken = SongGridSearch(units, metrics, spec).searchGrid(width)
            fun mostColumnsOf(columnWidth: Int) = (width + spec.columnGap) / (columnWidth + spec.columnGap)
            val leastWidth = maxOf(spec.leastColumnWidth, metrics.widestOf(units))
            val narrow = (mostColumnsOf(spec.narrowColumnWidth) + 1..mostColumnsOf(leastWidth).coerceAtMost(units.unitSections.size)).map { columnCount ->
                rankOf(
                    flowLikeAMagazine(
                        sectionStarts = units.sectionStarts,
                        columnCount = columnCount,
                        heightAt = { unit, _ -> metrics.height(unit, widest) },
                        isCuttableBefore = { units.isCuttableBefore[it] },
                        piecePadding = padding,
                        sectionGap = spec.sectionGap,
                        maxRowHeight = spec.maxRowHeight,
                        lineHeight = 2 * spec.lyricsLineHeight,
                        lineCount = { units.lineCount[it] },
                        isStanzaBreakBefore = { false },
                    ),
                )
            }
            val best = narrow.minWithOrNull(compareBy({ it.first }, { it.second }))
            if (wider.pageCount > 1 && best != null && best.first < wider.pageCount) {
                takenCount++
                assertEquals(best.first, taken.pageCount, "Song $it")
                // Read whole on one page, its sections are kept whole where they can be.
                if (best.first > 1) assertEquals(best.second, rankOf(taken.searched.grid).second, "Song $it")
            } else {
                assertEquals(wider.pageCount, taken.pageCount, "Song $it")
            }
        }
        assertTrue(takenCount > 100, "Only $takenCount of the songs were set in columns as narrow as their widest line.")
    }

    private fun FakeSectionMetrics.widestOf(units: SongUnits) = units.unitSections.indices.maxOf(::maxWidth)

    @Test
    fun `the notice of a song cut short neither widens its narrowest columns nor counts among its sections`() {
        fun gridOf(sectionCount: Int, hasNotice: Boolean): SectionGrid {
            val sections = song(sectionCount, lines = 4, lineWidth = 150) + if (hasNotice) listOf(listOf(listOf(900))) else emptyList()
            val units = songUnitsOf(sections, wordlessSections = setOf(sectionCount)).apply { endsInCutNotice = hasNotice }
            return SongGridSearch(units, FakeSectionMetrics(unitLinesOf(sections)), spec(availableHeight = 500)).decide(settledWidth = 1_300).grid
        }
        for (sectionCount in listOf(40, MAX_CUT_SECTION_COUNT)) {
            val fullest = gridOf(sectionCount, hasNotice = false).columnCounts.max()
            assertTrue(fullest > (1_300 + SECTION_GAP) / (288 + SECTION_GAP))
            assertEquals(fullest, gridOf(sectionCount, hasNotice = true).columnCounts.max())
        }
    }

    @Test
    fun `short lines beside a half empty column are set in two columns that start at the top`() {
        // Room for one readable column of 384 but for two of 288, and two pages either way.
        fun decided(longLines: Int) = search(
            sections = List(5) { section -> List(9) { line -> listOf(if (section == 0 && line < longLines) 450 else 250) } },
            spec = spec(availableHeight = 1_000),
        ).decide(settledWidth = 740).grid
        for (longLines in listOf(0, 1)) {
            val grid = decided(longLines)
            assertEquals(2, grid.pageCount)
            assertEquals(2, grid.columnCounts.first())
            assertTrue(grid.joinsPrevious.none { it })
        }
    }

    @Test
    fun `a picture or a staff wider than a narrow column keeps the song in the readable one`() {
        // The first section holds no lyrics and is too wide for two columns of 360: a comment, a staff, or a picture.
        val sections = List(6) { section -> if (section == 0) listOf(listOf(450)) else List(9) { listOf(250) } }
        fun columnsWith(tabUnits: Set<Int> = emptySet(), isDrawn: Boolean = false): Int {
            val units = songUnitsOf(sections, wordlessSections = setOf(0)).apply { isDrawnSection = booleanArrayOf(isDrawn) }
            val search = SongGridSearch(units, FakeSectionMetrics(unitLinesOf(sections), tabUnits), spec(availableHeight = 1_000))
            return search.decide(settledWidth = 740).grid.columnCounts.first()
        }
        assertEquals(2, columnsWith())
        assertEquals(1, columnsWith(tabUnits = setOf(0)))
        assertEquals(1, columnsWith(isDrawn = true))
    }

    @Test
    fun `pages of two whole sections side by side are not cut into narrow columns that save no page`() {
        // Narrow columns would hold the first three sections on the first page, and cut the fourth on the second.
        val lines = listOf(3, 5, 7, 8, 5, 7, 8, 8, 8, 8)
        val decided = search(lines.map { count -> List(count) { listOf(250) } }, spec(availableHeight = 9 * LINE_HEIGHT / 2)).decide(settledWidth = 740)
        assertEquals(List(5) { 2 }, decided.grid.columnCounts.toList())
        assertEquals(lines.flatMapIndexed { section, count -> List(count) { section / 2 } }, decided.grid.rows.toList())
    }

    @Test
    fun `a short intro over a song that fits one page leaves its sections in columns that start at the top`() {
        val sections = listOf(1, 8, 8, 8, 8).map { lines -> List(lines) { listOf(200) } }
        val decided = search(sections, spec(availableHeight = 1_000)).decide(settledWidth = 740)
        assertEquals(listOf(2), decided.grid.columnCounts.toList())
    }

    @Test
    fun `the step buttons’ edge is kept only where the song scrolls`() {
        val short = song(count = 2, lines = 2, lineWidth = 300)
        val long = song(count = 30, lines = 4, lineWidth = 300)
        assertFalse(search(short, spec(availableHeight = 800, endInset = 100)).decide(settledWidth = 1_200).isInset)
        assertTrue(search(long, spec(availableHeight = 800, endInset = 100)).decide(settledWidth = 1_200).isInset)
        assertTrue(search(short, spec(availableHeight = 800, endInset = 100, keepsInsets = true)).decide(settledWidth = 1_200).isInset)
    }

    @Test
    fun `a song only the whole width reads whole is not stepped through beside the buttons’ edge`() {
        // Three narrow columns hold it, and beside the buttons there is room for two.
        val sections = song(count = 6, lines = 4, lineWidth = 200)
        val height = 2 * 4 * LINE_HEIGHT / 2 + SECTION_GAP
        val decided = search(sections, spec(availableHeight = height, endInset = 56)).decide(settledWidth = 3 * 288 + 2 * SECTION_GAP)
        assertEquals(listOf(3), decided.grid.columnCounts.toList())
        assertFalse(decided.isInset)
    }

    @Test
    fun `a song turned by column that only the whole height reads whole is no strip above the buttons’ row`() {
        val sections = song(count = 4, lines = 4, lineWidth = 300)
        val height = 2 * 4 * LINE_HEIGHT / 2 + SECTION_GAP
        fun decided(keepsInsets: Boolean) =
            search(sections, spec(availableHeight = height - 48, bottomInset = 48, keepsInsets = keepsInsets, turnsByColumn = true)).decide(settledWidth = 1_000)
        assertFalse(decided(keepsInsets = false).grid.isStrip)
        assertFalse(decided(keepsInsets = false).isInset)
        assertTrue(decided(keepsInsets = true).grid.isStrip)
        assertTrue(decided(keepsInsets = true).isInset)
    }

    @Test
    fun `a song far longer than the screen is measured for the whole page no further than a screen of it`() {
        val sections = song(count = 200, lines = 4, lineWidth = 300)
        fun heightCalls(endInset: Int): Int {
            val metrics = FakeSectionMetrics(unitLinesOf(sections))
            search(sections, spec(availableHeight = 800, endInset = endInset), metrics = metrics).decide(settledWidth = 1_200 + endInset)
            return metrics.heightCalls.size
        }
        val screen = 5 * (800 / (4 * LINE_HEIGHT / 2) + 1)
        assertTrue(heightCalls(endInset = 56) <= heightCalls(endInset = 0) + screen, "${heightCalls(endInset = 56)} against ${heightCalls(endInset = 0)}")
    }

    @Test
    fun `a song turned by column that would be stepped through is a strip of readable columns as tall as the screen`() {
        val sections = song(count = 8, lines = 4, lineWidth = 400)
        val decided = search(sections, spec(availableHeight = 500, endInset = 50, turnsByColumn = true)).decide(settledWidth = 1_000)
        assertTrue(decided.grid.isStrip)
        assertTrue(decided.isInset)
        // Two readable columns fit beside the buttons, and each holds two sections of four lines.
        assertEquals(2, decided.grid.stripColumns)
        assertEquals(listOf(4), decided.grid.columnCounts.toList())
        assertEquals(List(8) { it / 2 }, decided.grid.columns.toList())
    }

    @Test
    fun `a song turned by column that fits the screen is laid out as it always is`() {
        val sections = song(count = 2, lines = 4, lineWidth = 400)
        val paged = search(sections, spec(availableHeight = 500, endInset = 50)).decide(settledWidth = 1_000)
        val turned = search(sections, spec(availableHeight = 500, endInset = 50, turnsByColumn = true)).decide(settledWidth = 1_000)
        assertFalse(turned.grid.isStrip)
        assertTrue(turned.hasSameCellsAs(paged))
    }

    @Test
    fun `a song turned by column with a staff too tall for a column is turned by pages`() {
        val sections = song(count = 8, lines = 4, lineWidth = 400) + listOf(listOf(List(12) { 400 }))
        val decided = search(sections, spec(availableHeight = 500, endInset = 50, turnsByColumn = true)).decide(settledWidth = 1_000)
        assertFalse(decided.grid.isStrip)
    }

    @Test
    fun `columns stand as close as their widest lines let them - on every page alike`() {
        val sections = song(count = 12, lines = 4, lineWidth = 200) + song(count = 1, lines = 4, lineWidth = 260)
        val search = search(sections, spec(availableHeight = 500))
        val decided = search.decide(settledWidth = 1_000)
        val slots = search.sectionWidthsOf(decided, layoutWidth = 1_000).slotWidths
        val fullest = decided.grid.columnCounts.max()
        assertTrue(fullest > 1 && slots.count { it.size == fullest } > 1)
        assertTrue(slots.flatMap { it.toList() }.all { it in setOf(200, 260) })
        assertEquals(1, slots.filter { it.size == fullest }.map { it.toList() }.distinct().size)
    }

    @Test
    fun `a song in a single column keeps the width of it however short its lines`() {
        val search = search(song(count = 2, lines = 2, lineWidth = 200), spec(canCutSections = false))
        assertEquals(listOf(500), search.sectionWidthsOf(search.decide(settledWidth = 500), layoutWidth = 500).slotWidths.flatMap { it.toList() })
    }

    private fun columnWidthsOf(sections: List<List<List<Int>>>, spec: SongGridSpec, width: Int) =
        search(sections, spec).let { it.sectionWidthsOf(it.decide(settledWidth = width), layoutWidth = width).columnWidths.toList() }

    @Test
    fun `a line of lyrics wider than a readable column gets a column as wide as it where the width has the room`() {
        val sections = song(count = 2, lines = 3, lineWidth = 700)
        assertTrue(columnWidthsOf(sections, spec(), width = 1_000).all { it == 700 })
        // With no room for it the column is what the width leaves, as before.
        assertTrue(columnWidthsOf(sections, spec(), width = 600).all { it == 600 })
    }

    @Test
    fun `a song of lines no wider than a readable column keeps readable columns on any width`() {
        val sections = song(count = 2, lines = 3, lineWidth = 500)
        assertTrue(columnWidthsOf(sections, spec(), width = 3_000).all { it <= 560 })
    }

    @Test
    fun `a line too long to be read across wraps at the widest column`() {
        val sections = song(count = 2, lines = 3, lineWidth = 5_000)
        assertTrue(columnWidthsOf(sections, spec(), width = 3_000).all { it == 840 })
    }

    @Test
    fun `a song that is never cut keeps readable columns whatever its lines are`() {
        val sections = song(count = 2, lines = 3, lineWidth = 700)
        assertTrue(columnWidthsOf(sections, spec(canCutSections = false), width = 1_000).all { it == 560 })
    }
}
