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

import kotlin.test.Test
import kotlin.test.assertEquals

class ChordProSungSuggestionsTest {

    private val intro = "{start_of_grid: Intro}\n| G | C |\n{end_of_grid}"

    @Test
    fun `the sections with no backing are offered the first grid they match`() {
        val text = "$intro\n\n[G]One [C]two\n\n[G]Three\n[C]four [G]five [C]six\n\n{start_of_chorus}\n[D]Seven\n{end_of_chorus}\n\n{chorus}"
        val suggestion = ChordProSungSuggestions.suggestionsOf(text).single()
        assertEquals(0, suggestion.environment)
        assertEquals("Intro", suggestion.name)
        assertEquals(listOf(1, 2), suggestion.sections.map { it.section })
        val taken = ChordProSungSuggestions.withSuggestionTaken(text, environment = 0)
        val sections = ChordProSungSections.sectionsOf(taken)
        assertEquals(listOf(0, 0, null, null), sections.map { it.grid })
        assertEquals(listOf(null, null), sections.take(2).map { it.sungOver?.times })
        assertEquals(listOf(1, 2), sections.take(2).map { it.times })
        assertEquals(emptyList(), ChordProSungSuggestions.suggestionsOf(taken))
        assertEquals(taken, ChordProSungSuggestions.withSuggestionTaken(taken, environment = 0))
    }

    @Test
    fun `a grid found by no name of its own is offered to nobody`() {
        val text = "$intro\n\n$intro\n\n{start_of_grid}\n| G | C |\n{end_of_grid}\n\n[G]One [C]two"
        assertEquals(mapOf(0 to "Intro"), ChordProSungSections.gridNamesOf(text))
        assertEquals(listOf(0), ChordProSungSuggestions.suggestionsOf(text).map { it.environment })
        val unnamed = "{start_of_grid}\n| G | C |\n{end_of_grid}\n\n[G]One [C]two"
        assertEquals(emptyList(), ChordProSungSuggestions.suggestionsOf(unnamed))
    }

    @Test
    fun `a grid playing the section through once is offered before one going round`() {
        val text = "$intro\n\n{start_of_grid: Solo}\n| G | C | D | C |\n{end_of_grid}\n\n[G]One [C]two [D]three [C]four\n\n[G]Five [C]six"
        val sections = ChordProSungSections.sectionsOf(text)
        assertEquals(listOf(MatchingGrid(environment = 1, times = 1)), sections[0].matchingGrids)
        assertEquals(listOf(MatchingGrid(environment = 0, times = 1)), sections[1].matchingGrids)
        val long = "$intro\n\n{start_of_grid: Solo}\n| G | C | G | C |\n{end_of_grid}\n\n[G]One [C]two [G]three [C]four"
        assertEquals(listOf(1, 0), ChordProSungSections.sectionsOf(long).single().matchingGrids.map { it.environment })
        assertEquals("Solo", ChordProSungSuggestions.suggestionsOf(long).single().name)
    }

    @Test
    fun `a reading for the suggestions matches only the sections with no backing and offers what a full one does`() {
        val text = "$intro\n\n{x_campfire_over: Intro}\n[G]One [C]two\n\n[G]Three [C]four\n\n{start_of_grid: Solo}\n| G | D |\n{end_of_grid}\n\n{chorus}"
        val all = ChordProSungSections.sectionsOf(text)
        val read = ChordProSungSections.sectionsOf(text, SectionMatches.SUGGESTIONS)
        assertEquals(listOf(listOf(0), listOf(0)), all.map { lyric -> lyric.matchingGrids.map { it.environment } })
        assertEquals(listOf(emptyList(), listOf(0)), read.map { lyric -> lyric.matchingGrids.map { it.environment } })
        assertEquals(listOf(emptyList(), emptyList()), read.map { it.similarGrids })
        assertEquals(all.map { it.copy(matchingGrids = emptyList(), similarGrids = emptyList()) }, read.map { it.copy(matchingGrids = emptyList(), similarGrids = emptyList()) })
        val names = ChordProSungSections.gridNamesOf(text)
        assertEquals(ChordProSungSuggestions.suggestionsOf(all, names).map { it.environment }, ChordProSungSuggestions.suggestionsOf(read, names).map { it.environment })
        assertEquals(List(2) { emptyList() }, ChordProSungSections.sectionsOf(text, SectionMatches.NONE).map { it.matchingGrids })
    }
}
