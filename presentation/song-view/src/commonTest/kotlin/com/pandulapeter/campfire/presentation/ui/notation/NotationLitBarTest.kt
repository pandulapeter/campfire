/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotationLitBarTest {

    private val staff = NotationStaff(
        barLines = listOf(80f, 164f, 168f, 264f).map { NotationUpright(x = it, y = 47f, endY = 23f) },
        musicStart = 50f,
    )
    private val notes = listOf(56f, 100f, 140f, 180f, 250f).mapIndexed { index, x -> NotationNoteBox(offset = index, left = x - 12, top = 10f, right = x + 12, bottom = 60f) }

    @Test
    fun `a bar is lit between the bar lines beside its notes`() {
        assertEquals(Rect(80f, 20f, 164f, 50f), staff.litBarOf(notes, setOf(1, 2)))
        // The last note's box reaches past the line after it, and a double bar's nearer line opens the bar.
        assertEquals(Rect(168f, 20f, 264f, 50f), staff.litBarOf(notes, setOf(3, 4)))
    }

    @Test
    fun `a first bar with no bar line before it is lit from its first note or rest`() {
        assertEquals(Rect(44f, 20f, 80f, 50f), staff.litBarOf(notes, setOf(0)))
    }

    @Test
    fun `a fret is the nearest note’s over or under it`() {
        val staffNote = NotationNoteBox(offset = 1, left = 40f, top = 20f, right = 56f, bottom = 50f)
        val tabNote = NotationNoteBox(offset = 2, left = 40f, top = 120f, right = 56f, bottom = 130f)
        val next = NotationNoteBox(offset = 3, left = 64f, top = 100f, right = 80f, bottom = 110f)
        assertEquals(tabNote, listOf(staffNote, tabNote, next).boxOfFret(x = 48f, y = 105f))
        assertNull(listOf(staffNote, tabNote, next).boxOfFret(x = 60f, y = 105f))
    }

    @Test
    fun `a bar of another system is not lit`() {
        assertNull(staff.litBarOf(notes, setOf(9)))
        assertNull(NotationStaff().litBarOf(notes, setOf(1)))
    }
}
