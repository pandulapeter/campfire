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
import com.pandulapeter.campfire.chordpro.model.TabRowLine
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBar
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
 * [columnWidth]: a note's number is its column's among the ones a fret starts at, and it stands at the topmost of its frets.
 * Staves one under the other in a row, as a tab no wider than the screen is drawn, are rows of their own to a stroke.
 * [blockHeights] are the heights of what the tab is drawn as.
 */
internal fun tabRunLayout(lines: List<String>, pieces: List<IntRange>, rows: List<TabRunRow>, blockHeights: List<Float>, columnWidth: Float, left: Float): RunLayout {
    val bars = pieces.map { TabDrawnBars.of(lines.subList(it.first, it.last + 1)) }
    val staffOf = HashMap<Int, Int>()
    pieces.forEachIndexed { index, piece -> bars[index].forEach { bar -> bar.staff.forEach { staffOf[piece.first + it] = piece.first + bar.staff.first() } } }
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
        pieces = pieces.zip(bars) { piece, pieceBars -> PiecePlaces(music = placed.notesOf(piece, pieceBars, columnWidth, left), lines = placed.linesOf(piece, left)) },
    )
}

private fun List<PlacedTabRow>.notesOf(piece: IntRange, bars: List<TabDrawnBar>, columnWidth: Float, left: Float): Map<Int, RunPlace> {
    val places = HashMap<Int, RunPlace>()
    val notes = DrawnRunPlaces.tabNotesOf(bars)
    var next = 0
    // The rows and the notes are in the same order, so that a tab of thousands of either is walked once.
    forEach { row ->
        while (next < notes.size) {
            val (bar, column) = notes[next]
            val staff = row.staves[piece.first + bar.staff.first()] ?: break
            val (line, start) = row.lines.fretAt(column, bar.staff, piece.first) ?: break
            val end = row.lines[line].text.let { text -> (start until text.length).firstOrNull { !text.isDigitAt(it) } ?: text.length }
            places[next++] = RunPlace(x = left + (start + end) / 2f * columnWidth, y = row.centres[line], row = staff)
        }
    }
    return places
}

private fun List<PlacedTabRow>.linesOf(piece: IntRange, left: Float): Map<Int, RunPlace> {
    val places = HashMap<Int, RunPlace>()
    forEach { row ->
        row.lines.forEachIndexed { index, line ->
            val number = line.line - piece.first
            if (line.line in piece && number !in places) places[number] = RunPlace(x = left, y = row.centres[index])
        }
    }
    return places
}

/**
 * The line of this row, and where in its text, the topmost fret of the note at [column] of the lines [staff] of a piece starting
 * at [firstLine] stands; null only where the row was cut from another part of the tab, so that no note hides the ones after it.
 */
private fun List<TabRowLine>.fretAt(column: Int, staff: List<Int>, firstLine: Int): Pair<Int, Int>? {
    val strings = indices.mapNotNull { index -> this[index].takeIf { it.isStaffLine && it.line - firstLine in staff }?.columnOf(column)?.let { index to it } }
    return strings.firstOrNull { (line, at) -> this[line].text.isDigitAt(at) && !this[line].text.isDigitAt(at - 1) }
        ?: strings.firstOrNull { (line, at) -> this[line].text.isDigitAt(at) }
        ?: strings.firstOrNull()
}
