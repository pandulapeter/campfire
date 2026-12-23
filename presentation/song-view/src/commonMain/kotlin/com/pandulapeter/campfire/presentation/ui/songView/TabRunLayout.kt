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

import com.pandulapeter.campfire.chordpro.edit.DrawnRunPlaces
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.TabNote
import com.pandulapeter.campfire.chordpro.model.TabRowLine
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBars
import com.pandulapeter.campfire.presentation.ui.drawing.PiecePlaces
import com.pandulapeter.campfire.presentation.ui.drawing.RunLayout
import com.pandulapeter.campfire.presentation.ui.drawing.RunPlace
import com.pandulapeter.campfire.presentation.ui.drawing.RunRow

/** A row a tab is cut into as it is drawn, on screen or on paper: its [lines], each of its [heights] tall, and [gap] under it. */
internal class TabRunRow(val lines: List<TabRowLine>, val heights: List<Float>, val gap: Float = 0f)

/** A [TabRunRow] on its place: the [centres] of its lines, and the staves it shows, by the first of each one's lines in the tab. */
private class PlacedTabRow(val lines: List<TabRowLine>, val centres: List<Float>, val staves: Map<Int, RunRow>)

/**
 * Where the notes of the [pieces] of a tab of [lines] stand, drawn as [rows] whose text starts at [left] in columns of
 * [columnWidth]: a note stands at the topmost of its frets.
 * Staves one under the other in a row, as a tab no wider than the screen is drawn, are rows of their own to a stroke.
 * [blockHeights] are the heights of what the tab is drawn as.
 */
internal fun tabRunLayout(lines: List<String>, pieces: List<IntRange>, rows: List<TabRunRow>, blockHeights: List<Float>, columnWidth: Float, left: Float): RunLayout {
    val staffOf = HashMap<Int, Int>()
    pieces.forEach { piece -> TabDrawnBars.of(lines.subList(piece.first, piece.last + 1)).forEach { bar -> bar.staff.forEach { staffOf[piece.first + it] = piece.first + bar.staff.first() } } }
    var y = 0f
    val placed = rows.map { row ->
        val centres = row.heights.runningFold(y, Float::plus).zip(row.heights) { top, height -> top + height / 2 }
        y += row.heights.sum() + row.gap
        val staves = row.lines.indices.filter { row.lines[it].isStaffLine && row.lines[it].line in staffOf }.groupBy { staffOf.getValue(row.lines[it].line) }
        PlacedTabRow(
            lines = row.lines,
            centres = centres,
            staves = staves.mapValues { (_, strings) ->
                RunRow(
                    left = left + row.lines[strings.first()].contentStart * columnWidth,
                    right = left + strings.maxOf { row.lines[it].text.length } * columnWidth,
                    top = centres[strings.first()],
                    bottom = centres[strings.last()],
                )
            },
        )
    }
    return RunLayout(
        blockHeights = blockHeights,
        rows = placed.flatMap { it.staves.values },
        pieces = pieces.map { PiecePlaces(music = placed.notesOf(it, DrawnRunPlaces.tabNotesOf(lines.subList(it.first, it.last + 1)), columnWidth, left), lines = placed.linesOf(it, columnWidth, left)) },
    )
}

private fun List<PlacedTabRow>.notesOf(piece: IntRange, notes: List<TabNote>, columnWidth: Float, left: Float): Map<Int, RunPlace> {
    // The pieces each line of the tab is cut into, in the order of their columns.
    val cuts = HashMap<Int, MutableList<Pair<PlacedTabRow, Int>>>()
    forEach { row -> row.lines.forEachIndexed { index, line -> if (line.isStaffLine) cuts.getOrPut(line.line) { mutableListOf() }.add(row to index) } }
    val places = HashMap<Int, RunPlace>()
    notes.forEachIndexed { number, note ->
        val fret = note.frets.first()
        val lineCuts = cuts[piece.first + fret.line].orEmpty()
        val cut = lineCuts.binarySearch { (row, index) -> row.lines[index].columns.let { if (fret.columns.first < it.first) 1 else if (fret.columns.first > it.last) -1 else 0 } }
        val (row, index) = lineCuts.getOrNull(cut) ?: return@forEachIndexed
        val start = row.lines[index].columnOf(fret.columns.first) ?: return@forEachIndexed
        places[number] = RunPlace(x = left + (start + fret.columns.count() / 2f) * columnWidth, y = row.centres[index], row = row.staves[piece.first + note.staff.first()])
    }
    return places
}

private fun List<PlacedTabRow>.linesOf(piece: IntRange, columnWidth: Float, left: Float): Map<Int, RunPlace> {
    val places = HashMap<Int, RunPlace>()
    forEach { row ->
        row.lines.forEachIndexed { index, line ->
            val number = line.line - piece.first
            if (line.line in piece && number !in places) places[number] = RunPlace(x = left + line.text.startColumn() * columnWidth, y = row.centres[index])
        }
    }
    return places
}

/**
 * The column a line's first word starts at as it is drawn: the first one, but for a line starting with words read from the
 * right, whose first is at their right end. Monospaced lines are laid out from the left whatever they say.
 */
private fun String.startColumn(): Int {
    val first = indexOfFirst { it.isLetter() }
    if (first < 0 || !isStrongRtl(this[first].code)) return 0
    val next = (first until length).firstOrNull { this[it].isLetter() && !isStrongRtl(this[it].code) } ?: length
    return (first until next).last { isStrongRtl(this[it].code) } + 1
}
