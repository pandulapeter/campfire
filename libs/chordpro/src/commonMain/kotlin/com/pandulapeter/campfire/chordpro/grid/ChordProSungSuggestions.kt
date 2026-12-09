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
 * Each section is offered the first grid it matches ([LyricSection.matchingGrids]), a recall never (it follows its
 * chorus), and only a grid found by a name of its own, so that the directive written plays it.
 */
public object ChordProSungSuggestions {

    /** Every grid of [text] some sections with no backing match first, in the order the file writes the grids. */
    public fun suggestionsOf(text: String): List<SungSuggestion> {
        val names = ChordProSungSections.gridNamesOf(text)
        return ChordProSungSections.sectionsOf(text)
            .filter { !it.isRecall && it.grid == null && it.matchingGrids.isNotEmpty() }
            .groupBy { it.matchingGrids.first().environment }
            .mapNotNull { (environment, sections) -> names[environment]?.let { SungSuggestion(environment, it, sections) } }
            .sortedBy { it.environment }
    }

    /**
     * [text] with every section the suggestion of the grid [environment] names sung over it, as many times as its match
     * needs ([MatchingGrid.times]), a groove its directive named kept; unchanged where there is no such suggestion.
     */
    public fun withSuggestionTaken(text: String, environment: Int): String {
        val suggestion = suggestionsOf(text).firstOrNull { it.environment == environment } ?: return text
        return suggestion.sections.fold(text) { written, section ->
            val times = section.matchingGrids.first().times
            ChordProSungSections.withSungOver(written, section.section, suggestion.name, section.sungOver?.groove, times)
        }
    }
}

/**
 * The suggestion to sing [sections] over the grid [environment], found by [name]: the lyric sections with no backing whose
 * chords match it first.
 */
public data class SungSuggestion(val environment: Int, val name: String, val sections: List<LyricSection>)
