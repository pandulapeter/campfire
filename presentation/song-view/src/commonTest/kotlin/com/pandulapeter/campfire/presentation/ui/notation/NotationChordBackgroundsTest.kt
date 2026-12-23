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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotationChordBackgroundsTest {

    @Test
    fun `symbols with room between them have whole backgrounds`() {
        val (first, second) = chordBackgroundsOf(listOf(name(10f, 20f), name(40f, 50f)))
        val margin = 10f - first.left
        assertTrue(margin > 0f)
        listOf(first.right - 20f, 40f - second.left, second.right - 50f).forEach { assertEquals(margin, it, absoluteTolerance = 0.001f) }
    }

    @Test
    fun `backgrounds that would touch are cut back but never into a name`() {
        val (first, second) = chordBackgroundsOf(listOf(name(10f, 20f), name(22f, 30f)))
        assertTrue(first.right < second.left)
        assertTrue(first.right >= 20f && second.left <= 22f)
        val (tight, next) = chordBackgroundsOf(listOf(name(10f, 20f), name(20.5f, 30f)))
        assertEquals(20f to 20.5f, tight.right to next.left)
    }

    @Test
    fun `a symbol of another line of the tune cuts nothing back`() {
        val whole = chordBackgroundsOf(listOf(name(10f, 20f))).single()
        assertEquals(whole, chordBackgroundsOf(listOf(name(10f, 20f), name(21f, 30f, baseline = 80f))).first())
    }

    private fun name(left: Float, right: Float, baseline: Float = 10f) = NotationChordName(left = left, right = right, baseline = baseline, fontSize = 12f)
}
