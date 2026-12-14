/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper

internal fun ChordProLine.foldableKind() = when (this) {
    is ChordProLine.Tab -> FoldableKind.TAB
    is ChordProLine.Grid -> FoldableKind.GRID
    is ChordProLine.Verbatim -> FoldableKind.VERBATIM
    is ChordProLine.Lyrics, ChordProLine.Blank -> null
}

/**
 * How many pieces a run of tablature, grid, or verbatim lines is drawn as, which the section may be cut between: a line
 * of a grid each, and for tablature and verbatim text as many as the rows it could wrap into (see `SongTabBlock`), which
 * are only known once the width is, assuming no row narrower than [MIN_TAB_SLOT_COLUMNS] characters. A system of
 * tablature wraps as one, each at columns of its own, so a run of them takes a slot for every line and, per system, for
 * every [MIN_TAB_SLOT_COLUMNS] characters of its longest line; verbatim text wraps line by line, so it takes a slot for every line and for every [MIN_TAB_SLOT_COLUMNS]
 * characters of each, which also bounds the staff systems an ABC tune is engraved as. Never more than [MAX_RUN_SLOTS],
 * the last one holding whatever rows are left, which a column cannot cut; a slot costs about what a line of lyrics does.
 * A slot with no row at a width has no height there, and nothing is cut in front of it.
 */
internal fun List<ChordProLine>.runSlotCount(kind: FoldableKind) = when (kind) {
    FoldableKind.TAB -> map { it.monospaceText.orEmpty() }.let { texts ->
        ChordProTabWrapper.systemRanges(texts).sumOf { system ->
            system.count() + (system.maxOfOrNull { texts[it].length } ?: 0) / MIN_TAB_SLOT_COLUMNS
        }
    }.coerceIn(1, MAX_RUN_SLOTS)
    FoldableKind.VERBATIM -> sumOf { 1 + (it.monospaceText?.length ?: 0) / MIN_TAB_SLOT_COLUMNS }.coerceIn(1, MAX_RUN_SLOTS)
    FoldableKind.GRID -> count { it is ChordProLine.Grid }.coerceAtLeast(1)
}

/** The text of a line drawn as one block of monospaced rows (`SongTabBlock`), or null for the lines that are not. */
internal val ChordProLine.monospaceText
    get() = when (this) {
        is ChordProLine.Tab -> text
        is ChordProLine.Verbatim -> text
        else -> null
    }

/** The kind a section is written in from start to end, which is then folded as a whole, or null for any other. */
internal fun List<ChordProLine>.wholeFoldableKind() = when {
    areAll<ChordProLine.Tab>() -> FoldableKind.TAB
    areAll<ChordProLine.Grid>() -> FoldableKind.GRID
    areAll<ChordProLine.Verbatim>() -> FoldableKind.VERBATIM
    else -> null
}

/** What the `{start_of_tab}` or `{start_of_grid}` a line was written in was labelled, which names its fold. */
internal val ChordProLine.environmentLabel
    get() = when (this) {
        is ChordProLine.Tab -> label
        is ChordProLine.Grid -> label
        is ChordProLine.Lyrics, is ChordProLine.Verbatim, ChordProLine.Blank -> null
    }

/**
 * Splits lines into runs of tablature, runs of grid lines, runs of verbatim lines, and runs of everything else, keeping
 * their order. Each of the first three is folded as one, and tablature and verbatim text are also measured and wrapped
 * as a block, so the lines of a run have to reach the layout together. A delegated environment outside an explicit
 * section is a section of its own, whose run of verbatim lines folds as the section. Two environments written one after the
 * other are two runs where they were labelled differently, since each is then folded under its own name, and two
 * delegated ones where they differ in environment or tune, so each tune is drawn, named, and lit as itself.
 */
internal fun List<ChordProLine>.groupIntoRuns(): List<List<ChordProLine>> {
    val groups = mutableListOf<List<ChordProLine>>()
    var group = mutableListOf<ChordProLine>()
    forEach { line ->
        val first = group.firstOrNull()
        if (first != null && (first.foldableKind() != line.foldableKind() || first.environmentLabel != line.environmentLabel || first.isOtherRun(line))) {
            groups += group
            group = mutableListOf()
        }
        group += line
    }
    if (group.isNotEmpty()) groups += group
    return groups
}

private fun ChordProLine.isOtherRun(line: ChordProLine) =
    this is ChordProLine.Verbatim && line is ChordProLine.Verbatim && (environment != line.environment || tune != line.tune)

private const val MIN_TAB_SLOT_COLUMNS = 12
/**
 * Far past any real tab or tune (a whole song's tab written without a blank line is a few hundred lines), and still well
 * inside the lines [com.pandulapeter.campfire.presentation.ui.songView.model.LayoutBudget] lets a song lay out.
 */
private const val MAX_RUN_SLOTS = 500
