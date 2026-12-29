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

import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** Songs of made-up sections, lines, windows, and text sizes, walked from one end to the other with a pedal alone. */
class StepCoverageTest {

    @Test
    fun `every line of a song stepped by its sections is whole on one of the screens stepped to`() = assertEveryLineShown(isSteppedByRow = false)

    @Test
    fun `every line of a song stepped by its rows is whole on one of the screens stepped to`() = assertEveryLineShown(isSteppedByRow = true)

    private fun assertEveryLineShown(isSteppedByRow: Boolean) {
        val songs = (0 until SONG_COUNT).mapNotNull { seed -> generatedSong(Random(seed), isSteppedByRow)?.let { seed to it } }
        assertTrue(songs.size > SONG_COUNT / 2, "Only ${songs.size} songs are stepped through")
        songs.forEach { (seed, song) -> assertEveryLineShown(seed, song) }
    }

    private fun assertEveryLineShown(seed: Int, song: GeneratedSong) {
        val forward = song.walk(from = 0) { nextStepTarget(it, song.rows, song.viewportHeight, song.window, song.maxValue) }
        val back = song.walk(from = song.maxValue) { previousStepTarget(it, song.rows, song.viewportHeight, song.window, song.maxValue) }
        song.lines.forEach { line ->
            assertTrue(forward.any { song.isWhole(line, scroll = it) }, "Song $seed stepped on through $forward never shows $line.")
            assertTrue(back.any { song.isWhole(line, scroll = it) }, "Song $seed stepped back through $back never shows $line.")
        }
    }

    private class GeneratedSong(val rows: SongRows, val lines: List<IntRange>, val viewportHeight: Int, val window: ReadingWindow, val maxValue: Int) {

        fun walk(from: Int, step: (Int) -> Int?): List<Int> = generateSequence(from, step).take(MAX_STEPS).toList()
            .also { assertTrue(it.size < MAX_STEPS, "The walk does not end.") }

        /** Clear of the bars at the bottom, and of the top edge's fade, which covers only what is scrolled past the row's top. */
        fun isWhole(line: IntRange, scroll: Int) = line.first >= scroll + minOf(window.top, rows.scrolledIntoRow(scroll)) - ROUNDING &&
            line.last <= scroll + viewportHeight - window.bottom + ROUNDING
    }

    /** Null for a window too small to read a few lines in, which is stepped through half a screen at a time as well as it can be. */
    private fun generatedSong(random: Random, isSteppedByRow: Boolean): GeneratedSong? {
        val lineHeight = random.nextInt(20, 90)
        val viewportHeight = random.nextInt(300, 2_200)
        val window = ReadingWindow(top = random.nextInt(16, 90), bottom = random.nextInt(0, 150), end = random.nextInt(16, 60), overlap = 2 * lineHeight)
        if (window.visibleHeight(viewportHeight) < 5 * lineHeight) return null
        val stops = mutableListOf<Int>()
        val bottoms = mutableListOf<Int>()
        val lines = mutableListOf<IntRange>()
        var y = window.top
        repeat(random.nextInt(1, 10)) { section ->
            stops += if (section == 0) 0 else if (isSteppedByRow) y else y - window.top
            if (isSteppedByRow && section > 0) y += window.top
            repeat(random.nextInt(1, 41)) {
                val height = lineHeight * random.nextInt(1, 3)
                lines += y..y + height
                y += height
            }
            bottoms += y
            // A row is followed by the space that keeps the next one out of view, a section by the gap before the next one.
            y = if (isSteppedByRow) maxOf(y + 20, stops.last() + viewportHeight) else y + random.nextInt(5, 41)
        }
        val height = (if (isSteppedByRow) y else bottoms.last()) + window.bottom + window.end
        return GeneratedSong(
            rows = SongRows(
                restingOffsets = if (isSteppedByRow) stops else emptyList(),
                bottoms = if (isSteppedByRow) bottoms else emptyList(),
                stepOffsets = stops,
                stepSections = stops.indices.toList(),
                isSteppedByRow = isSteppedByRow,
                lineTops = if (isSteppedByRow) emptyList() else lines.map { it.first },
            ),
            lines = lines,
            viewportHeight = viewportHeight,
            window = window,
            maxValue = (height - viewportHeight).coerceAtLeast(0),
        )
    }

    private companion object {
        const val SONG_COUNT = 4_000
        const val MAX_STEPS = 1_000
        const val ROUNDING = 2
    }
}
