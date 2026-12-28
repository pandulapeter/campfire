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

/**
 * The chart's one-press suggestion: lyric sections with no backing whose chords are a grid's, sung over it in one edit.
 * Each section is offered the first grid it matches ([LyricSection.matchingGrids]: the fewest passes first) of those found
 * by a name of their own, so that the directive written plays it; a recall never is (it follows its chorus).
 */
public object ChordProSungSuggestions {

    /** Every grid of [text] some sections with no backing match first, in the order the file writes the grids. */
    public fun suggestionsOf(text: String): List<SungSuggestion> =
        suggestionsOf(ChordProSungSections.sectionsOf(text, SectionMatches.SUGGESTIONS), ChordProSungSections.gridNamesOf(text))

    /**
     * [suggestionsOf] from a text's lyric sections read already, with [SectionMatches.SUGGESTIONS] at least, and the names
     * its grids are found by ([ChordProSungSections.gridNamesOf]).
     */
    public fun suggestionsOf(sections: List<LyricSection>, names: Map<Int, String>): List<SungSuggestion> = sections
        .filter { !it.isRecall && it.grid == null }
        .mapNotNull { section -> section.matchingGrids.firstOrNull { it.environment in names }?.let { it.environment to section } }
        .groupBy({ it.first }, { it.second })
        .map { (environment, matched) -> SungSuggestion(environment, names.getValue(environment), matched) }
        .sortedBy { it.environment }

    /**
     * [text] with every section the suggestion of the grid [environment] names sung over it, writing no `times`: the play
     * takes as many passes as its chords match ([MatchingGrid.times]), and a style its directive named kept. Unchanged
     * where there is no such suggestion.
     */
    public fun withSuggestionTaken(text: String, environment: Int): String {
        val suggestion = suggestionsOf(text).firstOrNull { it.environment == environment } ?: return text
        return suggestion.sections.fold(text) { written, section ->
            ChordProSungSections.withSungOver(ChordProGridFolds.withFoldFor(written, section.section, environment), section.section, suggestion.name, section.sungOver?.styleName, times = null)
        }
    }
}

/**
 * The suggestion to sing [sections] over the grid [environment], found by [name]: the lyric sections with no backing whose
 * chords match it first.
 */
public data class SungSuggestion(val environment: Int, val name: String, val sections: List<LyricSection>)
