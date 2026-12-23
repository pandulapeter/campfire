/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.model.TabRowLine
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBar

/**
 * The part of one drawn row a lit bar covers: its lines [fromLine] to [toLine] (inclusive, the bar's staff lines the row
 * holds), and its columns [fromColumn] to [toColumn] (exclusive), between the bar's bar lines.
 */
internal data class TabLitBox(val fromLine: Int, val toLine: Int, val fromColumn: Int, val toColumn: Int)

/** A fret lit in one drawn row: the one starting at [column] of its line [line]. */
internal data class TabLitFret(val line: Int, val column: Int)

/**
 * Where [bar], a bar of the run as drawn ([com.pandulapeter.campfire.chordpro.tabs.TabDrawnBars]), stands in [row], one
 * of the rows the run is cut into ([com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper.wrapLines]), or null
 * where the row holds none of it: a bar a cut falls inside is lit on each of its rows.
 */
internal fun tabLitBoxOf(row: List<TabRowLine>, bar: TabDrawnBar): TabLitBox? {
    val lines = row.indices.filter { row[it].isStaffLine && row[it].line in bar.staff }
    val staff = row.getOrNull(lines.firstOrNull() ?: return null) ?: return null
    val first = maxOf(bar.columns.first, staff.columns.first)
    val last = minOf(bar.columns.last, staff.columns.last)
    if (first > last) return null
    return TabLitBox(lines.first(), lines.last(), staff.columnOf(first) ?: return null, (staff.columnOf(last) ?: return null) + 1)
}

/**
 * Where the bars [played] stand in [row] ([tabLitBoxOf]), each with how dimmed it is, the first of each staff reaching back
 * to the row's start: what a row writes before its first bar line (the strings' names) is played with its first bar.
 * The bars played are the ones before the bar heard, so the first of them in a row is the row's first.
 */
internal fun tabPlayedBoxesOf(row: List<TabRowLine>, played: List<Pair<TabDrawnBar, Float>>): List<Pair<TabLitBox, Float>> {
    val boxes = played.mapNotNull { (bar, dimming) -> tabLitBoxOf(row, bar)?.let { it to dimming } }
    return boxes.map { (box, dimming) ->
        val isFirstOfStaff = boxes.none { (other, _) -> other.fromLine == box.fromLine && other.fromColumn < box.fromColumn }
        (if (isFirstOfStaff) box.copy(fromColumn = 0) else box) to dimming
    }
}

/**
 * The frets of [bar]'s [moment]th moment in [row]: on each of its staff lines the row holds, the fret number starting at
 * the moment's column (none where that column holds a fret's second digit, or nothing).
 */
internal fun tabLitFretsOf(row: List<TabRowLine>, bar: TabDrawnBar, moment: Int): List<TabLitFret> {
    val column = bar.moments.getOrNull(moment) ?: return emptyList()
    return row.indices.mapNotNull { index ->
        val line = row[index].takeIf { it.isStaffLine && it.line in bar.staff } ?: return@mapNotNull null
        val at = line.columnOf(column) ?: return@mapNotNull null
        TabLitFret(index, at).takeIf { line.text.isDigitAt(at) && !line.text.isDigitAt(at - 1) }
    }
}

internal fun String.isDigitAt(index: Int) = getOrNull(index)?.let { it in '0'..'9' } == true
