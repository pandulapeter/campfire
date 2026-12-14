/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.ReadingWindow
import com.pandulapeter.campfire.presentation.ui.songView.BackingHeardLine
import com.pandulapeter.campfire.presentation.ui.songView.GridLinePlace
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.TunePlaces
import com.pandulapeter.campfire.presentation.ui.songView.pieceOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class BackingFollowTest {

    private val window = ReadingWindow(top = 40, overlap = 80)

    private fun line(start: Int, section: Int = 0) = SongPiece(start = start, end = start + 40, section = section, items = 0..0)

    private fun paged(played: SongPiece, scroll: Int, rows: SongRows, maxValue: Int = 2_000) =
        backingFollowTargetOf(played, scroll, viewport = 400, maxValue = maxValue, rows = rows, window = window, isContinuous = false)

    private fun continuous(played: SongPiece, scroll: Int, maxValue: Int = 2_000) =
        backingFollowTargetOf(played, scroll, viewport = 600, maxValue = maxValue, rows = SongRows(), window = window, isContinuous = true)

    @Test
    fun `following waits for another section once the reader moves the song`() {
        val suspended = BackingFollow().movedByReader(heard = 3)
        assertTrue(suspended.isSuspended)
        assertTrue(suspended.heard(3).isSuspended)
        assertFalse(suspended.heard(4).isSuspended)
    }

    @Test
    fun `a move before any section is heard leaves following on`() = assertFalse(BackingFollow().movedByReader(heard = null).isSuspended)

    @Test
    fun `a move while suspended waits for a section other than the one then heard`() {
        val moved = BackingFollow().movedByReader(heard = 3).movedByReader(heard = 4)
        assertTrue(moved.heard(4).isSuspended)
        assertFalse(moved.heard(5).isSuspended)
    }

    @Test
    fun `in pages a line on the page moves nothing and one past it turns the page to its row`() {
        val rows = SongRows(restingOffsets = listOf(0, 400, 800), stepOffsets = listOf(0, 400, 800), isSteppedByRow = true)
        assertNull(paged(line(300), scroll = 0, rows = rows))
        assertEquals(400, paged(line(450), scroll = 0, rows = rows))
        assertEquals(0, paged(line(100), scroll = 400, rows = rows))
        assertEquals(800, paged(line(820), scroll = 0, rows = rows))
    }

    @Test
    fun `in pages a line the screen’s bars cover turns the page`() {
        val rows = SongRows(restingOffsets = listOf(0, 340), stepOffsets = listOf(0, 340), isSteppedByRow = true)
        assertNull(paged(line(340), scroll = 0, rows = rows))
        assertEquals(340, backingFollowTargetOf(line(340), 0, 400, 2_000, rows, window.copy(bottom = 40), isContinuous = false))
    }

    @Test
    fun `in a stop taller than the screen the page turns to the line under the top fade`() {
        val rows = SongRows(stepOffsets = listOf(0, 400))
        assertEquals(860, paged(line(900), scroll = 400, rows = rows))
    }

    @Test
    fun `a turn never goes past the song’s end`() {
        val rows = SongRows(stepOffsets = listOf(0, 400))
        assertEquals(500, paged(line(900), scroll = 0, rows = rows, maxValue = 500))
    }

    @Test
    fun `in a strip the column heard moves to the screen’s start once the one before it is played`() {
        val rows = SongRows(restingOffsets = listOf(0, 300, 600), stepOffsets = listOf(0, 300, 600), isSteppedByRow = true, isAcross = true)
        assertNull(paged(line(100), scroll = 0, rows = rows))
        assertEquals(300, paged(line(320), scroll = 0, rows = rows))
        assertNull(paged(line(320), scroll = 300, rows = rows))
        assertEquals(500, paged(line(650), scroll = 300, rows = rows, maxValue = 500))
        assertNull(paged(line(520), scroll = 500, rows = rows, maxValue = 500))
        assertEquals(0, paged(line(100), scroll = 300, rows = rows))
    }

    @Test
    fun `in one column a line in the reading band moves nothing`() {
        assertNull(continuous(line(100), scroll = 0))
        assertNull(continuous(line(410), scroll = 0))
    }

    @Test
    fun `in one column a line leaving the band is brought a third of the way down`() {
        assertEquals(300, continuous(line(500), scroll = 0))
        assertEquals(300, continuous(line(500), scroll = 480))
    }

    @Test
    fun `in one column the song’s top is never scrolled past`() = assertNull(continuous(line(20), scroll = 0))

    @Test
    fun `a tune’s later staff system out of view is followed by the rules of a line and back`() {
        // A tune taller than the screen, a system to a slot of its section; the bar heard is written in its third system.
        val systems = List(4) { item -> SongPiece(start = item * 300, end = item * 300 + 300, section = 0, items = item..item) }
        val places = TunePlaces(first = GridLinePlace(0, 0), notes = mapOf(10 to GridLinePlace(0, 1), 20 to GridLinePlace(0, 3)))
        val rows = SongRows(stepOffsets = listOf(0), pieces = systems, tunes = mapOf("X:1" to places))
        val heard = rows.pieceOf(BackingHeardLine.Tune(tune = "X:1", notes = setOf(20)))!!
        assertEquals(860, paged(heard, scroll = 0, rows = rows))
        assertEquals(700, continuous(heard, scroll = 0))
        assertEquals(260, paged(rows.pieceOf(BackingHeardLine.Tune(tune = "X:1", notes = setOf(10)))!!, scroll = 860, rows = rows))
    }
}
