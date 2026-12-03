/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.edit.ChordProGridRows.Kind
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProGridRowsTest {

    @Test
    fun `a line is a row only inside a grid`() {
        val text = "La la\n{start_of_grid}\n| C . |\n|S d u |\n\n# note\n{end_of_grid}\n|S d u |"

        val kinds = text.lines().runningFold(0) { start, line -> start + line.length + 1 }.dropLast(1).map { ChordProGridRows.kindAt(text, it) }

        assertEquals(listOf(null, null, Kind.CHORDS, Kind.STRUMS, Kind.CHORDS, null, null, null), kinds)
    }

    @Test
    fun `the empty line at the end of an unclosed grid is a row`() {
        val text = "{sog}\n"

        assertEquals(Kind.CHORDS, ChordProGridRows.kindAt(text, text.length))
    }
}
