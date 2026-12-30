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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SectionPagingTest {

    @Test
    fun `a song that fits the screen is one page`() {
        val grid = page(listOf(listOf(100), listOf(100, 100)), maxRowHeight = 1000)
        assertEquals(1, grid.pageCount)
        assertTrue(grid.sharesKeyline)
    }

    @Test
    fun `pages are filled rather than ended with a section`() {
        // Three sections of three 100 high lines on 550 high pages: whole, they take a page each, and running on, two.
        val grid = page(List(3) { List(3) { 100 } }, maxRowHeight = 550)
        assertEquals(2, grid.pageCount)
        // Of the two places the second section can be cut at, the one that leaves no line on its own on the first page.
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 1, 1, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `a section is only cut where it may be`() {
        val sections = listOf(listOf(100, 100), listOf(100, 100, 100, 100, 100, 100))
        // The second section may only be cut after its fourth line, so the page ends after its first four lines.
        val grid = page(sections, maxRowHeight = 650, isCuttableBefore = { it == 6 })
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `nothing is cut in front of a unit with no height`() {
        // The run of a tab drawn in slots, two of them empty at this width: no page may start with them.
        val grid = page(listOf(listOf(100, 100, 0, 0, 100, 100)), maxRowHeight = 250)
        assertEquals(listOf(0, 0, 0, 0, 1, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `an uncuttable stretch taller than the screen ends its page`() {
        // After a short section it starts on the same page; after one that fills half the screen, on a page of its own.
        assertEquals(listOf(0, 0, 1), page(listOf(listOf(100), listOf(800), listOf(100)), maxRowHeight = 500).pageOfEveryUnit())
        assertEquals(listOf(0, 1, 2), page(listOf(listOf(300), listOf(800), listOf(100)), maxRowHeight = 500).pageOfEveryUnit())
    }

    @Test
    fun `a change of tempo that would end a page moves to the next one with what it heads`() {
        // A verse, the change's line, and a verse: the line fits under the first verse, and both pages hold as much either way.
        val sections = listOf(listOf(100, 100, 100), listOf(40), listOf(100, 100, 100))
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1), page(sections, maxRowHeight = 400, isCuttableBefore = { false }).pageOfEveryUnit())
        assertEquals(
            listOf(0, 0, 0, 1, 1, 1, 1),
            page(sections, maxRowHeight = 400, isCuttableBefore = { false }, isKeptWithNext = { it == 1 }).pageOfEveryUnit(),
        )
    }

    @Test
    fun `two narrow sections are set side by side on the page`() {
        val grid = page(listOf(listOf(100), listOf(80), listOf(60), listOf(100)), maxRowHeight = 1000, narrow = setOf(1, 2))
        assertEquals(1, grid.pageCount)
        assertContentEquals(intArrayOf(1, 2, 1), grid.columnCounts)
        assertContentEquals(booleanArrayOf(false, true, true), grid.joinsPrevious)
        assertContentEquals(intArrayOf(0, 1, 1, 2), grid.rows)
        assertContentEquals(intArrayOf(0, 0, 1, 0), grid.columns)
        // The pair is as tall as the taller of the two, a section gap under the first and above the last.
        val arrangement = grid.arrange(intArrayOf(100, 80, 60, 100), sectionGap = SECTION_GAP, rowGap = ROW_GAP)
        assertContentEquals(intArrayOf(0, 120, 120, 220), arrangement.tops)
        assertEquals(320, arrangement.height)
    }

    @Test
    fun `a narrow section next to a wide one is stacked`() {
        val grid = page(listOf(listOf(100), listOf(80), listOf(100)), maxRowHeight = 1000, narrow = setOf(1))
        assertContentEquals(intArrayOf(1), grid.columnCounts)
    }

    @Test
    fun `a pair that does not fit what is left is stacked where its first section can start there`() {
        // The pair would be 180 tall, which the 130 left of the first page does not hold, but the first stanza of its first
        // section does.
        val grid = page(
            sectionUnits = listOf(listOf(350), List(6) { 30 }, listOf(100)),
            maxRowHeight = 500,
            narrow = setOf(1, 2),
            isStanzaBreakBefore = { it == 4 },
        )
        assertContentEquals(intArrayOf(1, 1), grid.columnCounts)
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `a pair that does not fit what is left starts the next page where stacking it would strand a line`() {
        val grid = page(listOf(listOf(300), listOf(100, 100), listOf(100)), maxRowHeight = 500, narrow = setOf(1, 2))
        assertContentEquals(intArrayOf(1, 2), grid.columnCounts)
        assertEquals(listOf(0, 1, 1, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `a short section is stacked over a long one rather than set beside it`() {
        // A run of chords and a verse, twice, on two pages whichever way they are set.
        val sections = listOf(listOf(60), List(6) { 60 }, listOf(60), List(6) { 60 })
        val grid = page(sections, maxRowHeight = 600, narrow = setOf(0, 1, 2, 3))
        assertEquals(2, grid.pageCount)
        assertTrue(grid.columnCounts.all { it == 1 })
    }

    @Test
    fun `a long section is stacked over a short one on a song’s only page`() {
        val grid = page(listOf(List(6) { 60 }, listOf(60)), maxRowHeight = 600, narrow = setOf(0, 1))
        assertContentEquals(intArrayOf(1), grid.columnCounts)
    }

    @Test
    fun `an uneven pair is kept where stacking it takes another page`() {
        val sections = listOf(listOf(60), List(6) { 60 })
        assertContentEquals(intArrayOf(2), page(sections, maxRowHeight = 400, narrow = setOf(0, 1)).columnCounts)
        assertContentEquals(intArrayOf(1), page(sections, maxRowHeight = 440, narrow = setOf(0, 1)).columnCounts)
    }

    @Test
    fun `a pair is uneven only where it leaves over twice as much empty as it saves`() {
        // Beside a section 100 tall, a pair saves that and the gap of 20, and leaves empty what the other is taller by. Twice
        // the section and the gap is the most a pair may leave.
        assertContentEquals(intArrayOf(2), page(listOf(listOf(100), listOf(320)), maxRowHeight = 1000, narrow = setOf(0, 1)).columnCounts)
        assertContentEquals(intArrayOf(1), page(listOf(listOf(100), listOf(321)), maxRowHeight = 1000, narrow = setOf(0, 1)).columnCounts)
    }

    @Test
    fun `a section left out of an uneven pair may be set beside the next one`() {
        val grid = page(listOf(listOf(60), listOf(300), listOf(280)), maxRowHeight = 1000, narrow = setOf(0, 1, 2))
        assertContentEquals(intArrayOf(1, 2), grid.columnCounts)
        assertContentEquals(intArrayOf(0, 1, 1), grid.rows)
        assertContentEquals(intArrayOf(0, 0, 1), grid.columns)
    }

    @Test
    fun `uneven pairs are set side by side on the one page that needs them`() {
        // A page of a staff as tall as the screen between two uneven pairs: the first pair fits its page stacked, the last
        // one only side by side.
        val sections = listOf(listOf(60), listOf(210), listOf(400), listOf(60), listOf(380))
        val grid = page(sections, maxRowHeight = 400, narrow = setOf(0, 1, 3, 4))
        assertEquals(listOf(0, 0, 1, 2, 2), grid.pageOfEveryUnit())
        assertContentEquals(intArrayOf(1, 1, 2), grid.columnCounts)
    }

    @Test
    fun `an uneven pair is stacked although its page is then ended further from its foot`() {
        // Side by side, the first two leave room for the third under them and fill the page; stacked, they send it to the
        // next one and leave a line empty.
        val sections = listOf(listOf(40), listOf(360), listOf(120), listOf(300))
        val grid = page(sections, maxRowHeight = 500, narrow = setOf(0, 1), isCuttableBefore = { false })
        assertEquals(listOf(0, 0, 1, 1), grid.pageOfEveryUnit())
        assertContentEquals(intArrayOf(1, 1), grid.columnCounts)
    }

    @Test
    fun `folding a section leaves the pair it is in as it was`() {
        val narrow = setOf(0, 1)
        // Two verses side by side, the first or the second folded.
        assertContentEquals(intArrayOf(2), page(listOf(listOf(300), listOf(300)), maxRowHeight = 1000, narrow = narrow).columnCounts)
        assertContentEquals(intArrayOf(2), page(listOf(listOf(40), listOf(300)), maxRowHeight = 1000, narrow = narrow, hiddenHeight = { if (it == 0) 260 else 0 }).columnCounts)
        assertContentEquals(intArrayOf(2), page(listOf(listOf(300), listOf(40)), maxRowHeight = 1000, narrow = narrow, hiddenHeight = { if (it == 1) 260 else 0 }).columnCounts)
        // A run of chords over a verse, the verse folded.
        assertContentEquals(intArrayOf(1), page(listOf(listOf(60), listOf(300)), maxRowHeight = 1000, narrow = narrow).columnCounts)
        assertContentEquals(intArrayOf(1), page(listOf(listOf(60), listOf(40)), maxRowHeight = 1000, narrow = narrow, hiddenHeight = { if (it == 1) 260 else 0 }).columnCounts)
    }

    @Test
    fun `what cannot be cut runs a mostly empty page on past the screen`() {
        // A short first section, then a 450 high staff that cannot be cut: moving it to the next page would leave the first
        // one four fifths empty, so it starts there and the page runs on.
        val grid = page(listOf(listOf(100), listOf(450), listOf(100)), maxRowHeight = 500)
        assertEquals(listOf(0, 0, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `a pair that does not fit what is left starts the next page`() {
        val grid = page(listOf(listOf(400), listOf(200), listOf(200)), maxRowHeight = 500, narrow = setOf(1, 2))
        assertEquals(2, grid.pageCount)
        assertEquals(listOf(0, 1, 1), grid.pageOfEveryUnit())
    }

    @Test
    fun `the pages of joined rows are read apart`() {
        val grid = SectionGrid(
            rows = intArrayOf(0, 1, 1, 2),
            columns = intArrayOf(0, 0, 1, 0),
            columnCounts = intArrayOf(1, 2, 1),
            joinsPrevious = booleanArrayOf(false, true, false),
        )
        val arrangement = grid.arrange(intArrayOf(100, 50, 70, 100), sectionGap = SECTION_GAP, rowGap = ROW_GAP, minRowPitch = 400)
        // The pair joins the first page under its single column; the last row is a page of its own.
        assertContentEquals(intArrayOf(0, 120, 120, 400), arrangement.tops)
        assertEquals(listOf(380), arrangement.dividerTops)
        assertEquals(listOf(190, 500), arrangement.pageBottoms)
        assertEquals(2, grid.pageCount)
    }

    @Test
    fun `no page is taller than the screen and the song is in its order`() {
        val random = Random(7)
        repeat(200) {
            val sections = List(random.nextInt(1, 12)) { List(random.nextInt(1, 8)) { random.nextInt(20, 120) } }
            val narrow = sections.indices.filter { random.nextBoolean() }.toSet()
            val maxRowHeight = random.nextInt(300, 900)
            val kept = random.nextInt(sections.size)
            val grid = page(sections, maxRowHeight = maxRowHeight, narrow = narrow, isKeptWithNext = { it == kept })
            val heights = sections.flatten().toIntArray()
            val pageBottoms = grid.arrange(heights, sectionGap = SECTION_GAP, rowGap = 0, unitSections = unitSections(sections)).pageBottoms
            pageBottoms.forEachIndexed { page, bottom -> assertTrue(bottom - (pageBottoms.getOrNull(page - 1) ?: 0) <= maxRowHeight) }
            val rowOrder = grid.rows.toList()
            assertEquals(rowOrder.sorted(), rowOrder)
        }
    }

    @Test
    fun `folding a section never adds a page`() {
        val random = Random(11)
        repeat(500) {
            // No row taller than the page, which would run it over.
            val sections = List(random.nextInt(2, 12)) { List(random.nextInt(1, 10)) { 50 } }
            val narrow = sections.indices.filter { random.nextInt(4) > 0 }.toSet()
            val maxRowHeight = random.nextInt(400, 900)
            val folded = random.nextInt(sections.size)
            val foldedSections = sections.mapIndexed { section, units -> if (section == folded) listOf(50) else units }
            val unfolded = page(sections, maxRowHeight, narrow)
            val grid = page(foldedSections, maxRowHeight, narrow, hiddenHeight = { if (it == folded) sections[folded].size * 50 - 50 else 0 })
            assertTrue(grid.pageCount <= unfolded.pageCount, "$sections folded at $folded, $narrow, $maxRowHeight")
        }
    }

    private fun SectionGrid.pageOfEveryUnit(): List<Int> {
        var page = -1
        val pages = IntArray(columnCounts.size) { row -> if (startsPage(row)) ++page else page }
        return rows.map { pages[it] }
    }

    private fun page(
        sectionUnits: List<List<Int>>,
        maxRowHeight: Int,
        narrow: Set<Int> = emptySet(),
        hiddenHeight: (Int) -> Int = { 0 },
        isCuttableBefore: (Int) -> Boolean = { true },
        isStanzaBreakBefore: (Int) -> Boolean = { false },
        isKeptWithNext: (Int) -> Boolean = { false },
    ): SectionGrid {
        val heights = sectionUnits.flatten()
        val sectionStarts = IntArray(sectionUnits.size + 1).also { starts ->
            sectionUnits.forEachIndexed { section, units -> starts[section + 1] = starts[section] + units.size }
        }
        return flowIntoPages(
            sectionStarts = sectionStarts,
            heightAt = { unit, _ -> heights[unit] },
            isNarrow = { it in narrow },
            hiddenHeight = hiddenHeight,
            isCuttableBefore = isCuttableBefore,
            piecePadding = IntArray(sectionUnits.size),
            sectionGap = SECTION_GAP,
            maxRowHeight = maxRowHeight,
            lineHeight = LINE_HEIGHT,
            lineCount = { 1 },
            isStanzaBreakBefore = isStanzaBreakBefore,
            isKeptWithNext = isKeptWithNext,
        )
    }

    @Test
    fun `a chords section is cut between its rows rather than run past the page`() {
        val grid = flowIntoPages(
            sectionStarts = intArrayOf(0, 1, 4),
            heightAt = { unit, _ -> intArrayOf(90, 130, 100, 100)[unit] },
            isNarrow = { false },
            isCuttableBefore = { it >= 2 },
            piecePadding = IntArray(2),
            sectionGap = 12,
            maxRowHeight = 163,
            lineHeight = LINE_HEIGHT,
            // The first section is a line, the second the rows of chord diagrams, which are no lines of lyrics.
            lineCount = { if (it == 0) 1 else 0 },
            isStanzaBreakBefore = { false },
        )
        assertContentEquals(intArrayOf(0, 1, 2, 3), grid.rows)
        assertContentEquals(intArrayOf(1, 1, 1, 1), grid.columnCounts)
        assertTrue(grid.joinsPrevious.none { it })
    }

    @Test
    fun `a page whose blocks fit but whose cut’s padding does not runs over rather than losing its end`() {
        val grid = paddedPage(sectionStarts = intArrayOf(0, 1, 3), heights = intArrayOf(80, 95, 40), piecePadding = intArrayOf(0, 10))
        assertContentEquals(intArrayOf(0, 1, 2), grid.rows)
    }

    @Test
    fun `a later end that fits is kept over an earlier one that only fails by its padding`() {
        val grid = paddedPage(sectionStarts = intArrayOf(0, 1, 3, 4), heights = intArrayOf(80, 95, 3, 40), piecePadding = intArrayOf(0, 10, 0))
        assertContentEquals(intArrayOf(0, 1, 1, 2), grid.rows)
    }

    private fun paddedPage(sectionStarts: IntArray, heights: IntArray, piecePadding: IntArray) = flowIntoPages(
        sectionStarts = sectionStarts,
        heightAt = { unit, _ -> heights[unit] },
        isNarrow = { false },
        isCuttableBefore = { it == 2 },
        piecePadding = piecePadding,
        sectionGap = 10,
        maxRowHeight = 100,
        lineHeight = 20,
        lineCount = { 1 },
        isStanzaBreakBefore = { false },
    )
}
