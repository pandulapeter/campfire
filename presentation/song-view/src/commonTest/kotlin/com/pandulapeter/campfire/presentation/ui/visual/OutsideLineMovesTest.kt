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
        assertEquals(0, moves.of(typedLines = null, text = "a\nbc", draftMoves = 0))
        // The pane's own split.
        assertEquals(0, moves.of(typedLines = null, text = "a\nb\nc", draftMoves = 0))
        // An undo of a word typed, the lines where they were.
        assertEquals(0, moves.of(typedLines = null, text = "a\nb\nC", draftMoves = 1))
        // The pane's own join, after it.
        assertEquals(0, moves.of(typedLines = null, text = "a\nbC", draftMoves = 1))
        // An undo of the join.
        assertEquals(1, moves.of(typedLines = null, text = "a\nb\nC", draftMoves = 2))
        assertEquals(1, moves.of(typedLines = null, text = "a\nb\nC", draftMoves = 2))
    }

    @Test
    fun `a change from outside that keeps the number of lines is counted where it puts another line where the one typed into was`() {
        val moves = OutsideLineMoves()
        val verseFirst = "{start_of_verse}\nOne\n{end_of_verse}\n{start_of_chorus}\nTwo\n{end_of_chorus}"
        val chorusFirst = "{start_of_chorus}\nTwo\n{end_of_chorus}\n{start_of_verse}\nOne\n{end_of_verse}"
        assertEquals(0, moves.of(typedLines = 1..1, text = verseFirst, draftMoves = 0))
        // An undo of a part moved: as many lines, another part's words where the line typed into was.
        assertEquals(1, moves.of(typedLines = 1..1, text = chorusFirst, draftMoves = 1))
        // An undo elsewhere, the line typed into as it was.
        assertEquals(1, moves.of(typedLines = 1..1, text = chorusFirst.replace("One", "One!"), draftMoves = 2))
        // An undo of the words typed into the line, which its field follows.
        assertEquals(1, moves.of(typedLines = 1..1, text = chorusFirst.replace("One", "One!").replace("Two", "Tw"), draftMoves = 3))
    }

    @Test
    fun `a change from outside within the lines of an item typed as written keeps the typing`() {
        val moves = OutsideLineMoves()
        val tab = "{start_of_tab}\ne|--0--|\nB|--1--|\n{end_of_tab}\nWords"
        assertEquals(0, moves.of(typedLines = 0..3, text = tab, draftMoves = 0))
        // An undo of frets typed on two of its lines.
        assertEquals(0, moves.of(typedLines = 0..3, text = tab.replace("0", "3").replace("1", "5"), draftMoves = 1))
        // An undo reaching past it too.
        assertEquals(1, moves.of(typedLines = 0..3, text = tab.replace("Words", "Word"), draftMoves = 2))
    }
}
