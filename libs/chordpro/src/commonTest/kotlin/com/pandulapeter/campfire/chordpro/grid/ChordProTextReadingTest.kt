/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ChordProTextReadingTest {

    @Test
    fun `one reading answers everything as the text read alone for each does whatever is asked of it first`() {
        TEXTS.forEach { text ->
            val answers = listOf<Pair<(ChordProTextReading) -> Any?, (String) -> Any?>>(
                { reading: ChordProTextReading -> reading.song } to { ChordProParser.parse(it) },
                ChordProTextReading::blocks to ChordProSongBlocks::blocksOf,
                { reading: ChordProTextReading -> ChordProBlockTimings.timingsOf(reading) } to { ChordProBlockTimings.timingsOf(it) },
                { reading: ChordProTextReading -> ChordProSectionTimings.timingsOf(reading) } to { ChordProSectionTimings.timingsOf(it) },
                { reading: ChordProTextReading -> ChordProGridSections.sectionsOf(reading) } to { ChordProGridSections.sectionsOf(it) },
                { reading: ChordProTextReading -> ChordProGridSections.stylesOf(reading) } to { ChordProGridSections.stylesOf(it) },
                { reading: ChordProTextReading -> ChordProSungSections.sectionsOf(reading, SectionMatches.ALL) } to { ChordProSungSections.sectionsOf(it) },
                { reading: ChordProTextReading -> ChordProSungSections.gridNamesOf(reading) } to { ChordProSungSections.gridNamesOf(it) },
                { reading: ChordProTextReading -> ChordProSungSections.tabNamesOf(reading) } to { ChordProSungSections.tabNamesOf(it) },
                { reading: ChordProTextReading -> ChordProSungSections.tuneNamesOf(reading) } to { ChordProSungSections.tuneNamesOf(it) },
                { reading: ChordProTextReading -> ChordProSungSections.stylesOf(reading) } to { ChordProSungSections.stylesOf(it) },
            )
            val expected = answers.map { (_, alone) -> alone(text) }
            val forwards = ChordProTextReading(text)
            assertEquals(expected, answers.map { (shared, _) -> shared(forwards) })
            val backwards = ChordProTextReading(text)
            assertEquals(expected.asReversed(), answers.asReversed().map { (shared, _) -> shared(backwards) })
            assertSame(forwards.blocks, forwards.blocks)
        }
    }

    private companion object {
        val TEXTS = listOf(
            "",
            "Words alone",
            """
                {title: Read once}
                {tempo: 90}

                {start_of_grid: Intro}
                {x_campfire_style: Waltz}
                | C | H7 |
                {end_of_grid}

                {comment: Softly \
                and slowly}
                {tempo: 120}
                {start_of_chorus}
                {x_campfire_over: Intro}
                [C]One [H7]two
                {end_of_chorus}

                {start_of_tab: Riff}
                e|--0--|
                {end_of_tab}

                {start_of_abc: Tune}
                X:1
                K:C
                CDEF|
                {end_of_abc}

                {chorus}

                [C]Last \
                words
            """.trimIndent(),
        )
    }
}
