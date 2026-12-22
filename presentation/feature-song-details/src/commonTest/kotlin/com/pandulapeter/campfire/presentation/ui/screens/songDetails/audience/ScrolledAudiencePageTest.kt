/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A song of [LINES] lines of 10 pixels, read on a screen of [SCREEN] of them, a third of the way down it. */
internal class ScrolledAudiencePageTest {

    private val pieces = List(LINES) { SongPiece(start = it * 10, end = it * 10 + 10, section = it / 4, items = (it % 4)..(it % 4)) }

    @Test
    fun `the page stands still until its last line is read and the next one begins with it`() {
        val pages = scrollThrough(0..(LINES - SCREEN) * 10)
        assertEquals(0..8, pages.first())
        val turns = pages.zip(pages.drop(1)).map { (page, next) -> page.last to next.first }
        // The last turn comes as soon as the column stops, whatever line is read then.
        turns.dropLast(1).forEach { (last, first) -> assertEquals(last, first) }
        assertTrue(turns.last().second < turns.last().first)
    }

    @Test
    fun `every line of the song is on a page while it is read and the last page has the end`() {
        var held: List<SongPiece>? = null
        for (scroll in 0..(LINES - SCREEN) * 10) {
            val page = pageAt(scroll, held).also { held = it }
            if (scroll > 0) assertTrue(pieces.first { it.end > scroll + SCREEN * 10 / 3 } in page)
        }
        assertEquals(pieces.last(), held?.last())
    }

    @Test
    fun `going back to the top shows the first page again`() {
        val later = pageAt(150, null)
        assertEquals(0..8, linesOf(pageAt(0, later)))
    }

    @Test
    fun `a new text size keeps the lines that are held`() {
        val held = pageAt(0, null)
        val larger = pieces.map { it.copy(start = it.start * 2, end = it.end * 2) }
        val page = scrolledAudiencePage(held = held, pieces = larger, shown = larger.take(5), readingLine = 30, isAtStart = true, isAtEnd = false)
        assertEquals(0..8, page.first().line..page.last().line)
        assertEquals(larger.take(9), page)
    }

    @Test
    fun `a single line that fills the screen is a page of its own`() {
        val long = listOf(SongPiece(start = 0, end = 500, section = 0, items = 0..0), SongPiece(start = 500, end = 1000, section = 0, items = 1..1))
        val first = scrolledAudiencePage(held = null, pieces = long, shown = long.take(1), readingLine = 30, isAtStart = true, isAtEnd = false)
        assertEquals(long.take(1), first)
        assertEquals(long.takeLast(1), scrolledAudiencePage(held = first, pieces = long, shown = long.takeLast(1), readingLine = 560, isAtStart = false, isAtEnd = false))
    }

    private fun scrollThrough(scrolls: IntRange): List<IntRange> {
        var held: List<SongPiece>? = null
        return scrolls.map { linesOf(pageAt(it, held).also { page -> held = page }) }.distinct()
    }

    private fun pageAt(scroll: Int, held: List<SongPiece>?) = scrolledAudiencePage(
        held = held,
        pieces = pieces,
        shown = pieces.filter { it.start >= scroll && it.end <= scroll + SCREEN * 10 },
        readingLine = scroll + SCREEN * 10 / 3,
        isAtStart = scroll == 0,
        isAtEnd = scroll == (LINES - SCREEN) * 10,
    )

    private fun linesOf(page: List<SongPiece>) = page.first().line..page.last().line

    private val SongPiece.line get() = section * 4 + items.first

    private companion object {
        const val LINES = 40
        const val SCREEN = 9
    }
}
