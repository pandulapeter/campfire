/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import kotlin.test.Test
import kotlin.test.assertEquals

class OutsideLineMovesTest {

    @Test
    fun `only a change from outside into another number of lines is counted`() {
        val moves = OutsideLineMoves()
        assertEquals(0, moves.of("a\nbc", draftMoves = 0))
        // The pane's own split.
        assertEquals(0, moves.of("a\nb\nc", draftMoves = 0))
        // An undo of a word typed, the lines where they were.
        assertEquals(0, moves.of("a\nb\nC", draftMoves = 1))
        // The pane's own join, after it.
        assertEquals(0, moves.of("a\nbC", draftMoves = 1))
        // An undo of the join.
        assertEquals(1, moves.of("a\nb\nC", draftMoves = 2))
        assertEquals(1, moves.of("a\nb\nC", draftMoves = 2))
    }
}
