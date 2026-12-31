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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The promises a song's page makes to a reader with nothing but a pedal, held to over made-up songs laid out by the app's own
 * search and placement ([GeneratedPage]): in pages, turned by column, and in one column, at any size of the window and the text.
 */
class GeneratedPageTest {

    @Test
    fun `every line that fits the screen is whole on it on the way through a song and on the way back`() = forEachSong { sections, random ->
        // A song in one column is moved by a nudge rather than stepped through.
        val page = GeneratedPage(sections, generatedSetup(random, isContinuous = false))
        for (rests in listOf(page.restsOnTheWayOn(), page.restsOnTheWayBack())) {
            page.rows.pieces.filterNot(page::isTooTall).forEach { line ->
                assertTrue(rests.any { page.isWhole(line, it) }, "$line is never whole at $rests: $page")
            }
        }
    }

    @Test
    fun `a song that fits the page without the step buttons is read whole however it is turned`() = forEachSong { sections, random ->
        val setup = generatedSetup(random, isContinuous = false)
        // Fullscreen has no buttons, so what it shows of the same page is all that the page holds.
        val isWhole = GeneratedPage(sections, setup.copy(isFullscreen = true)).maxValue == 0
        for (turnsByColumn in listOf(false, true)) {
            val page = GeneratedPage(sections, setup.copy(isFullscreen = false, turnsByColumn = turnsByColumn, keepsButtons = false))
            assertEquals(isWhole, page.maxValue == 0, "Whole on the page alone: $isWhole, and beside the step buttons not the same: $page")
            assertEquals(!isWhole, page.hasButtonRoom, "Room is left for the buttons only where there are any: $page")
            assertEquals(isWhole, page.rows.isReadWhole, "What keeps the buttons away while the page grows: $page")
            val kept = GeneratedPage(sections, page.setup.copy(keepsButtons = true))
            assertTrue(kept.hasButtonRoom, "Buttons that are there whatever the song is stand over it: $kept")
            assertEquals(kept.maxValue == 0, kept.rows.isReadWhole, "What says that nothing is left to step to beside buttons that are always there: $kept")
        }
    }

    @Test
    fun `columns as narrow as the widest line wrap nothing and are taken only where they save a step`() {
        var savingCount = 0
        forEachSong { sections, random ->
            val setup = generatedSetup(random, isContinuous = false)
            val page = GeneratedPage(sections, setup)
            // With the least width at the narrow one's no column is narrower than that.
            val wider = GeneratedPage(sections, setup, leastColumnWidth = 288)
            if (page.columns == wider.columns && page.rows.stepOffsets == wider.rows.stepOffsets) return@forEachSong
            savingCount++
            assertTrue(page.stopCount < wider.stopCount, "Set otherwise for ${page.stopCount} steps rather than ${wider.stopCount}: $page")
            assertFalse(page.isWrapping, "A line wraps: $page")
        }
        assertTrue(savingCount > 0, "No song was set in narrower columns.")
    }

    @Test
    fun `a step back from a stop returns to the one the step on came from`() = forEachSong { sections, random ->
        val page = GeneratedPage(sections, generatedSetup(random, isContinuous = false))
        // Inside a stop taller than the screen a step goes by the page, whose lines need not start at the same places both ways.
        page.restsOnTheWayOn().filter(page::isStop).zipWithNext().filter { (from, to) -> page.next(from) == to }.forEach { (from, to) ->
            assertClose(from, checkNotNull(page.previous(to)), "A step on from $from to $to and one back: $page")
        }
    }

    @Test
    fun `a place a step comes to rest at is one nothing moves the song from`() = forEachSong { sections, random ->
        val page = GeneratedPage(sections, generatedSetup(random))
        page.rests().forEach { rest ->
            assertEquals(rest, page.settled(rest), "A fling ending where a step does: $page")
            val again = page.placeOf(page.anchorAt(rest))
            // The empty space after a song's last line is nothing to come back to.
            if (rest == page.maxValue) assertTrue(rest - again in 0..page.window.end, "The end of the song laid out again is $again: $page")
            else assertClose(rest, again, "The same layout again: $page")
        }
    }

    @Test
    fun `a new layout keeps the reader’s line on the screen and rests as a fling would`() = forEachSong { sections, random ->
        val before = GeneratedPage(sections, generatedSetup(random))
        val after = GeneratedPage(sections, generatedSetup(random, isContinuous = before.setup.isContinuous))
        before.rests().forEach { rest ->
            val anchor = before.anchorAt(rest)
            val place = after.placeOf(anchor)
            assertEquals(place, after.settled(place), "Laid out from $before at $rest, the song does not rest in $after")
            val line = after.pieceOf(anchor) ?: return@forEach assertEquals(0, place, "Above the song’s first line in $before, and not in $after")
            val isKept = if (before.isStop(rest) && !after.isTooTall(line)) after.isWhole(line, place) else after.isPartlyInView(line, place)
            assertTrue(isKept, "The reader of $before at $rest was reading $line, which is not in view at $place: $after")
        }
    }

    private fun assertClose(expected: Int, actual: Int, message: String) =
        assertTrue(actual - expected in -1..1, "$message was $actual rather than $expected")

    private fun forEachSong(check: (sections: List<List<GeneratedLine>>, random: Random) -> Unit) = repeat(SONGS) { seed ->
        val random = Random(seed)
        try {
            check(generatedSections(random), random)
        } catch (failure: Throwable) {
            throw AssertionError("Seed $seed: ${failure.message}", failure)
        }
    }

    private companion object {
        const val SONGS = 2_000
    }
}
