/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals

class GridStrumsTest {

    @Test
    fun `a strum row is arrows and the chords among them`() {
        assertEquals(
            listOf(
                GridToken.Bar("|S"),
                GridToken.Strum("dn~up", listOf("↓", "↑")),
                GridToken.Strum("~u+", listOf("", "↑")),
                GridToken.Beat,
                GridToken.Strum("x", listOf("×")),
                GridToken.Bar("|"),
                GridToken.Chord("Am"),
                GridToken.Strum("dxs+", listOf("↓")),
                GridToken.Bar("|"),
            ),
            ChordProTokens.parseGridTokens("|S dn~up ~u+ . x | Am dxs+ |"),
        )
        assertEquals(GridToken.Text("x2!"), ChordProTokens.parseGridTokens("|s d u | x2!").last())
        assertEquals(GridToken.Strum("u", listOf("↑")), ChordProTokens.parseGridTokens("|s d | u").last())
    }

    @Test
    fun `a stroke is never a chord - whatever the notation`() {
        val text = "{start_of_grid}\n| H . E . |\n|S d . d . |\n{end_of_grid}"
        assertEquals(listOf("B", "E"), ChordProChords.namesIn(ChordProParser.parse(text)))
        assertEquals("{start_of_grid}\n| C . F . |\n|S d . d . |\n{end_of_grid}", ChordProTransposer.transposeText(text, 1))
    }

    @Test
    fun `a row with plain bar lines is chords`() {
        assertEquals(GridToken.Chord("d"), ChordProTokens.parseGridTokens("| d . |")[1])
    }
}
