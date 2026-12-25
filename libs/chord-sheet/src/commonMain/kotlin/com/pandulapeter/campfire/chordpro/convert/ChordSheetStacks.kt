/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordRow
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks

/**
 * Chords printed one a line, one under the other (`Am` over `F` over `C`), as a page breaks a row whose chords are elements
 * of their own: what is played one after the other is written as the one row it is. [lines] and [candidates] have each
 * such row in place of its last line's, the others being in [omitted].
 *
 * The last chord over a lyric stays on its syllable, the ones above it being played before it: that they may be the lyric's
 * row is not told apart from a lyric cut into pieces, each with its chord on top. A chord with a count behind it stands
 * by itself, as the count may be drawn beside all of them (`G  \ 3x`) and would be a lie in their middle. Only in typed
 * text: a printed page, a fixed-width one too, breaks its rows where it means to ([asPrinted]).
 */
internal class ChordSheetStacks private constructor(val lines: List<Rendered>, val candidates: List<List<Token>?>, val omitted: Set<Int>) {

    companion object {
        /** The [lines] of a document's song, each row where it is printed. */
        fun asPrinted(lines: List<Rendered>, candidates: List<List<Token>?>, omitted: Set<Int>) = ChordSheetStacks(lines, candidates, omitted)

        /** The [lines] of a typed song, each of the kind in [kinds], those at [omitted] being its header's. */
        fun of(lines: List<Rendered>, kinds: List<LineKind>, candidates: List<List<Token>?>, omitted: Set<Int>): ChordSheetStacks {
            fun isSingle(index: Int) = kinds[index] == LineKind.CHORD && index !in omitted && !lines[index].isFromLabel && !lines[index].isBehindWords &&
                lines[index].bidi == null && candidates[index].orEmpty().let { row -> row.count { rowChord(it.text) } == 1 && row.none { ChordProRowMarks.repeatCount.matches(it.text) } }
            val written = lines.toMutableList()
            val rows = candidates.toMutableList()
            val dropped = mutableSetOf<Int>()
            var index = 0
            while (index < lines.size) {
                val first = index
                while (index < lines.size && isSingle(index)) index++
                if (index - first < 2) {
                    index = maxOf(index, first + 1)
                    continue
                }
                val stack = first until index
                val isOverLyric = kinds.getOrNull(index) == LineKind.LYRIC && index !in omitted
                val group = if (isOverLyric) first..<stack.last else stack
                if (group.first == group.last) continue
                val row = joined(lines.slice(group))
                val tokens = chordRow(row)?.tokens ?: continue
                written[group.last] = row
                rows[group.last] = tokens
                dropped += group.first..<group.last
            }
            return ChordSheetStacks(written, rows, omitted + dropped)
        }

        private fun joined(stack: List<Rendered>): Rendered {
            val text = StringBuilder()
            val positions = mutableListOf<Double>()
            for (line in stack) {
                if (text.isNotEmpty()) { text.append(' '); positions += positions.last() }
                for (at in line.indent..line.text.lastIndex) {
                    text.append(line.text[at])
                    positions += maxOf(line.positions[at], positions.lastOrNull() ?: 0.0)
                }
            }
            return stack.last().copy(text = text.toString(), positions = positions.toDoubleArray(), source = stack.last().source.copy(spans = stack.flatMap { it.source.spans }))
        }
    }
}
