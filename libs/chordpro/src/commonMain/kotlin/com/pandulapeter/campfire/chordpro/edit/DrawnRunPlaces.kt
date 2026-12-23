/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.abc.AbcBars
import com.pandulapeter.campfire.chordpro.grid.ChordProGridBars
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.TabNote
import com.pandulapeter.campfire.chordpro.model.drawnRun
import com.pandulapeter.campfire.chordpro.tabs.ChordProStaffNames
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabTransposer
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBars

/**
 * What a stroke on a [DrawnRun] is written as hanging from ([LyricMark.Anchor]), counted from the text alone, never from how
 * it is drawn: the same number names the same note at every width, in another key, moved to another instrument's strings,
 * and in a score of which one part is shown.
 */
public object DrawnRunPlaces {

    /** What the strokes on a run of [kind] hang from, but for one that has none, whose hang from its lines. */
    public fun anchorOf(kind: DrawnRun.Kind): LyricMark.Anchor = when (kind) {
        DrawnRun.Kind.TAB, DrawnRun.Kind.NOTATION -> LyricMark.Anchor.NOTE
        DrawnRun.Kind.GRID -> LyricMark.Anchor.BAR
    }

    /** How many places of [anchorOf] the lines [lines] of one run, standing together with nothing between them, hold. */
    public fun countIn(lines: List<ChordProLine>): Int = when (val first = lines.firstOrNull()) {
        is ChordProLine.Tab -> tabNotesOf(lines.map(::writtenOf)).size
        is ChordProLine.Grid -> ChordProGridBars.linesOf(lines.map { (it as ChordProLine.Grid).tokens }).sumOf { it.bars.size }
        is ChordProLine.Verbatim -> if (first.environment == ABC) tuneNotesOf(lines.joinToString("\n", transform = ::writtenOf)).size else 0
        is ChordProLine.Lyrics, ChordProLine.Blank, null -> 0
    }

    /**
     * The notes of the tab lines [lines] in order. The columns are counted from where each string's music starts, so that names
     * of different widths, which a tab moved to other strings lines up, tear no note apart.
     */
    public fun tabNotesOf(lines: List<String>): List<TabNote> {
        val shifts = IntArray(lines.size)
        val written = TabDrawnBars.of(lines)
        written.distinctBy { it.staff }.forEach { bar ->
            val starts = bar.staff.map { ChordProStaffNames.staffPrefix(lines[it]).bodyStart }
            bar.staff.forEachIndexed { string, line -> shifts[line] = starts.max() - starts[string] }
        }
        val aligned = if (shifts.all { it == 0 }) lines else lines.mapIndexed { index, line -> " ".repeat(shifts[index]) + line }
        val bars = if (aligned === lines) written else TabDrawnBars.of(aligned)
        return bars.groupBy { it.staff }.flatMap { (staff, staffBars) ->
            val frets = staff.map { line -> ChordProTabTransposer.fretRanges(aligned[line], ChordProStaffNames.staffPrefix(aligned[line]).bodyStart).associateBy { it.first } }
            staffBars.flatMap { it.moments }.map { column ->
                TabNote(
                    staff = staff,
                    frets = staff.mapIndexedNotNull { string, line -> frets[string][column]?.let { TabNote.Fret(line, it.first - shifts[line]..it.last - shifts[line]) } },
                )
            }
        }
    }

    /** Where each note of the ABC tune [tune] is written in it, in order: a renderer may say it starts at its accidental instead. */
    public fun tuneNotesOf(tune: String): List<Int> = AbcBars.noteStarts(tune)

    /** What each place in the lines [lines] says, in order, by which it is found again in a run edited since ([movedBetween]). */
    private fun sayingsOf(lines: List<ChordProLine>): List<String> = when (val first = lines.firstOrNull()) {
        is ChordProLine.Tab -> lines.map(::writtenOf).let { texts ->
            tabNotesOf(texts).map { note -> note.frets.joinToString("|") { "${note.staff.indexOf(it.line)}:${texts[it.line].substring(it.columns)}" } }
        }
        is ChordProLine.Grid -> ChordProGridBars.linesOf(lines.map { (it as ChordProLine.Grid).tokens }).flatMap { line -> line.bars.map { it.cells.toString() } }
        is ChordProLine.Verbatim -> if (first.environment != ABC) emptyList() else {
            lines.joinToString("\n", transform = ::writtenOf).let { tune -> tuneNotesOf(tune).map { tune.noteAt(it) } }
        }
        is ChordProLine.Lyrics, ChordProLine.Blank, null -> emptyList()
    }

    /** The note, or the notes in brackets, written at [start], those of a bracket nothing closes on its line up to its end. */
    private fun String.noteAt(start: Int): String {
        var end = start
        if (this[start] == '[') while (end < lastIndex && this[end] != ']' && this[end + 1] != '\n') end++
        return substring(start, end + 1)
    }

    /**
     * How the places of a run moved as it went from [before] to [after], each its lines in the pieces they are drawn in, for
     * each kind of place its strokes may hang from.
     */
    internal fun movedBetween(before: List<List<ChordProLine>>, after: List<List<ChordProLine>>): (LyricMark.Anchor, Int) -> Int {
        val places = moverOf(before.flatMap(::sayingsOf), after.flatMap(::sayingsOf))
        val lines = moverOf(before.flatten().map(::writtenOf), after.flatten().map(::writtenOf))
        return { anchor, position -> if (anchor == LyricMark.Anchor.LINE) lines(position) else places(position) }
    }

    /** The [drawnRun] this line is of, a hidden grid being one too: what is drawn on it is there again once it is shown. */
    private val ChordProLine.writtenRun get() = if (this is ChordProLine.Grid) DrawnRun(DrawnRun.Kind.GRID, environment) else drawnRun

    /** The lines of every run among [blocks], in the pieces a blank line or a comment cuts it into. */
    internal fun piecesIn(blocks: List<ChordProBlock>): Map<DrawnRun, List<List<ChordProLine>>> {
        val pieces = HashMap<DrawnRun, MutableList<List<ChordProLine>>>()
        blocks.filterIsInstance<ChordProBlock.Section>().forEach { section ->
            var start = 0
            while (start < section.lines.size) {
                val run = section.lines[start].writtenRun
                var end = start + 1
                while (end < section.lines.size && section.lines[end].writtenRun == run) end++
                if (run != null) pieces.getOrPut(run) { mutableListOf() } += section.lines.subList(start, end)
                start = end
            }
        }
        return pieces
    }

    private fun writtenOf(line: ChordProLine) = when (line) {
        is ChordProLine.Tab -> line.text
        is ChordProLine.Grid -> line.tokens.toString()
        is ChordProLine.Verbatim -> line.text
        is ChordProLine.Lyrics, ChordProLine.Blank -> ""
    }

    /**
     * Where each place among [before] is among [after]. Between what is the same at both ends, as many as before are where they
     * were, since they were changed rather than moved (transposed, a fret corrected), unless most of them are still there in
     * order elsewhere; and one that is gone from among fewer or more is as far from the one before it that stayed, and no
     * further than the next.
     */
    private fun moverOf(before: List<String>, after: List<String>): (Int) -> Int {
        if (before == after || before.isEmpty() || after.isEmpty()) return { it }
        val shorter = minOf(before.size, after.size)
        var start = 0
        while (start < shorter && before[start] == after[start]) start++
        var end = 0
        while (end < shorter - start && before[before.lastIndex - end] == after[after.lastIndex - end]) end++
        val changedBefore = before.subList(start, before.size - end)
        val changedAfter = after.subList(start, after.size - end)
        val inOrder = MovedLines.placesInOrder(changedBefore, changedAfter)
        val isChangedInPlace = changedBefore.size == changedAfter.size && inOrder.count { it >= 0 } * 2 <= inOrder.size
        val kept = IntArray(before.size) { place ->
            when {
                place < start -> place
                place >= before.size - end -> place + after.size - before.size
                isChangedInPlace -> place
                else -> inOrder[place - start].let { if (it >= 0) start + it else it }
            }
        }
        return { position ->
            val place = position.coerceAtMost(before.lastIndex)
            if (kept[place] >= 0) kept[place] else {
                val previous = (place downTo 0).firstOrNull { kept[it] >= 0 }
                val next = (place..before.lastIndex).firstOrNull { kept[it] >= 0 }
                val from = previous?.let { kept[it] } ?: -1
                val to = next?.let { kept[it] } ?: after.size
                (from + place - (previous ?: -1)).coerceAtMost(to - 1).coerceIn(0, after.lastIndex)
            }
        }
    }

    private const val ABC = "abc"
}
