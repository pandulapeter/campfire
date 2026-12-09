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
    internal const val MAX_BARS = 4096
    internal const val MAX_COUNT = 16
    private const val CHORD_SEPARATOR = "~"
    private val countRegex = Regex("\\(?(?:[xX×](\\d{1,3})|(\\d{1,3})[xX×])\\)?")
    private val noChordNames = setOf("N.C.", "N.C", "NC", "n.c.", "nc")

    /**
     * The bars of the grid whose lines are [run] (each a line's tokens) in the order they are heard: repeats and voltas
     * (nested too) taken, `%` and `%%` played again, a line's trailing count (`x3`) repeating it, and each bar given the
     * strokes of the strum row under it ([GridStrumRows]). Empty where the run has no bar; a bar where no chord sounds has
     * chords named null, which is silence.
     */
    public fun barsOf(run: List<List<GridToken>>): List<GridPlayedBar> {
        val lines = ChordProGridBars.linesOf(run)
        val commonLength = ChordProGridBars.commonBarLength(lines)
        val bars = flatBarsOf(lines, commonLength)
        return Player(commonLength).play(bars)
    }

    /** One written bar of a chord row, with what its line and the bars around it add to it. */
    private class FlatBar(
        val written: GridWrittenBar,
        val line: Int,
        val index: Int,
        /** The strokes of the strum row under the bar, laid over [cells] cells, or null where none reaches it. */
        val strokes: List<GridPlayedStroke>?,
        /** The cells the bar is heard with where it is written out, the run's common bar length where it is not. */
        val cells: Int,
        val opensRepeat: Boolean,
        val closesRepeat: Boolean,
        /** The passes a trailing count asks of the repeat this bar closes, or null for the usual two or the voltas'. */
        val count: Int?,
        /** The pass of its repeat this bar is played on, where it is a part of a volta's ending. */
        var ending: Int? = null,
        /** Whether the bar is the last ending of its repeat, after which the repeat is over. */
        var isLastEnding: Boolean = false,
    )

    private fun flatBarsOf(lines: List<GridWrittenLine>, commonLength: Int): List<FlatBar> {
        val bars = mutableListOf<FlatBar>()
        lines.forEachIndexed { lineIndex, line ->
            if (line.isStrumRow || line.bars.isEmpty()) return@forEachIndexed
            val capacities = line.bars.map { if (it.isTimed) it.cells.size else commonLength }
            val strokes = lines.getOrNull(lineIndex + 1)?.takeIf { it.isStrumRow }?.let { GridStrumRows.strokesOf(line, it, capacities) }
            val count = line.trailing?.let(::countOf)
            val lastClosing = line.bars.indexOfLast { it.closing.closesRepeat }
            line.bars.forEachIndexed { index, bar ->
                // A count after a line with no repeat sign of its own repeats the line; after one with signs, its last repeat.
                val isCountedLine = count != null && lastClosing < 0
                bars += FlatBar(
                    written = bar,
                    line = lineIndex,
                    index = index,
                    strokes = strokes?.get(index),
                    cells = capacities[index],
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

    /** The passes a trailing count (`x3`, `3x`, `(x3)`) asks for, capped, or null where [trailing] is none or asks for fewer than two. */
    internal fun countOf(trailing: String) = countRegex.matchEntire(trailing.trim())?.let { match ->
        (match.groupValues[1].ifEmpty { match.groupValues[2] }).toIntOrNull()?.coerceAtMost(MAX_COUNT)?.takeIf { it >= 2 }
    }

    /** Whether [text] is written as a count, whatever the number it asks for (`x1`, `x0` among them). */
    internal fun isCount(text: String) = countRegex.matchEntire(text.trim()) != null

    /** Whether [name], a chord of a cell, is a no chord (`N.C.`), which plays silence. */
    internal fun isNoChord(name: String) = name in noChordNames

    /** A repeat being played: where it starts, and which pass of it this is. */
    private class Repeat(val start: Int, var pass: Int = 1)

    private class Player(private val commonLength: Int) {
        private val heard = mutableListOf<GridPlayedBar>()
        private var lastChord: String? = null

        fun play(bars: List<FlatBar>): List<GridPlayedBar> {
            val largestEndingFrom = largestEndingsOf(bars)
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
                    if (isRepeatedAgain(closed, bars[position], largestEndingFrom[position + 1])) {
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

        /**
         * Whether the repeat [closed] at [bar] goes round once more: by its count, by an ending still to come (one of the
         * endings right after it, the largest of which is [largestEndingAfter], numbered past this pass), or once.
         */
        private fun isRepeatedAgain(closed: Repeat, bar: FlatBar, largestEndingAfter: Int): Boolean {
            bar.count?.let { return closed.pass < it }
            return if (largestEndingAfter > 0) largestEndingAfter > closed.pass else closed.pass < 2
        }

        /**
         * For each position, the largest ending of the run of endings starting there (up to the first bar of none or the
         * first last ending, which it includes), 0 where the bar there has none, one past the end included. Built in one
         * backward pass rather than scanned from every closing bar, since a line of nothing but closing voltas would
         * otherwise be scanned to its end at each of them. A volta is numbered 1 or more, so 0 is no ending.
         */
        private fun largestEndingsOf(bars: List<FlatBar>): IntArray {
            val largest = IntArray(bars.size + 1)
            for (index in bars.indices.reversed()) {
                val ending = bars[index].ending ?: continue
                largest[index] = if (bars[index].isLastEnding) ending else maxOf(ending, largest[index + 1])
            }
            return largest
        }

        private fun hear(bar: FlatBar, next: FlatBar?) {
            val written = bar.written
            when {
                written.isCoveredByRepeat -> Unit
                written.repeatedBars > 0 -> {
                    val replayed = heard.takeLast(written.repeatedBars)
                    if (replayed.isEmpty()) heard += silentBar(bar)
                    replayed.forEachIndexed { index, played ->
                        val position = if (index == 1 && next?.written?.isCoveredByRepeat == true) next else bar
                        // The sign's own strokes were laid over the common bar length, and the bar it plays may be another.
                        val strokes = position.strokes?.map { it.copy(cell = it.cell * played.cells / position.cells, cells = it.cells * played.cells / position.cells) }
                        heard += played.copy(line = position.line, bar = position.index, strokes = strokes ?: played.strokes)
                    }
                }
                written.cells.isEmpty() -> heard += silentBar(bar)
                else -> heard += GridPlayedBar(chords = chordsOf(written.cells), cells = written.cells.size, strokes = bar.strokes, line = bar.line, bar = bar.index)
            }
        }

        /** A bar that holds the chord before it, or nothing where none has sounded yet. */
        private fun silentBar(bar: FlatBar) = GridPlayedBar(
            chords = listOf(GridPlayedChord(lastChord, commonLength.toDouble())),
            cells = commonLength,
            strokes = bar.strokes,
            line = bar.line,
            bar = bar.index,
        )

        /** A chord starts on its cell; `.`, `/`, and a `%` cell lengthen the chord before, or hold the last bar's. */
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
                    if (last == null) chords += GridPlayedChord(lastChord, 1.0) else chords[chords.lastIndex] = last.copy(cells = last.cells + 1)
                }
            }
            return chords
        }
    }
}
