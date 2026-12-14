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
 * What [ChordProSungSections.problemsOf] found wrong with the grids a text's sections are sung over, for
 * `edit/ChordProProblems` to place in the text.
 *
 * @param unmatchedLines The written line of each lyric section (its directive's, else its start's) whose chords are not
 *   those of the bars it is sung over ([LyricSection.isMatched]), so that none of them lights: a recall left out, and a
 *   section with no chord.
 * @param shadowedGrids The [PlayableGrid.environment] of each grid a section's name would find, were it not for the
 *   earlier grid that answers to the same name and is the one played.
 * @param findsGrid Whether a directive’s name finds a grid, a tab, or a tune ([ChordProPlays]).
 */
internal class SungProblems(val unmatchedLines: Set<Int>, val shadowedGrids: Set<Int>, val findsGrid: (name: String) -> Boolean) {

    companion object {
        /** The problems of a text that sings no section over a grid. */
        val NONE = SungProblems(unmatchedLines = emptySet(), shadowedGrids = emptySet(), findsGrid = { false })
    }
}
