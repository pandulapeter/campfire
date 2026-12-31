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
import com.pandulapeter.campfire.chordpro.ChordProSummaryCache
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProContinuationsTest {

    private fun lines(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }

    private fun lyrics(text: String) = lines(text).filterIsInstance<ChordProLine.Lyrics>().map { it.text }

    @Test
    fun `a line ending in a backslash goes on in the next`() {
        assertEquals(listOf("one two three", "four"), lyrics("[G]one \\\n   two \\\r\n[C]three\nfour"))
        assertEquals("A long title", ChordProParser.parseMetadata("{title: A long \\\n  title}\n[G]la").title)
        assertEquals(listOf("one\\two"), lyrics("one\\\\\ntwo"))
    }

    @Test
    fun `the last line of a song keeps its backslash`() {
        assertEquals(listOf("one\\"), lyrics("one\\\n"))
        assertEquals(listOf("one \\ two"), lyrics("one \\ two"))
    }

    @Test
    fun `a tab and a tune keep their own`() {
        assertEquals(2, lines("{sot}\ne|--5/7\\\ne|--5----|\n{eot}").size)
        assertEquals(3, lines("{start_of_abc}\nX:1\nCDE|\\\nFGA|\n{end_of_abc}").size)
    }

    @Test
    fun `an edit keeps the lines of the file`() {
        assertEquals("[A]one \\\n  [D]two", ChordProTransposer.transposeText("[G]one \\\n  [C]two", 2))
        val text = "{title: A \\\n  title}\n\n[G]one \\\n{comment: two}\n"
        assertEquals(ChordProParser.parse(text), ChordProParser.parse(ChordProPrettifier.prettify(text)))
        assertEquals(text, ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TITLE to "A title")))
        assertEquals("{title: B}\n\n[G]la", ChordProMetadataFields.set("{title: A \\\n  title}\n\n[G]la", mapOf(ChordProMetadataFields.Field.TITLE to "B")))
    }

    @Test
    fun `a definition written over several lines moves with its chord on the lines it is written on`() {
        assertEquals(
            "{define: Db \\\n  base-fret 4 frets x 1 3 3 3 1}\n[Db]a",
            ChordProTransposer.transposeText("{define: B \\\n  base-fret 2 frets x 1 3 3 3 1}\n[B]a", 2),
        )
        val held = "{define: B \\\n  base-fret 2 frets x 1 3 3 3 1 \\\n    fingers 0 1 2 3 4 1}\n[B]a"
        val moved = "{define: Db \\\n  base-fret 4 frets x 1 3 3 3 1 \\\n    fingers 0 1 2 3 4 1}\n[Db]a"
        assertEquals(moved, ChordProTransposer.transposeText(held, 2))
        assertEquals(
            "{comment: [A\\\n7] then \\\n [D]}\n{start_of_grid: \\\n Intro}\n| A \\\n  D |\n{end_of_grid}",
            ChordProTransposer.transposeText("{comment: [G\\\n7] then \\\n [C]}\n{start_of_grid: \\\n Intro}\n| G \\\n  C |\n{end_of_grid}", 2),
        )
    }

    @Test
    fun `a name that grows at the end of a line grows there`() {
        assertEquals("[F#\\\n]la", ChordProTransposer.transposeText("[F\\\n]la", 1))
        assertEquals("{key: F#\\\n }\n[F#]la", ChordProTransposer.transposeText("{key: F\\\n }\n[F]la", 1))
    }

    @Test
    fun `a row of chords written over several lines keeps its columns`() {
        assertEquals("[F#]  [C#] \\\n [G#]", ChordProTransposer.transposeText("[F]   [C]  \\\n [G]", 1))
    }

    @Test
    fun `a line written over very many moves in time in proportion to them`() = assertTakesTimeInProportion(
        wholeSize = 16_000,
        inputOf = { size -> List(size) { "[F]la" }.joinToString("\\\n") },
    ) { ChordProTransposer.transposeText(it, 1) }

    @Test
    fun `a tune whose block begins on a line written over several moves`() {
        assertEquals("{start_of_abc: \\\n  Tune}\nX:1\n%%transpose 2\nK:C\nC|", ChordProTransposer.transposeText("{start_of_abc: \\\n  Tune}\nX:1\nK:C\nC|", 2))
    }

    @Test
    fun `an edit that takes the words a line begins or ends with leaves the rest its spaces`() {
        val lines = listOf("a \\", "  bc \\", "\td}")
        fun edited(vararg edits: LineEdit) = ChordProContinuations.withEdits(lines, edits.toList())
        assertEquals("a bc d}", ChordProContinuations.joined(lines))
        assertEquals(listOf("a \\", "  \\", "\td}"), edited(LineEdit(1..3, "")).also { assertEquals("a d}", ChordProContinuations.joined(it)) })
        assertEquals(listOf("a \\", "  bxyz\\", "\t}"), edited(LineEdit(3..5, "xyz")))
        assertEquals(lines, edited(LineEdit(0..6, "a bc d}")))
    }

    @Test
    fun `a picture named on a line written over several is one the song names`() {
        listOf("{image: src=a.png \\\n  width=50%}", "one \\\n{image: a.png}").forEach { text ->
            assertEquals(setOf("a.png"), ChordProImages.referencedSources(text))
            assertEquals(setOf("a.png"), ChordProParser.summarize(text).imageSources)
        }
        assertEquals("{image: src=b.png width=50%}", ChordProImages.withSourcesRewritten("{image: src=a.png \\\n  width=50%}") { "b.png" })
    }

    @Test
    fun `the summary followed through an edit is the one a full read gives`() {
        val cache = ChordProSummaryCache()
        listOf("one \\\n[G]two\nthree", "one \\\n[G]twos\nthree", "ones \\\n[G]twos\nthree", "ones \\\n[G]twos\nthrees").forEach {
            assertEquals(ChordProParser.summarize(it), cache.summaryOf(it))
        }
    }

    @Test
    fun `the summary follows an edit that leaves a line ending in a backslash`() {
        val cache = ChordProSummaryCache()
        listOf("Path C:\\x\n{key: G}\n", "Path C:\\xy\n{key: G}\n", "Path C:\\\n{key: G}\n").forEach {
            assertEquals(ChordProParser.summarize(it), cache.summaryOf(it))
        }
    }
}
