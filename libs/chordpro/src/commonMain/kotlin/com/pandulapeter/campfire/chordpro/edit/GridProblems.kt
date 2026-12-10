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

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem.Kind
import com.pandulapeter.campfire.chordpro.grid.ChordProGridBars
import com.pandulapeter.campfire.chordpro.grid.ChordProGridPlayback
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.GridShapes
import com.pandulapeter.campfire.chordpro.syntax.GridStrums

/**
 * The problems of one `{start_of_grid}` … `{end_of_grid}` environment, read a line at a time ([line]) and closed by
 * [end], since a repeat may run over all of its lines. Lines are read as the parser reads them ([margins] being the
 * grid's shape) and their bar lines as [ChordProGridBars] does, so a sign is marked where the playback takes it.
 *
 * A volta and a repeat inside a section are no problem: only the section sheet cannot write them. A `:|` closing a
 * volta's later ending (`|1 … :|2 … :|3`) has no `|:` of its own, so one is taken as closing a repeat where a volta was
 * opened since the last `:|`.
 *
 * A bar counted otherwise than most of the grid's is uneven only where its cells do not divide [beats], the meter's, nor
 * a whole number of cells make a beat: `| C G |` among bars of four in 4/4 is two beats each, and a bar of twelve is
 * triplets.
 */
internal class GridProblems(
    private val margins: GridShapes.Margins?,
    private val beats: Int,
    private val problems: MutableList<ChordProProblem>,
) {

    private val openRepeats = ArrayDeque<IntRange>()
    private var isInEndings = false

    /** Each timed bar read so far ([com.pandulapeter.campfire.chordpro.grid.GridWrittenBar.isTimed]): its cells and their range. */
    private val timedBars = mutableListOf<Pair<Int, IntRange>>()

    /** Reads the grid line [line] that starts at [lineStart] in the text. */
    fun line(line: String, lineStart: Int) {
        val words = ChordProTokens.words(line)
        if (words.isEmpty()) return
        val tokens = ChordProTokens.parseGridTokens(line.trim(), margins)
        fun rangeOf(index: Int) = words[index].range.let { lineStart + it.first..lineStart + it.last }
        if (GridStrums.opensRow(words.first().value)) {
            // A cell of a strum row that is no stroke is read as a chord, which a strum row never plays.
            tokens.forEachIndexed { index, token -> if (token is GridToken.Chord) problems += ChordProProblem(Kind.UNREADABLE_CELL, rangeOf(index)) }
            return
        }
        val lastCell = tokens.indexOfLast { !it.isLabel }
        tokens.forEachIndexed { index, token ->
            when {
                token is GridToken.Chord && !isReadable(token.name) -> problems += ChordProProblem(Kind.UNREADABLE_CELL, rangeOf(index))
                token is GridToken.Bar && index <= lastCell -> barLine(token.text, rangeOf(index), opensBar = index < lastCell)
            }
        }
        ChordProGridBars.linesOf(listOf(tokens)).single().bars.zip(ChordProGridBars.barTokensOf(tokens)).forEach { (bar, span) ->
            if (bar.isTimed) timedBars += bar.cells.size to (rangeOf(span.cells.first).first..rangeOf(span.cells.last).last)
        }
        if (lastCell >= 0 && lastCell < words.lastIndex) {
            val trailing = words.subList(lastCell + 1, words.size)
            if (!ChordProGridPlayback.isCount(trailing.joinToString(" ") { it.value }) && trailing.any { ChordProGridPlayback.isCount(it.value) }) {
                problems += ChordProProblem(Kind.COUNT_WITH_TEXT, lineStart + trailing.first().range.first..lineStart + trailing.last().range.last)
            }
        }
    }

    /** Ends the grid: a repeat still open is left so, and a bar of an uneven count is marked. */
    fun end() {
        openRepeats.forEach { problems += ChordProProblem(Kind.REPEAT_LEFT_OPEN, it) }
        openRepeats.clear()
        val common = timedBars.groupingBy { it.first }.eachCount().entries.maxWithOrNull(compareBy({ it.value }, { it.key }))?.key
        timedBars.forEach { (cells, range) ->
            if (cells != common && beats % cells != 0 && cells % beats != 0) problems += ChordProProblem(Kind.UNEVEN_BAR, range)
        }
        timedBars.clear()
    }

    /** A bar line [text] standing at [range], whose volta numbers the bar after it where [opensBar]. */
    private fun barLine(text: String, range: IntRange, opensBar: Boolean) {
        val kind = ChordProGridBars.kindOf(text)
        if (kind.closesRepeat) {
            if (openRepeats.isNotEmpty()) {
                openRepeats.removeLast()
            } else if (!isInEndings) {
                problems += ChordProProblem(Kind.REPEAT_WITHOUT_START, range)
            }
            isInEndings = false
        }
        if (kind.opensRepeat) {
            openRepeats.addLast(range)
            isInEndings = false
        }
        if (opensBar && (text.filter { it.isDigit() }.toIntOrNull() ?: 0) > 0) isInEndings = true
    }

    /** Whether every chord of a cell (`C~G`) is one the playback names, or a no chord. */
    private fun isReadable(cell: String) = cell.split(CELL_SEPARATOR).all { name ->
        name.isEmpty() || ChordProGridPlayback.isNoChord(name) || ChordProChords.parse(ChordProChordNames.withoutShapeMark(name)) != null
    }

    private val GridToken.isLabel get() = this is GridToken.Text && text != CHORD_POSITION

    private companion object {
        const val CHORD_POSITION = "/"
        const val CELL_SEPARATOR = "~"
    }
}
