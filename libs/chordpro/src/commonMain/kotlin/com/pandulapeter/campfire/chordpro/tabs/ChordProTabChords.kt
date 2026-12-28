/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.tabs.TabSystemBars.lastAtMost

/** The chords written over a tab as the rows of a chord grid, for a page that shows them without the staff. */
public object ChordProTabChords {

    /**
     * A row for every system of [lines], one run of a tab as a page shows it in [notation], that has chord names over its
     * staff: each name in the bar it is written over, a bar with none going on with the chord before it (`%`, or a beat
     * before the run's first chord). A staff with no bar lines, and a line of chord names with no staff under it, is a row
     * of the names alone. Nothing is guessed from the frets: a system with no names has no row.
     *
     * @param shownLines The lines, by their index, that the page asked for holds some of, null for all: the rows are then of
     *   the systems with one of those, each whole however little of it is there. The chord held from before them is not
     *   named, since a system that seems to have no names may have ones that could not be read (`N.C.`, `Am let ring`).
     */
    public fun rowsOf(lines: List<String>, notation: ChordNotation, shownLines: Set<Int>? = null): List<List<GridToken>> {
        val isStaffLine = lines.map(ChordProTokens::isStaffLine)
        var hasSeenChord = false
        return ChordProTabWrapper.systems(lines, isStaffLine).filter { range -> shownLines == null || range.any { it in shownLines } }.flatMap { range ->
            val staff = range.filter { isStaffLine[it] }
            if (staff.isEmpty()) return@flatMap range.map { line -> namesOf(lines[line], notation).map { GridToken.Chord(it.value) } }.filter { it.isNotEmpty() }
            val names = range.takeWhile { it < staff.first() }.flatMap { namesOf(lines[it], notation) }.sortedBy { it.range.first }
            if (names.isEmpty()) emptyList() else listOf(rowOf(staff.map(lines::get), names, hasSeenChord)).also { hasSeenChord = true }
        }
    }

    private fun rowOf(staff: List<String>, names: List<ChordProTokens.Word>, hasSeenChord: Boolean): List<GridToken> {
        val (spans, count) = TabSystemBars.spansOf(staff, start = staff.maxOf { ChordProStaffNames.staffPrefix(it).bodyStart })
        val isBarred = spans.size > 1 || spans.any { span -> staff.any { line -> line.indexOf('|', startIndex = span.last + 1) >= 0 } }
        if (!isBarred) return names.map { GridToken.Chord(it.value) }
        val cells = spans.map { mutableListOf<String>() }
        names.forEach { name ->
            val bar = cells[spans.lastAtMost(name.range.first) { it.claimFrom }.coerceAtLeast(0)]
            if (bar.lastOrNull() != name.value) bar += name.value
        }
        return buildList {
            var isHeld = hasSeenChord
            spans.forEachIndexed { index, span ->
                add(GridToken.Bar(barLineOf(closes = index > 0 && spans[index - 1].closes, opens = span.opens)))
                if (cells[index].isEmpty()) add(if (isHeld) GridToken.Repeat("%") else GridToken.Beat) else isHeld = true
                cells[index].forEach { add(GridToken.Chord(it)) }
            }
            add(GridToken.Bar(barLineOf(closes = spans.last().closes, opens = false)))
            if (count > 1) add(GridToken.Text("x$count"))
        }
    }

    private fun barLineOf(closes: Boolean, opens: Boolean) = (if (closes) ":" else "") + "|" + (if (opens) ":" else "")

    /** The chord names of a [line] of nothing else, without the parenthesis or the star written against them; none for any other. */
    private fun namesOf(line: String, notation: ChordNotation): List<ChordProTokens.Word> {
        if (!ChordProTabWrapper.isChordLine(line, notation)) return emptyList()
        val names = ChordProTokens.words(line).filter { ChordProTabWrapper.isChordWord(it.value, notation) }
            .map { it.copy(value = ChordProTabWrapper.withoutUnmatchedParentheses(ChordProChordNames.withoutShapeMark(it.value))) }.toList()
        return if (ChordProTabTransposer.isTechniqueRow(names.map { it.value })) emptyList() else names
    }
}
