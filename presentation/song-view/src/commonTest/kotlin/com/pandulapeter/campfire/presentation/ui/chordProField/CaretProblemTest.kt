/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CaretProblemTest {

    @Test
    fun `a caret before or inside a stretch names it by the character after the caret`() {
        assertEquals(FIRST to 4, problemAtCaret(4, PROBLEMS))
        assertEquals(FIRST to 6, problemAtCaret(6, PROBLEMS))
    }

    @Test
    fun `a caret just past a stretch names it by its last character`() {
        assertEquals(FIRST to 7, problemAtCaret(8, PROBLEMS))
    }

    @Test
    fun `a caret between two stretches that touch names the one after it`() {
        assertEquals(SECOND to 12, problemAtCaret(12, PROBLEMS + FieldProblem(range = 10..11, reason = REASON)))
    }

    @Test
    fun `a caret away from every stretch names none`() {
        assertNull(problemAtCaret(3, PROBLEMS))
        assertNull(problemAtCaret(9, PROBLEMS))
    }

    private companion object {
        val REASON = FieldProblem.Reason.Notation("Bad")
        val FIRST = FieldProblem(range = 4..7, reason = REASON)
        val SECOND = FieldProblem(range = 12..14, reason = REASON)
        val PROBLEMS = listOf(FIRST, SECOND)
    }
}
