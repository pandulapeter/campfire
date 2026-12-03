/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProParserChordDiagramTest {

    private fun diagrams(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.ChordDiagram>().map { it.name }

    @Test
    fun `a chord directive shows the diagram where it stands`() {
        val blocks = ChordProParser.parse("[G]one\n{chord: Am}\n[C]two").blocks
        assertEquals(ChordProBlock.ChordDiagram("Am"), blocks[1])
        assertTrue((blocks[2] as ChordProBlock.Section).isContinuation)
    }

    @Test
    fun `the name is read in brackets and beside a shape`() {
        assertEquals(listOf("Am", "G7", "C/E"), diagrams("{chord: [ Am ]}\n{chord: G7 base-fret 1 frets 3 2 0 0 0 1}\n{chord [C/E]}"))
    }

    @Test
    fun `a chord with a shape still defines it`() {
        assertEquals(listOf("Am"), ChordProParser.parse("{chord: [Am] base-fret 1 frets x 0 2 2 1 0}").metadata.definitions.map { it.name })
    }

    @Test
    fun `an empty one and one for an instrument or another program show nothing`() {
        assertEquals(emptyList(), diagrams("{chord}\n{chord:}\n{chord: []}\n{chord-ukulele: Am}\n{define: G frets 3 2 0 0 0 3}\n{start_of_abc}\n{chord: Am}\n{end_of_abc}"))
    }

    @Test
    fun `one among the first directives leaves them the header`() {
        val metadata = ChordProParser.parse("{title: T}\n{chord: Am}\n{transpose: 2}\n{tempo: 100}\n[G]la").metadata
        assertEquals(2, metadata.transpose)
        assertEquals("100", metadata.tempo)
    }

    @Test
    fun `it is listed and moves with the chords`() {
        val song = ChordProParser.parse("[G]la\n{chord: [Am]}")
        assertEquals(listOf("G", "Am"), ChordProChords.namesIn(song))
        val moved = ChordProTransposer.transpose(song, 2)
        assertEquals(ChordProBlock.ChordDiagram("Bm"), moved.blocks.last())
        val german = ChordProNotation.toNotation(ChordProTransposer.transpose(song, 4), ChordNotation.GERMAN)
        assertEquals("H", (german.blocks.first() as ChordProBlock.Section).lines.filterIsInstance<ChordProLine.Lyrics>().single().chords.single().name)
        assertEquals("[A]la\n{chord: [Bm]}", ChordProTransposer.transposeText("[G]la\n{chord: [Am]}", 2))
    }
}
