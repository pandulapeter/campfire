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

import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RowSnappingTest {

    /** A piece of [section] playing [lines] lines; where it stands does not decide the change it is under. */
    private fun piece(section: Int, lines: Int = 1) = SongPiece(start = 0, end = 1, section = section, items = 0..0, playedLines = lines)

    @Test
    fun `a screen before every change is in the song’s opening`() {
        assertEquals(-1, timingIndexOf(listOf(piece(0, 4), piece(1, 4)), timingSections = listOf(3)))
    }

    @Test
    fun `a song opening with a short change is played from that change`() {
        // White Room: the intro in 5/4 (section 1, its timing line section 0), then 4/4 for the rest of the screen.
        val pieces = listOf(piece(0, 0), piece(1, 1), piece(2, 0), piece(3, 4), piece(4, 4))
        assertEquals(0, timingIndexOf(pieces, timingSections = listOf(0, 2)))
    }

    @Test
    fun `a change further down the screen waits for its own page however much of the screen it fills`() {
        assertEquals(-1, timingIndexOf(listOf(piece(0, 1), piece(1, 0), piece(2, 8)), timingSections = listOf(1)))
    }

    @Test
    fun `a change at the top of the screen is in force on it`() {
        assertEquals(0, timingIndexOf(listOf(piece(1, 0), piece(2, 3), piece(3, 0), piece(4, 3)), timingSections = listOf(1, 3)))
    }

    @Test
    fun `a screen with nothing played follows the change its first piece is under`() {
        assertEquals(0, timingIndexOf(listOf(piece(2, 0), piece(5, 0)), timingSections = listOf(1, 4)))
        assertEquals(-1, timingIndexOf(emptyList(), timingSections = listOf(1)))
        assertEquals(-1, timingIndexOf(listOf(piece(2, 3)), timingSections = emptyList()))
    }

    @Test
    fun `the first line in the song’s order decides however the pieces were placed`() {
        assertEquals(-1, timingIndexOf(listOf(piece(2, 5), piece(1, 0), piece(0, 2)), timingSections = listOf(1)))
    }

    @Test
    fun `a song in one column follows the change at the line being played`() {
        // Five lines of 200 pixels, the change's own line the third, read through 600 pixels: the reading line is 200 down.
        val rows = SongRows(
            lineTops = listOf(0, 200, 400, 600, 800),
            lineBottoms = listOf(200, 400, 600, 800, 1000),
            lineSections = listOf(0, 1, 2, 3, 4),
            playedLines = listOf(1, 1, 0, 1, 1),
            timingSections = listOf(2),
        )
        val window = ReadingWindow()
        assertEquals(-1, timingIndexAtReadingLine(0, rows, window, viewportHeight = 600, maxValue = 400))
        assertEquals(-1, timingIndexAtReadingLine(199, rows, window, viewportHeight = 600, maxValue = 400))
        assertEquals(0, timingIndexAtReadingLine(200, rows, window, viewportHeight = 600, maxValue = 400))
        // What the top edge fades is not read through, so the reading line stands lower.
        assertEquals(0, timingIndexAtReadingLine(160, rows, ReadingWindow(top = 60), viewportHeight = 600, maxValue = 400))
        assertEquals(-1, timingIndexAtReadingLine(200, rows.copy(timingSections = emptyList()), window, viewportHeight = 600, maxValue = 400))
    }

    @Test
    fun `a song in one column ends under its last change and one that fits the screen stays in its opening`() {
        val rows = SongRows(
            lineTops = listOf(0, 200, 400, 600, 800),
            lineBottoms = listOf(200, 400, 600, 800, 1000),
            lineSections = listOf(0, 1, 2, 3, 4),
            playedLines = listOf(1, 0, 1, 0, 1),
            timingSections = listOf(1, 3),
        )
        val window = ReadingWindow()
        // The reading line never comes to the last change, 600 down a song that scrolls 100.
        assertEquals(0, timingIndexAtReadingLine(50, rows, window, viewportHeight = 900, maxValue = 100))
        assertEquals(1, timingIndexAtReadingLine(100, rows, window, viewportHeight = 900, maxValue = 100))
        assertEquals(-1, timingIndexAtReadingLine(0, rows, window, viewportHeight = 1200, maxValue = 0))
        // A change written before the first line is in force from the top.
        assertEquals(0, timingIndexAtReadingLine(0, rows.copy(timingSections = listOf(0, 3)), window, viewportHeight = 1200, maxValue = 0))
    }

    @Test
    fun `the top fade only fades what is scrolled past the top of the row`() {
        val rows = SongRows(restingOffsets = listOf(0, 600, 1200))
        assertEquals(0, rows.scrolledIntoRow(600))
        assertEquals(10, rows.scrolledIntoRow(610))
        assertEquals(590, rows.scrolledIntoRow(590))
        assertEquals(42, SongRows().scrolledIntoRow(42))
    }

    /** Unless given, every row's content reaches down to where the next one rests, and the last one's to the end. */
    private fun snap(
        target: Float,
        dividers: List<Int>,
        start: Float = 0f,
        bottoms: List<Int> = dividers.drop(1) + (3000 + 1000),
        viewport: Int = 1000,
        maxValue: Int = 3000,
    ) = snappedScrollTarget(
        start = start,
        target = target,
        rows = SongRows(restingOffsets = dividers, bottoms = bottoms),
        viewportHeight = viewport,
        window = ReadingWindow(),
        maxValue = maxValue,
    )

    @Test
    fun `rows shorter than the viewport snap to the nearest divider`() {
        assertEquals(800f, snap(target = 700f, dividers = listOf(800, 1600)))
        assertEquals(800f, snap(target = 1100f, dividers = listOf(800, 1600)))
        assertEquals(1600f, snap(target = 1300f, dividers = listOf(800, 1600)))
        assertEquals(0f, snap(target = 300f, dividers = listOf(800, 1600)))
    }

    @Test
    fun `the ends of the song are snap points`() {
        assertEquals(0f, snap(target = -500f, dividers = listOf(800)))
        assertEquals(3000f, snap(start = 900f, target = 5000f, dividers = listOf(800)))
    }

    @Test
    fun `a tall row is landed on at its top`() {
        // The row from 500 to 2500 has its bottom at the bottom of the viewport at 1500.
        assertEquals(500f, snap(start = 0f, target = 1200f, dividers = listOf(500, 2500)))
        assertEquals(500f, snap(start = 2500f, target = 1700f, dividers = listOf(500, 2500)))
        assertEquals(2500f, snap(start = 0f, target = 2200f, dividers = listOf(500, 2500)))
    }

    @Test
    fun `a tall row scrolls freely once it is being read`() {
        assertEquals(1200f, snap(start = 500f, target = 1200f, dividers = listOf(500, 2500)))
        assertEquals(700f, snap(start = 1200f, target = 700f, dividers = listOf(500, 2500)))
        assertEquals(1500f, snap(start = 900f, target = 1700f, dividers = listOf(500, 2500)))
        assertEquals(2500f, snap(start = 900f, target = 2200f, dividers = listOf(500, 2500)))
    }

    @Test
    fun `a tall last row scrolls freely to the end of the song`() {
        assertEquals(2400f, snap(start = 1000f, target = 2900f, dividers = listOf(2400)))
        assertEquals(2900f, snap(start = 2400f, target = 2900f, dividers = listOf(2400)))
        assertEquals(2600f, snap(start = 2900f, target = 2600f, dividers = listOf(2400)))
    }

    @Test
    fun `the space after a row does not make it tall`() {
        // Both rows end 700 below where they rest, and are followed by empty space down to the next one.
        val dividers = listOf(300, 1400)
        val bottoms = listOf(1000, 2100)
        assertEquals(300f, snap(start = 700f, target = 700f, dividers = dividers, bottoms = bottoms, maxValue = 1400))
        assertEquals(1400f, snap(start = 300f, target = 1000f, dividers = dividers, bottoms = bottoms, maxValue = 1400))
    }

    @Test
    fun `a song put between two rows by a new layout settles on one of them`() {
        // Both rows end 700 below where they rest, and are followed by empty space down to the next one.
        val rows = SongRows(restingOffsets = listOf(300, 1400), bottoms = listOf(1000, 2100))
        assertEquals(300, settledScrollTarget(target = 700, rows = rows, viewportHeight = 1000, window = ReadingWindow(), maxValue = 3000))
        assertEquals(1400, settledScrollTarget(target = 1100, rows = rows, viewportHeight = 1000, window = ReadingWindow(), maxValue = 3000))
        assertEquals(1400, settledScrollTarget(target = 1400, rows = rows, viewportHeight = 1000, window = ReadingWindow(), maxValue = 3000))
    }

    @Test
    fun `a song put inside a row it is reading through stays there`() {
        val rows = SongRows(restingOffsets = listOf(500, 2500), bottoms = listOf(2500, 4000))
        assertEquals(1200, settledScrollTarget(target = 1200, rows = rows, viewportHeight = 1000, window = ReadingWindow(), maxValue = 3000))
        assertEquals(1500, settledScrollTarget(target = 1700, rows = rows, viewportHeight = 1000, window = ReadingWindow(), maxValue = 3000))
        // Not read in rows, a song stays wherever it was put.
        assertEquals(1700, settledScrollTarget(target = 1700, rows = SongRows(), viewportHeight = 1000, window = ReadingWindow(), maxValue = 3000))
    }

    @Test
    fun `a divider past the end of the scroll is the end`() {
        assertEquals(3000f, snap(target = 2800f, dividers = listOf(2000, 3400)))
        assertEquals(2000f, snap(target = 2400f, dividers = listOf(2000, 3400)))
    }

    @Test
    fun `the buttons step to the neighbouring rows`() {
        val rows = listOf(300, 1300, 2300)
        assertEquals(300, nextStepOffset(scroll = 0, stepOffsets = rows, maxValue = 3000))
        assertEquals(null, previousStepOffset(scroll = 0, stepOffsets = rows, maxValue = 3000))
        // The top of the song is always a stop, so only the very top of it has nothing above it.
        assertEquals(0, previousStepOffset(scroll = 300, stepOffsets = rows, maxValue = 3000))
        assertEquals(0, previousStepOffset(scroll = 150, stepOffsets = rows, maxValue = 3000))
        assertEquals(2300, nextStepOffset(scroll = 1300, stepOffsets = rows, maxValue = 3000))
        assertEquals(300, previousStepOffset(scroll = 1300, stepOffsets = rows, maxValue = 3000))
        // Inside a tall row, the previous button goes back to its own top.
        assertEquals(1300, previousStepOffset(scroll = 1800, stepOffsets = rows, maxValue = 3000))
        assertEquals(null, nextStepOffset(scroll = 2300, stepOffsets = rows, maxValue = 3000))
        // A row the scroll cannot reach the top of is as far as it goes, and there is no row after that.
        assertEquals(2000, nextStepOffset(scroll = 1300, stepOffsets = rows, maxValue = 2000))
        assertEquals(null, nextStepOffset(scroll = 2000, stepOffsets = rows, maxValue = 2000))
    }

    @Test
    fun `steps follow vertical position across columns and clamp unreachable sections`() {
        val sections = listOf(2300, -24, 1300, 300, 1300, 3400)
        assertEquals(1300, nextStepOffset(scroll = 300, stepOffsets = sections, maxValue = 2000))
        assertEquals(300, previousStepOffset(scroll = 1300, stepOffsets = sections, maxValue = 2000))
        assertEquals(2000, nextStepOffset(scroll = 1300, stepOffsets = sections, maxValue = 2000))
        assertEquals(1300, previousStepOffset(scroll = 2000, stepOffsets = sections, maxValue = 2000))
        assertEquals(null, nextStepOffset(scroll = 2000, stepOffsets = sections, maxValue = 2000))
    }

    @Test
    fun `steps respect the one pixel tolerance and the ends of the song`() {
        val sections = listOf(-24, 300, 1300, 2300)
        assertEquals(1300, nextStepOffset(scroll = 299, stepOffsets = sections, maxValue = 3000))
        assertEquals(0, previousStepOffset(scroll = 301, stepOffsets = sections, maxValue = 3000))
        assertEquals(null, previousStepOffset(scroll = 1, stepOffsets = sections, maxValue = 3000))
        assertEquals(null, nextStepOffset(scroll = 0, stepOffsets = sections, maxValue = 0))
        assertEquals(null, previousStepOffset(scroll = 0, stepOffsets = sections, maxValue = 0))
        assertEquals(null, nextStepOffset(scroll = 100, stepOffsets = emptyList(), maxValue = 3000))
        assertEquals(0, previousStepOffset(scroll = 100, stepOffsets = emptyList(), maxValue = 3000))
    }

    /** A short row, a row twice the viewport's height and a short last row, each followed by empty space. */
    private val rowsWithATallOne = SongRows(
        restingOffsets = listOf(300, 1300, 3300),
        bottoms = listOf(1100, 3000, 3700),
        stepOffsets = listOf(300, 1300, 3300),
        stepSections = listOf(0, 1, 2),
        isSteppedByRow = true,
    )

    /** Pages of 900: the viewport less the overlap. */
    private val window = ReadingWindow(overlap = 100)

    private fun next(scroll: Int, rows: SongRows = rowsWithATallOne, maxValue: Int = 3300, window: ReadingWindow = this.window) =
        nextStepTarget(scroll = scroll, rows = rows, viewportHeight = 1000, window = window, maxValue = maxValue)

    private fun previous(scroll: Int, rows: SongRows = rowsWithATallOne, maxValue: Int = 3300) =
        previousStepTarget(scroll = scroll, rows = rows, viewportHeight = 1000, window = window, maxValue = maxValue)

    private fun capped(start: Float, target: Float) = oneStepCappedTarget(
        start = start,
        target = target,
        rows = rowsWithATallOne,
        viewportHeight = 1000,
        window = window,
        maxValue = 3300,
    )

    @Test
    fun `a fling goes no further than one step`() {
        assertEquals(1300f, capped(start = 300f, target = 3300f))
        assertEquals(300f, capped(start = 1300f, target = 0f))
        // A tall row is flung through a page at a time, as it is stepped through.
        assertEquals(2000f, capped(start = 1300f, target = 3300f))
    }

    @Test
    fun `a fling short of the next step is left alone`() {
        assertEquals(800f, capped(start = 300f, target = 800f))
        assertEquals(900f, capped(start = 1300f, target = 900f))
    }

    @Test
    fun `a fling with no steps left its way is left alone`() {
        assertEquals(-200f, capped(start = 0f, target = -200f))
        assertEquals(4000f, capped(start = 3300f, target = 4000f))
        assertEquals(700f, oneStepCappedTarget(start = 0f, target = 700f, rows = SongRows(), viewportHeight = 1000, window = window, maxValue = 3300))
    }

    @Test
    fun `a row taller than the screen is paged through before the next one`() {
        assertEquals(300, next(scroll = 0))
        assertEquals(1300, next(scroll = 300))
        // Its content ends 2000 below the top of the viewport at its top, so it is paged until that end is in view.
        assertEquals(2000, next(scroll = 1300))
        assertEquals(3300, next(scroll = 2000))
        assertEquals(null, next(scroll = 3300))
    }

    @Test
    fun `stepping back lands on the end of a tall row and the top of a short one`() {
        assertEquals(2000, previous(scroll = 3300))
        assertEquals(1300, previous(scroll = 2000))
        assertEquals(300, previous(scroll = 1300))
        assertEquals(0, previous(scroll = 300))
        assertEquals(null, previous(scroll = 0))
    }

    @Test
    fun `stepping back from inside a tall row keeps a page’s overlap so a line across the faded edge is read whole`() {
        // The end of a row whose content runs 1900 below its top is read from 2200, where the top edge fades 2200 to 2224.
        // From the row's top only down to 2300 is in view, so a line across 2224 would be whole at neither.
        val rows = rowsWithATallOne.copy(bottoms = listOf(1100, 3200, 3700))
        val fadedWindow = ReadingWindow(top = 24, overlap = 100)
        assertEquals(1324, previousStepTarget(scroll = 2200, rows = rows, viewportHeight = 1000, window = fadedWindow, maxValue = 3300))
        assertEquals(1300, previousStepTarget(scroll = 1324, rows = rows, viewportHeight = 1000, window = fadedWindow, maxValue = 3300))
        // Resting on a row, the edge fades nothing of the song, and the row before is stepped to whole from as far as can be read.
        assertEquals(300, previousStepTarget(scroll = 1300, rows = rows, viewportHeight = 1000, window = fadedWindow, maxValue = 3300))
    }

    @Test
    fun `a tall last row is paged through to the end of the song before the button goes on`() {
        val rows = rowsWithATallOne.copy(bottoms = listOf(1100, 3000, 5000))
        assertEquals(4000, next(scroll = 3300, rows = rows, maxValue = 4000))
        assertTrue(!isStepStop(4000, rows, maxValue = 4000))
        assertEquals(null, next(scroll = 4000, rows = rows, maxValue = 4000))
    }

    @Test
    fun `a row whose content runs past where the scroll ends steps to the end and no further`() {
        val rows = rowsWithATallOne.copy(bottoms = listOf(1100, 3000, 5200))
        assertEquals(4000, next(scroll = 3990, rows = rows, maxValue = 4000))
        assertEquals(null, next(scroll = 4000, rows = rows, maxValue = 4000))
    }

    @Test
    fun `rows laid out down the page under a scroll that cannot move have nothing to step to`() {
        // A song turned by column scrolls sideways from its first frame, before the layout says it is no strip: for that
        // frame its scroll is 360 wide and goes nowhere, while its rows are pages laid out down the screen.
        val offsets = listOf(0) + List(25) { 470 + it * 472 }
        val rows = SongRows(
            restingOffsets = offsets,
            bottoms = listOf(407, 823, 1285, 1706, 2193, 2636, 3203, 3656, 4147, 4553, 5091, 5468, 6016, 6507, 6977, 7421, 7857, 8395, 8913, 9339, 9716, 10264, 10755, 11161, 11699, 12001),
            stepOffsets = offsets,
            stepSections = offsets.indices.toList(),
            isSteppedByRow = true,
        )
        val window = ReadingWindow(overlap = 86).across(sides = 16)
        assertEquals(null, nextStepTarget(scroll = 0, rows = rows, viewportHeight = 360, window = window, maxValue = 0))
        assertEquals(null, previousStepTarget(scroll = 0, rows = rows, viewportHeight = 360, window = window, maxValue = 0))
    }

    @Test
    fun `sections taller than the screen are paged through to the end of the song`() {
        val sections = SongRows(stepOffsets = listOf(-24, 400, 2000), stepSections = listOf(0, 1, 2))
        val window = ReadingWindow(end = 50, overlap = 100)
        assertEquals(1300, next(scroll = 400, rows = sections, maxValue = 3000, window = window))
        assertEquals(2000, next(scroll = 1300, rows = sections, maxValue = 3000, window = window))
        // The last section has no stop after it, so it is paged through to the end of the song.
        assertEquals(2900, next(scroll = 2000, rows = sections, maxValue = 3000, window = window))
        assertEquals(3000, next(scroll = 2900, rows = sections, maxValue = 3000, window = window))
        // Short of the end by less than the empty space after the song, all of it has been on screen.
        assertEquals(null, next(scroll = 2960, rows = sections, maxValue = 3000, window = window))
        assertEquals(1100, previous(scroll = 2000, rows = sections, maxValue = 3000))
    }

    @Test
    fun `a section that fits what can be read is stepped past whole`() {
        // Further apart than a page, but no further than what can be read at once, so nothing between them is skipped.
        val sections = SongRows(stepOffsets = listOf(0, 950), stepSections = listOf(0, 1))
        assertEquals(950, next(scroll = 0, rows = sections, maxValue = 3000))
        assertEquals(0, previous(scroll = 950, rows = sections, maxValue = 3000))
    }

    @Test
    fun `a page begins with the start of a line where one is within reach`() {
        // A section taller than the screen whose lines start at 0, 400, 850 and 1300, right under the fade at the top.
        val section = SongRows(stepOffsets = listOf(0, 3000), stepSections = listOf(0, 1), lineTops = listOf(24, 424, 874, 1324))
        val window = ReadingWindow(top = 24, overlap = 100)
        assertEquals(850, next(scroll = 0, rows = section, window = window))
        assertEquals(1300, next(scroll = 850, rows = section, window = window))
        assertEquals(850, previousStepTarget(scroll = 1300, rows = section, viewportHeight = 1000, window = window, maxValue = 3300))
        // With no line starting within the page - a staff of tablature taller than it - the page is taken whole.
        assertEquals(2176, next(scroll = 1300, rows = section, window = window))
    }

    @Test
    fun `a page is never less than half of what can be read`() {
        assertEquals(500, ReadingWindow(overlap = 2000).pageHeight(viewportHeight = 1000))
        assertEquals(353 - 353 / 2, ReadingWindow(overlap = 204).pageHeight(viewportHeight = 353))
        assertEquals(353 - 120, ReadingWindow(overlap = 120).pageHeight(viewportHeight = 353))
        assertEquals(353 - 40, ReadingWindow(overlap = 40).pageHeight(viewportHeight = 353))
        assertEquals(700, ReadingWindow(top = 50, bottom = 150, overlap = 100).pageHeight(viewportHeight = 1000))
    }

    /** A line of 40. */
    private val lineWindow = ReadingWindow(overlap = 80)

    @Test
    fun `stops clamped close together are stepped past in one press`() {
        val rows = SongRows(stepOffsets = listOf(1000, 1010, 1020), stepSections = listOf(0, 1, 2))
        assertEquals(1020, nextStepTarget(scroll = 990, rows = rows, viewportHeight = 600, window = lineWindow, maxValue = 1020))
        assertEquals(null, nextStepTarget(scroll = 1020, rows = rows, viewportHeight = 600, window = lineWindow, maxValue = 1020))
        val back = previousStepTarget(scroll = 1020, rows = rows, viewportHeight = 600, window = lineWindow, maxValue = 1020)!!
        assertTrue(1020 - back >= 40)
        assertTrue(1020 - back <= 600)
    }

    @Test
    fun `a press just above a tall section pages into it rather than past it`() {
        val rows = SongRows(stepOffsets = listOf(1000, 5000), stepSections = listOf(0, 1))
        val target = nextStepTarget(scroll = 995, rows = rows, viewportHeight = 600, window = lineWindow, maxValue = 10_000)!!
        assertTrue(target in 1035..995 + 600)
    }

    @Test
    fun `a press a few pixels short of the end hands off`() {
        val rows = SongRows(stepOffsets = listOf(500, 3000), stepSections = listOf(0, 1))
        assertEquals(null, nextStepTarget(scroll = 1996, rows = rows, viewportHeight = 600, window = lineWindow.copy(end = 32), maxValue = 2000))
    }

    @Test
    fun `stops closer than a line are counted once`() {
        assertEquals(listOf(1020), reachableStops(SongRows(stepOffsets = listOf(1000, 1010, 1020)), maxValue = 4000, minGap = 40))
        assertEquals(listOf(0, 800, 1600), reachableStops(SongRows(stepOffsets = listOf(0, 800, 1600)), maxValue = 4000, minGap = 40))
    }

    @Test
    fun `the reader stays in the row their first section moves to`() {
        // Three rows starting with sections 0, 2 and 5, the reader resting on the second one.
        val before = SongRows(restingOffsets = listOf(300, 1300, 2300), bottoms = listOf(1000, 2000, 3000), stepOffsets = listOf(300, 1300, 2300), stepSections = listOf(0, 2, 5), isSteppedByRow = true)
        val anchor = readingAnchorOf(scroll = 1300, rows = before)
        assertEquals(ReadingAnchor(section = 2, offset = 0), anchor)
        // A narrower window puts sections 2 and 3 in a row of their own, starting at 1900, and section 4 in the next one.
        val after = SongRows(restingOffsets = listOf(300, 1100, 1900, 2700), bottoms = listOf(900, 1700, 2500, 3300), stepOffsets = listOf(300, 1100, 1900, 2700), stepSections = listOf(0, 1, 2, 4), isSteppedByRow = true)
        assertEquals(1900, anchoredScrollOffset(anchor!!, after, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        // A wider one joins the first two rows, and the reader's section is now in the first.
        val wider = SongRows(restingOffsets = listOf(300, 1300), bottoms = listOf(1000, 2000), stepOffsets = listOf(300, 1300), stepSections = listOf(0, 5), isSteppedByRow = true)
        assertEquals(300, anchoredScrollOffset(anchor, wider, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `the reader keeps their place inside a tall row as far as it reaches`() {
        val rows = SongRows(restingOffsets = listOf(300, 1300), bottoms = listOf(1000, 3300), stepOffsets = listOf(300, 1300), stepSections = listOf(0, 3), isSteppedByRow = true)
        val anchor = readingAnchorOf(scroll = 1800, rows = rows)!!
        assertEquals(ReadingAnchor(section = 3, offset = 500), anchor)
        val shorter = SongRows(restingOffsets = listOf(300, 1100), bottoms = listOf(900, 2400), stepOffsets = listOf(300, 1100), stepSections = listOf(0, 3), isSteppedByRow = true)
        assertEquals(1400, anchoredScrollOffset(anchor, shorter, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        val muchShorter = SongRows(restingOffsets = listOf(300, 1100), bottoms = listOf(900, 1800), stepOffsets = listOf(300, 1100), stepSections = listOf(0, 3), isSteppedByRow = true)
        assertEquals(1100, anchoredScrollOffset(anchor, muchShorter, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `the reader stays on their section as the card above the song comes and goes`() {
        val offer = listOf(RenderSection.BackingOffer(isPartial = false))
        // The card and three verses, a stop each, the reader on the second verse.
        val offered = SongRows(stepOffsets = listOf(0, 200, 900, 1600), stepSections = listOf(0, 1, 2, 3), sections = offer)
        val plain = SongRows(stepOffsets = listOf(0, 700, 1400), stepSections = listOf(0, 1, 2))
        val anchor = readingAnchorOf(scroll = 950, rows = offered)!!
        assertEquals(750, anchoredScrollOffset(anchor, plain, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        assertEquals(950, anchoredScrollOffset(readingAnchorOf(scroll = 750, rows = plain)!!, offered, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        // On the card itself they are at the song’s top without it, and at the song’s top they are shown the card.
        assertEquals(0, anchoredScrollOffset(readingAnchorOf(scroll = 100, rows = offered)!!, plain, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        assertEquals(0, anchoredScrollOffset(readingAnchorOf(scroll = 0, rows = plain)!!, offered, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        // Resting on the first verse under the card, they stay on it through a layout that changes neither.
        assertEquals(200, anchoredScrollOffset(readingAnchorOf(scroll = 200, rows = offered)!!, offered, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `the line being read is found again as the card above the song goes`() {
        val offer = listOf(RenderSection.BackingOffer(isPartial = false))
        val offered = SongRows(
            stepOffsets = listOf(0, 200),
            stepSections = listOf(0, 1),
            lineTops = listOf(0, 200, 300, 400),
            lineBottoms = listOf(180, 300, 400, 500),
            lineSections = listOf(0, 1, 1, 1),
            sections = offer,
        ).withPiecesOfLines()
        val plain = SongRows(stepOffsets = listOf(0), stepSections = listOf(0), lineTops = listOf(0, 100, 200), lineBottoms = listOf(100, 200, 300), lineSections = listOf(0, 0, 0)).withPiecesOfLines()
        assertEquals(150, anchoredScrollOffset(readingAnchorOf(scroll = 350, rows = offered)!!, plain, viewportHeight = 100, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `the reader in the header stays in it`() {
        val rows = SongRows(restingOffsets = listOf(300, 1300), bottoms = listOf(1000, 2000), stepOffsets = listOf(300, 1300), stepSections = listOf(0, 3), isSteppedByRow = true)
        assertEquals(ReadingAnchor(section = null, offset = 0), readingAnchorOf(scroll = 0, rows = rows))
        val anchor = readingAnchorOf(scroll = 200, rows = rows)!!
        val shorterHeader = rows.copy(stepOffsets = listOf(150, 1150))
        assertEquals(150, anchoredScrollOffset(anchor, shorterHeader, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `sections out of vertical order are anchored by position`() {
        // Two columns read top to bottom: sections 0 and 1 in the first, 2 and 3 in the second.
        val columns = SongRows(stepOffsets = listOf(-24, 800, -24, 600), stepSections = listOf(0, 1, 2, 3))
        assertEquals(ReadingAnchor(section = 3, offset = 100), readingAnchorOf(scroll = 700, rows = columns))
        // A single column stacks all four, and the reader is kept in section 3.
        val column = SongRows(stepOffsets = listOf(-24, 800, 1600, 2400), stepSections = listOf(0, 1, 2, 3))
        assertEquals(2500, anchoredScrollOffset(ReadingAnchor(section = 3, offset = 100), column, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        assertEquals(2000, anchoredScrollOffset(ReadingAnchor(section = 3, offset = 100), column, viewportHeight = 1000, maxValue = 2000, window = ReadingWindow()))
    }

    /** A strip whose second section, of six lines, is cut into three columns [slot] pixels apart. */
    private fun cutStrip(slot: Int) = List(5) { it * slot }.let { stops ->
        SongRows(
            restingOffsets = stops,
            bottoms = stops,
            stepOffsets = stops,
            stepSections = listOf(0, 1, 1, 1, 2),
            isSteppedByRow = true,
            isAcross = true,
            pieces = listOf(0 to 0, 1 to 0, 1 to 1, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 2 to 0).mapIndexed { index, (section, item) ->
                val column = listOf(0, 1, 1, 2, 2, 3, 3, 4)[index]
                SongPiece(start = stops[column] + 10, end = stops[column] + slot - 10, section = section, items = item..item)
            },
        )
    }

    @Test
    fun `the reader stays on the column of a cut section they were at`() {
        for (column in 0..4) {
            val anchor = readingAnchorOf(scroll = column * 600, rows = cutStrip(slot = 600))!!
            assertEquals(column * 400, anchoredScrollOffset(anchor, cutStrip(slot = 400), viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
        }
    }

    @Test
    fun `a song scrolled past while it was laid out anew is left on a column`() {
        val scrollState = ScrollState(initial = 1200)
        val behavior = RowSnapFlingBehavior(
            scrollState = scrollState,
            decay = splineBasedDecay(Density(1f)),
            defaultFling = object : FlingBehavior {
                override suspend fun ScrollScope.performFling(initialVelocity: Float) = initialVelocity
            },
        )
        behavior.onRowsPlaced(cutStrip(slot = 600), viewport = IntSize(1200, 1000))
        behavior.hold()
        behavior.onRowsPlaced(cutStrip(slot = 500), viewport = IntSize(1000, 1000))
        behavior.release(isPassed = true)
        assertEquals(1000, scrollState.value)
    }

    @Test
    fun `the reader at the start of a section stays with it where it now starts further down a column`() {
        val stops = listOf(0, 400, 800)
        val narrower = SongRows(
            restingOffsets = stops,
            bottoms = stops,
            stepOffsets = stops,
            stepSections = listOf(0, 1, 2),
            isSteppedByRow = true,
            isAcross = true,
            pieces = listOf(Triple(0, 0, 0), Triple(1, 1, 0), Triple(1, 2, 0), Triple(2, 2, 1)).map { (column, section, item) ->
                SongPiece(start = stops[column] + 10, end = stops[column] + 390, section = section, items = item..item)
            },
        )
        val anchor = ReadingAnchor(section = 2, offset = 0, line = LineAnchor(section = 2, item = 0, offset = 0, height = 380))
        assertEquals(400, anchoredScrollOffset(anchor, narrower, viewportHeight = 1000, maxValue = 800, window = ReadingWindow()))
    }

    @Test
    fun `the reader inside a page that goes on with a section stays on that page`() {
        val rows = SongRows(
            restingOffsets = listOf(0, 1000),
            bottoms = listOf(980, 2500),
            stepOffsets = listOf(0, 1000),
            stepSections = listOf(0, 0),
            isSteppedByRow = true,
            lineTops = List(25) { it * 100 },
            lineBottoms = List(25) { it * 100 + 80 },
            lineSections = List(25) { 0 },
        ).withPiecesOfLines()
        val anchor = readingAnchorOf(scroll = 1300, rows = rows)!!
        assertEquals(1300, anchoredScrollOffset(anchor, rows, viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
    }

    /** These rows of a single column with the pieces it is made of, one per line, which every real layout lists too. */
    private fun SongRows.withPiecesOfLines() = copy(
        pieces = lineTops.indices.map { line ->
            val item = line - lineSections.indexOf(lineSections[line])
            SongPiece(start = lineTops[line], end = lineBottoms[line], section = lineSections[line], items = item..item)
        },
    )

    /** A single section stepped to at 59, whose 400 lines of [lineHeight] start at 100. */
    private fun tallSection(lineHeight: Int) = SongRows(
        stepOffsets = listOf(59),
        stepSections = listOf(0),
        lineTops = List(400) { 100 + it * lineHeight },
        lineBottoms = List(400) { 100 + (it + 1) * lineHeight },
        lineSections = List(400) { 0 },
    ).withPiecesOfLines()

    @Test
    fun `a text size change inside a tall section keeps the line`() {
        // Line 30 is at the top of what is read, with 5 px of it above.
        val anchor = readingAnchorOf(scroll = 700 - 41 + 5, rows = tallSection(20), readingTop = 41)!!
        assertEquals(LineAnchor(section = 0, item = 30, offset = 5, height = 20), anchor.line)
        assertEquals(100 + 30 * 36 + 9 - 41, anchoredScrollOffset(anchor, tallSection(36), viewportHeight = 450, maxValue = 100_000, window = ReadingWindow(top = 41)))
        assertEquals(100 + 30 * 60 + 15 - 41, anchoredScrollOffset(anchor, tallSection(60), viewportHeight = 450, maxValue = 100_000, window = ReadingWindow(top = 41)))
    }

    @Test
    fun `shrinking the text inside a tall section never moves the reader to a later line`() {
        val anchor = readingAnchorOf(scroll = 100 + 30 * 36 - 41 + 5, rows = tallSection(36), readingTop = 41)!!
        assertEquals(700 + 2 - 41, anchoredScrollOffset(anchor, tallSection(20), viewportHeight = 450, maxValue = 100_000, window = ReadingWindow(top = 41)))
    }

    @Test
    fun `a reader on a stop stays on it`() {
        val rows = tallSection(20).copy(stepOffsets = listOf(59, 8100), stepSections = listOf(0, 1), lineSections = List(400) { 0 })
        val anchor = readingAnchorOf(scroll = 8100, rows = rows, readingTop = 41)!!
        assertEquals(ReadingAnchor(section = 1, offset = 0), anchor)
        val larger = tallSection(36).copy(stepOffsets = listOf(59, 14500), stepSections = listOf(0, 1))
        assertEquals(14500, anchoredScrollOffset(anchor, larger, viewportHeight = 450, maxValue = 100_000, window = ReadingWindow(top = 41)))
    }

    /** Rows 0 and 1 in a single column: sections 0 to 2 in the first, three lines of 100 px each from 300. */
    private val rowOfThreeSections = SongRows(
        restingOffsets = listOf(300, 1300),
        bottoms = listOf(1200, 2000),
        stepOffsets = listOf(300, 1300),
        stepSections = listOf(0, 3),
        isSteppedByRow = true,
        lineTops = List(9) { 300 + it * 100 },
        lineBottoms = List(9) { 400 + it * 100 },
        lineSections = List(9) { it / 3 },
    ).withPiecesOfLines()

    /** Sections 0 and 1 in the first row, section 2 in a row of its own from 1000, with lines of 150 px. */
    private fun sectionTwoInARowOfItsOwn(sectionTwoLines: Int = 3) = SongRows(
        restingOffsets = listOf(300, 1000, 1600),
        bottoms = listOf(900, 1450, 2200),
        stepOffsets = listOf(300, 1000, 1600),
        stepSections = listOf(0, 2, 3),
        isSteppedByRow = true,
        lineTops = List(6) { 300 + it * 100 } + List(sectionTwoLines) { 1000 + it * 150 },
        lineBottoms = List(6) { 400 + it * 100 } + List(sectionTwoLines) { 1150 + it * 150 },
        lineSections = List(6) { it / 3 } + List(sectionTwoLines) { 2 },
    ).withPiecesOfLines()

    @Test
    fun `a line is found in the row its section moved to`() {
        // The reader is 20 px into the second line of section 2.
        val anchor = readingAnchorOf(scroll = 1020, rows = rowOfThreeSections)!!
        assertEquals(LineAnchor(section = 2, item = 1, offset = 20, height = 100), anchor.line)
        assertEquals(1150 + 30, anchoredScrollOffset(anchor, sectionTwoInARowOfItsOwn(), viewportHeight = 200, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `a line the new layout has no piece of is looked for where its section is`() {
        val anchor = readingAnchorOf(scroll = 1020, rows = rowOfThreeSections)!!
        // Section 2 folded to a single piece, which its row starts with.
        val folded = sectionTwoInARowOfItsOwn(sectionTwoLines = 1)
        assertEquals(1000, anchoredScrollOffset(anchor, folded, viewportHeight = 200, maxValue = 4000, window = ReadingWindow()))
        // Nothing of section 2 at all, whose stop then stands in for it.
        val byStop = anchor.copy(line = null)
        val gone = sectionTwoInARowOfItsOwn(sectionTwoLines = 0)
        assertEquals(anchoredScrollOffset(byStop, gone, viewportHeight = 200, maxValue = 4000, window = ReadingWindow()), anchoredScrollOffset(anchor, gone, viewportHeight = 200, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `a step back brings a system of tablature cut across by the top edge in whole`() {
        // Systems of 203 px in a view of 352, the one from 611 to 814 cut at the top of the last page.
        val tab = SongRows(
            stepOffsets = listOf(0),
            stepSections = listOf(0),
            lineTops = listOf(2, 205, 408, 611, 814),
            lineBottoms = listOf(205, 408, 611, 814, 1017),
            lineSections = List(5) { 0 },
        )
        val back = previousStepTarget(scroll = 649, rows = tab, viewportHeight = 376, window = ReadingWindow(top = 24, end = 8, overlap = 58), maxValue = 649)!!
        assertTrue(back + 376 >= 814 && back + 24 <= 611, "The system from 611 to 814 is not whole at $back.")
    }

    @Test
    fun `a song not laid out yet has no anchor`() {
        assertEquals(null, readingAnchorOf(scroll = 100, rows = SongRows()))
        assertEquals(null, anchoredScrollOffset(ReadingAnchor(section = 1, offset = 0), SongRows(), viewportHeight = 1000, maxValue = 4000, window = ReadingWindow()))
    }

    @Test
    fun `stops too close to the end of the song are counted once where it ends`() {
        val column = SongRows(stepOffsets = listOf(-24, 800, 1600, 2400))
        assertEquals(listOf(0, 800, 1600, 2400), reachableStops(column, maxValue = 4000))
        assertEquals(listOf(0, 800, 1500), reachableStops(column, maxValue = 1500))
        // Columns read top to bottom list their sections out of vertical order.
        assertEquals(listOf(0, 600, 800), reachableStops(SongRows(stepOffsets = listOf(-24, 800, -24, 600)), maxValue = 4000))
        // A song that does not scroll has a single place to be.
        assertEquals(listOf(0), reachableStops(column, maxValue = 0))
        assertEquals(emptyList(), reachableStops(SongRows(), maxValue = 4000))
    }

    @Test
    fun `the progress follows the scroll between the stops`() {
        val stops = listOf(0, 800, 1600)
        // The song opens on its first stop.
        assertEquals(0f, stopProgress(scroll = 0, stops = stops))
        assertEquals(0.5f, stopProgress(scroll = 400, stops = stops))
        assertEquals(1f, stopProgress(scroll = 800, stops = stops))
        assertEquals(1.25f, stopProgress(scroll = 1000, stops = stops))
        assertEquals(2f, stopProgress(scroll = 2500, stops = stops))
        assertEquals(0f, stopProgress(scroll = 500, stops = emptyList()))
    }

    @Test
    fun `the first stop is rested on at the top of the padded scroll`() {
        val rows = SongRows(
            restingOffsets = listOf(0, 1000),
            bottoms = listOf(900, 1800),
            stepOffsets = listOf(0, 1000),
            isSteppedByRow = true,
        ).belowPadding(topPadding = 8)
        assertEquals(listOf(0, 1008), rows.restingOffsets)
        assertEquals(listOf(0, 1008), rows.stepOffsets)
        assertEquals(listOf(908, 1808), rows.bottoms)
        // A single column is stepped to just above each section, the first of which is above the top of the song.
        val column = SongRows(stepOffsets = listOf(-24, 476), lineTops = listOf(0, 500)).belowPadding(topPadding = 8)
        assertEquals(listOf(0, 484), column.stepOffsets)
        assertEquals(listOf(8, 508), column.lineTops)
    }

    @Test
    fun `the progress dots are centered where they fit and scrolled to the mark where not`() {
        assertEquals(20f, stepProgressOffset(contentHeight = 60f, availableHeight = 100f, markCenter = 30f))
        // The mark is kept in the middle, as far as the ends of the column let it be.
        assertEquals(0f, stepProgressOffset(contentHeight = 300f, availableHeight = 100f, markCenter = 6f))
        assertEquals(-100f, stepProgressOffset(contentHeight = 300f, availableHeight = 100f, markCenter = 150f))
        assertEquals(-200f, stepProgressOffset(contentHeight = 300f, availableHeight = 100f, markCenter = 294f))
        // Exactly fitting is both, so growing past the room does not jump.
        assertEquals(0f, stepProgressOffset(contentHeight = 100f, availableHeight = 100f, markCenter = 94f))
    }

    @Test
    fun `a strip steps one column at a time and ends once its last columns are on screen`() {
        val rows = SongRows(
            restingOffsets = listOf(0, 420, 840),
            bottoms = listOf(0, 420, 840),
            stepOffsets = listOf(0, 420, 840),
            stepSections = listOf(0, 1, 2),
            isSteppedByRow = true,
            isAcross = true,
        )
        val window = ReadingWindow(top = 30, bottom = 40, end = 16, overlap = 100).across(sides = 0)
        assertEquals(420, nextStepTarget(0, rows, viewportHeight = 1_000, window = window, maxValue = 420))
        assertEquals(null, nextStepTarget(420, rows, viewportHeight = 1_000, window = window, maxValue = 420))
        assertEquals(0, previousStepTarget(420, rows, viewportHeight = 1_000, window = window, maxValue = 420))
        assertEquals(420f, snappedScrollTarget(start = 0f, target = 300f, rows = rows, viewportHeight = 1_000, window = window, maxValue = 420))
        assertEquals(listOf(0, 420), reachableStops(rows, maxValue = 420, minGap = window.lineHeight))
    }
}
