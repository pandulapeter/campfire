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

import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.model.SungOver

/**
 * A lyric section of a song as [ChordProSungSections.sectionsOf] lists it: one holding lyrics and no grid line, which may
 * be sung over a grid, or a recall of such a chorus.
 *
 * @param section Which section of the file it is (a recall: the chorus it repeats), counted from 0 over every section the
 *   file writes once, grids' and empty ones' included: what [ChordProSungSections.withSungOver] takes.
 * @param label The label the song gives it (a recall's own, else its chorus's), or null where it gives none.
 * @param lines The chords of each of its lines that have any, in order, as written (annotations and marks left out).
 * @param sungOver What its `{x_campfire_over}` says, or null where it has none.
 * @param isNone Whether its `{x_campfire_over}` names `none`: it plays nothing because it says so, rather than because
 *   nothing was picked for it.
 * @param grid The environment of the grid [sungOver] names, or null where it names none that is there (a tab's then
 *   [tab]).
 * @param times How many passes of [grid] it plays ([GridFinder.timesOf]): its directive's `times`, else the fewest its
 *   chords match, else 1.
 * @param isMatched Whether its chords match the bars it plays ([ChordProSungBars.matches]), so that they light while it
 *   is heard: false where it is sung over no grid.
 * @param matchingGrids The song's grids (hidden ones included) whose chord changes, some passes of it in a row
 *   ([PlayableGrid.pass]), are
 *   [lines]' chords one to one ([ChordProSungBars]): the grids it can be sung over with its chords lit, each with the fewest passes it
 *   must play, those playing fewer first (one going through the section once is its part, one going round is a fragment of
 *   it), then the one that suits it best ([GridFit]: of its name, then playing its chords whole, then nearest in length), then in the order the file
 *   writes them.
 * @param similarGrids The song's grids a name finds that come close to [lines]' chords without matching them ([SimilarGrids]), the
 *   closest first: what Add backing offers beside new bars, so that a part a chord or two off plays bars the song has.
 * @param gridsBefore How many of the song's grids are written before it, which places it among them in the song's order.
 * @param block Where it stands among the top-level blocks of the song `ChordProParser.parse` reads of the text: its first
 *   piece, or the recall: what a viewer names it by as it names the song's sections.
 * @param tab The environment of the tab (`ChordProLine.Tab.environment`) [sungOver] names where it names no grid, its
 *   [times] then times through the tab, [isMatched] against its named chords; null where it names none that is there.
 * @param matchingTabs The song's tabs a name finds ([ChordProSungSections.tabNamesOf]) whose named chords, some times
 *   through, are [lines]' chords one to one, each as a [MatchingGrid] naming the tab's environment, fewest times first.
 * @param isSungOverTune Whether [sungOver] names an ABC tune where it names neither a grid nor a tab
 *   ([GridFinder.tunesNamed]): its bars are the engine's, so only that it plays something is known here.
 */
public data class LyricSection(
    val section: Int,
    val type: SectionType,
    val label: String?,
    val isRecall: Boolean,
    val lines: List<List<String>>,
    val sungOver: SungOver?,
    val isNone: Boolean,
    val grid: Int?,
    val times: Int,
    val isMatched: Boolean,
    val matchingGrids: List<MatchingGrid>,
    val similarGrids: List<SimilarGrid>,
    val gridsBefore: Int,
    val block: Int,
    val tab: Int? = null,
    val matchingTabs: List<MatchingGrid> = emptyList(),
    val isSungOverTune: Boolean = false,
) {

    /** Whether it plays something it is sung over (a grid, a tab, or a tune), which Add backing never writes over. */
    val isBacked: Boolean get() = grid != null || tab != null || isSungOverTune
}

/**
 * A grid a lyric section can be sung over with its chords lit ([LyricSection.matchingGrids]): its [environment], played
 * [times] passes in a row ([PlayableGrid.pass]), the fewest from 1 to [MAX_TIMES] for which the section's chords match its changes: what a
 * suggestion writes as the directive's `times`. Where [folds] is more than 1 they match it only once the run of bars it
 * writes out that many times is a repeat ([PlayableGrid.folds]), [times] being rounds of that run: a writer taking the
 * match folds the grid first ([ChordProGridFolds.withFoldFor]). [isWhole] where those bars play every chord of the section
 * and no other, rather than leave its first ones to the play before or end in a turnaround it does not write
 * ([ChordProSungBars]).
 */
public data class MatchingGrid(val environment: Int, val times: Int, val folds: Int = 1, val isWhole: Boolean = true) {

    public companion object {

        /** The most times a grid is tried: a section is rarely sung over more passes of one grid. */
        public const val MAX_TIMES: Int = 8
    }
}
