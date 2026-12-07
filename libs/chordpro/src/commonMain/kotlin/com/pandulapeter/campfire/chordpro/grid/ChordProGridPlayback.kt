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

import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * A grid run into the bars in the order they are heard, from the bars [ChordProGridBars] reads, which the song view draws
 * too. The rules a written chart leaves open are decided once here (`grid/CLAUDE.md`).
 */
public object ChordProGridPlayback {

    /**
     * Bounds the bars a grid plays, since a volta numbered in the thousands or a count of `x999` would otherwise
     * repeat a few bars that many times; no chart a person plays from comes near it.
     */
    private const val MAX_BARS = 4096
    private const val MAX_COUNT = 16
    private const val CHORD_SEPARATOR = "~"
    private val countRegex = Regex("\\(?(?:[xX×](\\d{1,3})|(\\d{1,3})[xX×])\\)?")
    private val noChordNames = setOf("N.C.", "N.C", "NC", "n.c.", "nc")

    /**
     * The bars of the grid whose lines are [run] (each a line's tokens) in the order they are heard: repeats and voltas
     * (nested too) taken, `%` and `%%` played again, a line's trailing count (`x3`) repeating it, and each bar given the
     * strokes of the strum row under it. Empty where no chord sounds anywhere, since there is nothing to play.
     */
    public fun barsOf(run: List<List<GridToken>>): List<GridPlayedBar> {
        val lines = ChordProGridBars.linesOf(run)
        val bars = flatBarsOf(lines)
        val heard = Player(commonLength = ChordProGridBars.commonBarLength(lines)).play(bars)
        return if (heard.any { bar -> bar.chords.any { it.name != null } }) heard else emptyList()
    }

    /** One written bar of a chord row, with what its line and the bars around it add to it. */
    private class FlatBar(
        val written: GridWrittenBar,
        val line: Int,
        val index: Int,
        val strum: GridWrittenBar?,
        val opensRepeat: Boolean,
        val closesRepeat: Boolean,
        /** The passes a trailing count asks of the repeat this bar closes, or null for the usual two or the voltas'. */
        val count: Int?,
        /** The pass of its repeat this bar is played on, where it is a part of a volta's ending. */
        var ending: Int? = null,
        /** Whether the bar is the last ending of its repeat, after which the repeat is over. */
        var isLastEnding: Boolean = false,
    )

    private fun flatBarsOf(lines: List<GridWrittenLine>): List<FlatBar> {
        val bars = mutableListOf<FlatBar>()
        lines.forEachIndexed { lineIndex, line ->
            if (line.isStrumRow || line.bars.isEmpty()) return@forEachIndexed
            val strumRow = lines.getOrNull(lineIndex + 1)?.takeIf { it.isStrumRow }
            val count = line.trailing?.let(::countOf)
            val lastClosing = line.bars.indexOfLast { it.closing.closesRepeat }
            line.bars.forEachIndexed { index, bar ->
                // A count after a line with no repeat sign of its own repeats the line; after one with signs, its last repeat.
                val isCountedLine = count != null && lastClosing < 0
                bars += FlatBar(
                    written = bar,
                    line = lineIndex,
                    index = index,
                    strum = strumRow?.bars?.getOrNull(index),
                    opensRepeat = bar.opening.opensRepeat || (isCountedLine && index == 0),
                    closesRepeat = bar.closing.closesRepeat || (isCountedLine && index == line.bars.lastIndex),
                    count = count?.takeIf { if (isCountedLine) index == line.bars.lastIndex else index == lastClosing },
                )
            }
        }
        markEndings(bars)
        return bars
    }

    /**
     * An ending runs from its volta up to the bar that closes the repeat, where one does before the next volta, the next
     * `|:`, or the grid's end. A last ending, which closes nothing, is its own bar alone, and the repeat is over after it,
     * which is what lets an ending of an outer repeat follow the last ending of an inner one.
     */
    private fun markEndings(bars: List<FlatBar>) {
        bars.forEachIndexed { start, bar ->
            val volta = bar.written.volta ?: return@forEachIndexed
            bar.ending = volta
            if (bar.closesRepeat) return@forEachIndexed
            val end = (start + 1 until bars.size).firstOrNull { index ->
                val other = bars[index]
                other.closesRepeat || other.written.volta != null || other.opensRepeat
            }
            if (end != null && bars[end].closesRepeat && bars[end].written.volta == null && !bars[end].opensRepeat) {
                (start + 1..end).forEach { bars[it].ending = volta }
            } else {
                bar.isLastEnding = true
            }
        }
    }

    private fun countOf(trailing: String) = countRegex.matchEntire(trailing.trim())?.let { match ->
        (match.groupValues[1].ifEmpty { match.groupValues[2] }).toIntOrNull()?.coerceAtMost(MAX_COUNT)?.takeIf { it >= 2 }
    }

    /** A repeat being played: where it starts, and which pass of it this is. */
    private class Repeat(val start: Int, var pass: Int = 1)

    private class Player(private val commonLength: Int) {
        private val heard = mutableListOf<GridPlayedBar>()
        private var lastChord: String? = null

        fun play(bars: List<FlatBar>): List<GridPlayedBar> {
            val repeats = ArrayDeque<Repeat>()
            var returningTo = -1
            var implicitStart = 0
            var position = 0
            var steps = 0
            while (position < bars.size && heard.size < MAX_BARS && steps++ < MAX_BARS * 4) {
                val bar = bars[position]
                val repeat = repeats.lastOrNull()
                val ending = bar.ending
                if (ending != null && repeat != null && ending != repeat.pass) {
                    position++
                    continue
                }
                val isReturn = position == returningTo
                returningTo = -1
                if (bar.opensRepeat && !isReturn) repeats.addLast(Repeat(position))
                hear(bar, bars.getOrNull(position + 1))
                if (bar.closesRepeat) {
                    // A `:|` with no `|:` before it goes back to the grid's start, or to just after the last repeat.
                    val closed = repeats.lastOrNull() ?: Repeat(implicitStart).also { repeats.addLast(it) }
                    if (isRepeatedAgain(closed, bars, position)) {
                        closed.pass++
                        returningTo = closed.start
                        position = closed.start
                        continue
                    }
                    repeats.removeLast()
                    implicitStart = position + 1
                } else if (bar.isLastEnding && repeat != null) {
                    repeats.removeLast()
                    implicitStart = position + 1
                }
                position++
            }
            return heard
        }

        /** Whether the repeat [closed] at [position] goes round once more: by its count, by an ending still to come, or once. */
        private fun isRepeatedAgain(closed: Repeat, bars: List<FlatBar>, position: Int): Boolean {
            bars[position].count?.let { return closed.pass < it }
            val laterEndings = mutableListOf<Int>()
            for (index in position + 1 until bars.size) {
                laterEndings += bars[index].ending ?: break
                if (bars[index].isLastEnding) break
            }
            return if (laterEndings.isNotEmpty()) laterEndings.any { it > closed.pass } else closed.pass < 2
        }

        private fun hear(bar: FlatBar, next: FlatBar?) {
            val written = bar.written
            val strokes = bar.strum?.let(::strokesOf)
            when {
                written.isCoveredByRepeat -> Unit
                written.repeatedBars > 0 -> {
                    val replayed = heard.takeLast(written.repeatedBars)
                    if (replayed.isEmpty()) heard += silentBar(bar, strokes)
                    replayed.forEachIndexed { index, played ->
                        val position = if (index == 1 && next?.written?.isCoveredByRepeat == true) next else bar
                        heard += played.copy(line = position.line, bar = position.index, strokes = position.strum?.let(::strokesOf) ?: played.strokes)
                    }
                }
                written.cells.isEmpty() -> heard += silentBar(bar, strokes)
                else -> heard += GridPlayedBar(chords = chordsOf(written.cells), beats = written.cells.size, strokes = strokes, line = bar.line, bar = bar.index)
            }
        }

        /** A bar that holds the chord before it, or nothing where none has sounded yet. */
        private fun silentBar(bar: FlatBar, strokes: List<GridPlayedStroke>?) = GridPlayedBar(
            chords = listOf(GridPlayedChord(lastChord, commonLength.toDouble())),
            beats = commonLength,
            strokes = strokes,
            line = bar.line,
            bar = bar.index,
        )

        /** A cell is a beat: a chord starts, `.`, `/`, and a `%` cell lengthen the chord before, or hold the last bar's. */
        private fun chordsOf(cells: List<GridToken>): List<GridPlayedChord> {
            val chords = mutableListOf<GridPlayedChord>()
            cells.forEach { cell ->
                if (cell is GridToken.Chord) {
                    val names = cell.name.split(CHORD_SEPARATOR)
                    names.forEach { written ->
                        val name = written.takeUnless { it in noChordNames }
                        chords += GridPlayedChord(name, 1.0 / names.size)
                        lastChord = name
                    }
                } else {
                    val last = chords.lastOrNull()
                    if (last == null) chords += GridPlayedChord(lastChord, 1.0) else chords[chords.lastIndex] = last.copy(beats = last.beats + 1)
                }
            }
            return chords
        }

        private fun strokesOf(strum: GridWrittenBar) = strum.cells.flatMapIndexed { beat, cell ->
            if (cell !is GridToken.Strum) return@flatMapIndexed emptyList()
            cell.strokes.mapIndexedNotNull { index, stroke -> stroke?.let { GridPlayedStroke(beat + index.toDouble() / cell.strokes.size, it) } }
        }
    }
}
