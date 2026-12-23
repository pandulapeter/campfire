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
import com.pandulapeter.campfire.chordpro.model.drawnRun
import com.pandulapeter.campfire.chordpro.tabs.TabDrawnBar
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
    public fun countIn(lines: List<ChordProLine>): Int = sayingsOf(lines).size

    /** The notes of a tab of [bars] in order, each the bar it is in and the column its frets start at. */
    public fun tabNotesOf(bars: List<TabDrawnBar>): List<Pair<TabDrawnBar, Int>> = bars.flatMap { bar -> bar.moments.map { bar to it } }

    /** Where each note of the ABC tune [tune] is written in it, in order: a renderer may say it starts at its accidental instead. */
    public fun tuneNotesOf(tune: String): List<Int> = AbcBars.noteStarts(tune)

    /** What each place in the lines [lines] says, in order, by which it is found again in a run edited since ([movedBetween]). */
    private fun sayingsOf(lines: List<ChordProLine>): List<String> = when (lines.firstOrNull()) {
        is ChordProLine.Tab -> lines.map { (it as ChordProLine.Tab).text }.let { texts ->
            tabNotesOf(TabDrawnBars.of(texts)).map { (bar, column) -> bar.staff.joinToString("|") { line -> texts[line].drop(column).takeWhile { it.isDigit() } } }
        }
        is ChordProLine.Grid -> ChordProGridBars.linesOf(lines.map { (it as ChordProLine.Grid).tokens }).flatMap { line -> line.bars.map { it.cells.toString() } }
        is ChordProLine.Verbatim -> if (lines.first().let { (it as ChordProLine.Verbatim).environment } != ABC) emptyList() else {
            lines.joinToString("\n") { (it as ChordProLine.Verbatim).text }.let { tune ->
                tuneNotesOf(tune).map { start -> tune.substring(start, if (tune[start] == '[') tune.indexOf(']', start).let { if (it < 0) tune.length else it } else start + 1) }
            }
        }
        is ChordProLine.Lyrics, ChordProLine.Blank, null -> emptyList()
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

    /** The lines of every run among [blocks] that is drawn, in the pieces a blank line or a comment cuts it into. */
    internal fun piecesIn(blocks: List<ChordProBlock>): Map<DrawnRun, List<List<ChordProLine>>> {
        val pieces = HashMap<DrawnRun, MutableList<List<ChordProLine>>>()
        blocks.filterIsInstance<ChordProBlock.Section>().forEach { section ->
            var start = 0
            while (start < section.lines.size) {
                val run = section.lines[start].drawnRun
                var end = start + 1
                while (end < section.lines.size && section.lines[end].drawnRun == run) end++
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
     * Where each place among [before] is among [after]: with as many as before, where it was, since they were changed rather
     * than moved (transposed, a fret corrected); else what stands between two that stayed is as far from the first of them,
     * and no further than the second.
     */
    private fun moverOf(before: List<String>, after: List<String>): (Int) -> Int {
        if (before.size == after.size || before.isEmpty() || after.isEmpty()) return { it }
        val kept = MovedLines.placesInOrder(before, after)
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
