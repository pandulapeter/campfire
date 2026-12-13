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

class ChordProGridFoldsTest {

    private val riff = "| A . | Bm . |\n| D . | A . |"
    private val verse = "{start_of_verse}\n[A]One [Bm]two\n[D]Three [A]four\n{end_of_verse}"
    private val bridge = "{start_of_bridge}\n[A]One [Bm]two [D]three [A]four\n[A]Five [Bm]six [D]seven [A]eight\n{end_of_bridge}"
    private val song = "{start_of_grid: Intro}\n$riff\n$riff\n{end_of_grid}\n\n$verse\n\n$bridge"

    private fun barsOf(text: String) = ChordProPlays.playsOf(ChordProParser.parse(text), player = null).map { it.bars.size }

    @Test
    fun `a part playing a written-out run once matches the grid folded and one playing all of it matches it as written`() {
        val sections = ChordProSungSections.sectionsOf(song)
        assertEquals(listOf(MatchingGrid(environment = 0, times = 1, folds = 2)), sections[0].matchingGrids)
        assertEquals(listOf(MatchingGrid(environment = 0, times = 1)), sections[1].matchingGrids)
    }

    @Test
    fun `taking the suggestion folds the grid into a repeat and every part plays its own bars`() {
        val taken = ChordProSungSuggestions.withSuggestionTaken(song, environment = 0)
        assertEquals("{start_of_grid: Intro}\n|: A . | Bm . |\n| D . | A . :|\n{end_of_grid}", taken.substringBefore("\n\n"))
        assertEquals(listOf(8, 4, 8), barsOf(taken))
        assertEquals(listOf(null, null), ChordProSungSections.sectionsOf(taken).map { it.sungOver?.times })
        assertEquals(listOf(true, true), ChordProSungSections.sectionsOf(taken).map { it.isMatched })
    }

    @Test
    fun `add backing folds a run written out on one line and counts three rounds`() {
        val text = "{start_of_grid: Intro}\n| A | D | A | D | A | D |\n{end_of_grid}\n\n[A]One [D]two"
        val added = (ChordProAddedBacking.withBackingAdded(text, section = 1, label = "Verse", beatsPerBar = 4) as BackingAddition.Written).text
        assertEquals("{start_of_grid: Intro}\n|: A | D :| x3\n{end_of_grid}", added.substringBefore("\n\n"))
        assertEquals(listOf(6, 2), barsOf(added))
    }

    @Test
    fun `a part already sung over the grid keeps the bars it played`() {
        val text = "{start_of_grid: Intro}\n$riff\n$riff\n{end_of_grid}\n\n{start_of_chorus}\n{x_campfire_over: Intro}\n[G]Other\n{end_of_chorus}\n\n$verse"
        val folded = ChordProGridFolds.withFoldFor(text, section = 2, environment = 0)
        assertEquals(2, ChordProSungSections.sectionsOf(folded).first().sungOver?.times)
        assertEquals(barsOf(text), barsOf(folded))
    }

    @Test
    fun `a grid with a repeat or a strum row of its own and one matched as written are left alone`() {
        val repeated = "{start_of_grid: Intro}\n|: A . | Bm . | D . | A . :|\n{end_of_grid}\n\n$verse"
        assertEquals(repeated, ChordProGridFolds.withFoldFor(repeated, section = 1, environment = 0))
        val strummed = "{start_of_grid: Intro}\n| A | D |\n|S d | d |\n| A | D |\n|S d | d |\n{end_of_grid}\n\n[A]One [D]two"
        assertEquals(emptyList(), ChordProSungSections.sectionsOf(strummed).single().matchingGrids)
        assertEquals(song, ChordProGridFolds.withFoldFor(song, section = 2, environment = 0))
    }
}
