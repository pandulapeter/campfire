/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridLaneBar
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.ui.chords.model.shownChordName

/** What a cell holding the chord before shows, as a rest in the step grid does. */
internal const val HOLD_MARK = "·"

/**
 * A chord of the draft, which is written in the standard notation, as the song view would draw it in [notation]: a
 * numbering by its letters, since the lane's chords are named apart from any key.
 */
internal fun laneChordNameOf(name: String, notation: ChordNotation) = shownChordName(name, notation)

/**
 * [laneChordNameOf] drawn by itself in a text of the interface's direction (a picker's chip, a sheet's title): a chord
 * name always reads left to right, and in a right-to-left interface its trailing sign would otherwise take the
 * paragraph's side (`♭E` for `E♭`). The lane's cells and the lyric lines lay their names out left to right already, and
 * measure them by their characters, so they take the bare name.
 */
internal fun chordLabelOf(name: String, notation: ChordNotation) = laneChordNameOf(name, notation).isolatedLeftToRight()

/** What a cell of the lane shows: its chords (two halves joined by `~`, as the file writes them), or [HOLD_MARK]. */
internal fun laneCellTextOf(cell: List<String>, notation: ChordNotation) =
    if (cell.isEmpty()) HOLD_MARK else cell.joinToString("~") { laneChordNameOf(it, notation) }

/**
 * What a bar of the lane shows, a text per cell: the sign of a bar that plays one again (`%`, `%%`), and nothing for the
 * bar a `%%` covers, which holds nothing of its own.
 */
internal fun laneBarTextsOf(bar: GridLaneBar, notation: ChordNotation): List<String> = when {
    bar.written.repeatedBars > 0 -> listOf("%".repeat(bar.written.repeatedBars))
    bar.cells.isEmpty() -> listOf(if (bar.written.isCoveredByRepeat) "" else HOLD_MARK)
    else -> bar.cells.map { laneCellTextOf(it, notation) }
}
