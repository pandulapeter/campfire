/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordChangeLinesTest {

    private fun linesOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>()

    private fun marked(text: String) = linesOf(text).flatMap { line -> line.chords.filter { hasChordChangeLine(line, it) }.map { it.name } }

    @Test
    fun `every chord played over words marks its change`() {
        assertEquals(listOf("Am", "C", "D"), marked("[Am]There is a [C]house in New [D]Orleans"))
    }

    @Test
    fun `an annotation marks no change`() {
        assertEquals(listOf("G"), marked("[*Slowly]Hush, little [G]baby"))
    }

    @Test
    fun `a chord row with no words marks no change`() {
        assertEquals(emptyList(), marked("[G] [C] x4"))
    }
}
