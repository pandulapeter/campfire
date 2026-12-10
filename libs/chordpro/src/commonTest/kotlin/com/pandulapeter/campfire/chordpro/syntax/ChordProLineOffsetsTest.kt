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

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProLineOffsetsTest {

    private val text = "a\rb\r\nc\nd"

    @Test
    fun `every kind of line break ends a line`() {
        assertEquals(listOf(0, 2, 5, 7), (0..3).map { ChordProLineOffsets.lineStartOf(text, it) })
        assertEquals(text.length, ChordProLineOffsets.lineStartOf(text, 9))
    }

    @Test
    fun `a line ends at its own break`() =
        assertEquals(listOf(1, 3, 6, 8), listOf(0, 2, 5, 7).map { ChordProLineOffsets.lineEndOf(text, it) })

    @Test
    fun `the lines a song is split into start where the helper says`() =
        assertEquals((0..3).map { ChordProLineOffsets.lineStartOf(text, it) }, ChordProLines.lineStartOffsets(text).toList())
}
