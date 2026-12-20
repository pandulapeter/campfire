/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProSungLinesTest {

    @Test
    fun `the lines are read without their chords and a word a chord is written inside stays one word`() {
        assertEquals(listOf("At midnight we sing"), ChordProSungLines.of("[G]At mid[C]night   we [D]sing"))
    }

    @Test
    fun `directives - comments - tabs - grids - abc - and chord rows are left out`() {
        val text = """
            {title: A Song}
            {comment: Slowly}
            # a note to self
            {start_of_verse}
            First line
            [G] [C] [D]
            {end_of_verse}
            {start_of_tab}
            e|---0---|
            {end_of_tab}
            {start_of_grid}
            | G . . . | C . . . |
            {end_of_grid}
            {start_of_abc}
            X:1
            K:G
            {end_of_abc}
            {chorus}
            Last line
        """.trimIndent()

        assertEquals(listOf("First line", "Last line"), ChordProSungLines.of(text))
    }

    @Test
    fun `annotations and markup are taken out of the words`() {
        assertEquals(listOf("so softly"), ChordProSungLines.of("[*Slow]so <b>softly</b>"))
    }
}
