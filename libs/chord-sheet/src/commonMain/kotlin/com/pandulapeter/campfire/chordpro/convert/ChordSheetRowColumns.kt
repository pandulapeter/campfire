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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.isUnaligned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isPositioned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.noChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isRowOfSeveral
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * Whether the columns of a song's chord rows are where its chords are played. A page or a paste that collapses runs of
 * spaces leaves every row of the song so (`Am F` over a long line), which one row alone does not tell: its two chords may
 * well be meant over the line's first words. The song's rows together do, where none of them keeps a gap of two or is set
 * in past its lyric.
 */
internal object ChordSheetRowColumns {

    /** Whether [row] starts two columns or more right of the [lyric] under it, as only one that kept its spaces does. */
    private fun isSetIn(row: Rendered, lyric: Rendered) = lyric.bidi == null && row.left - lyric.left >= 2

    /**
     * Whether the last chord of a [row] of [tokens], one set in past its [lyric], stands over the last of the lyric's words or
     * past it: the spaces typed before it brought it there. Says nothing of a line holding right-to-left text,
     * which ends on its other side, nor of one word, which a script without spaces makes of a whole line.
     */
    fun reachesLastWord(row: Rendered, tokens: List<Token>, lyric: Rendered): Boolean {
        val words = ChordSheetChordWords.tokens(lyric.text)
        val last = tokens.lastOrNull { rowChord(it.text) }
        return lyric.bidi == null && isSetIn(row, lyric) && words.size > 1 && last != null && row.positions[last.index] >= lyric.positions[words.last().index]
    }

    /**
     * [lines], a typed song's, with every row of several chords over a longer lyric marked as one no lyric is written under
     * ([Rendered.isFromLabel]), where the song's rows lost their columns; [lines] themselves where any row kept them, or
     * too few could have to tell. A document's rows say nothing by their spaces, being placed by an indent or a position.
     */
    fun withLostSetApart(lines: List<Rendered>, kinds: List<LineKind>, candidates: List<List<Token>?>): List<Rendered> {
        val rows = lines.indices.filter { kinds[it] == LineKind.CHORD && !lines[it].isFromLabel && !lines[it].isBehindWords }
        fun lyricUnder(index: Int) = lines.getOrNull(index + 1)?.takeIf { kinds[index + 1] == LineKind.LYRIC }
        val several = rows.filter { isRowOfSeveral(candidates[it]) }.toSet()
        if (several.size < FEWEST_ROWS || rows.any { index -> isSpaced(lines[index], candidates[index].orEmpty()) || lyricUnder(index)?.let { isSetIn(lines[index], it) } == true }) return lines
        return lines.mapIndexed { index, line ->
            val isLost = index in several && lyricUnder(index)?.let { Graphemes.width(it.text.trim()) > line.text.trim().length } == true
            if (isLost) line.copy(isFromLabel = true, hasLostColumns = true) else line
        }
    }

    /**
     * The [tokens] of a chord [row] written on a line of its own, in the order they are played. Over the words of a
     * right-to-left [lyric] (null where none is under the row) that is the last name first, as such a row set into its lyric
     * is read, but for one a label names (`Intro: C G`), which is played by itself.
     */
    fun inPlayedOrder(row: Rendered, tokens: List<Token>, lyric: Rendered?): List<Token> {
        if (lyric?.bidi == null || writingDirectionOf(lyric.text) == WritingDirection.LEFT_TO_RIGHT) return tokens
        if (!row.hasLostColumns && (row.isFromLabel || !isUnaligned(row, tokens, lyric))) return tokens
        fun isPlayed(word: Token) = rowChord(word.text) || word.text in noChord
        val names = tokens.filter(::isPlayed).asReversed().iterator()
        return tokens.map { if (isPlayed(it)) it.copy(text = names.next().text) else it }
    }

    /** Whether two neighbours of the [names] of a [row] stand apart with no remark of the row between them, which parts them by its own width. */
    private fun isSpaced(row: Rendered, names: List<Token>) = names.zipWithNext().any { (name, next) ->
        isPositioned(listOf(name, next)) && row.remarks.none { it.start > row.positions[name.index] && it.start < row.positions[next.index] }
    }

    private const val FEWEST_ROWS = 3
}
