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

import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter.Token
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter.TokenType
import com.pandulapeter.campfire.chordpro.grid.ChordProGridPlayback
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * The tokens of a grid line, read the way the parser reads it: each chord of a cell is a [TokenType.CHORD] (the `~`
 * joining two in one cell a mark), a strum row's strokes are coloured as what sounds, as a backing track's steps are,
 * and the bar lines (repeats and voltas included), beats, `%` signs, `/` positions, and a trailing count the playback
 * reads are marks ([TokenType.ANNOTATION]), as a chord row's bar lines and counts are. A margin label, and text after the
 * last bar that is no count, stay plain.
 */
internal object GridLineHighlights {

    private const val CHORD_POSITION = "/"
    private const val CELL_SEPARATOR = '~'

    /**
     * The tokens of the grid [line] starting at [lineStart] in the text, [margins] being its grid's shape. The words are
     * counted on the line as it is written rather than trimmed, which is the same words at the offsets the editor needs.
     */
    fun tokensOf(line: String, lineStart: Int, margins: GridShapes.Margins?): List<Token> {
        val words = ChordProTokens.words(line)
        val cells = ChordProTokens.parseGridTokens(line.trim(), margins)
        val lastCell = cells.indexOfLast { !it.isLabel }
        val isCounted = lastCell >= 0 && lastCell < cells.lastIndex &&
            ChordProGridPlayback.isCount(words.subList(lastCell + 1, words.size).joinToString(" ") { it.value })
        val tokens = ArrayList<Token>()
        words.zip(cells).forEachIndexed { index, (word, cell) ->
            val start = lineStart + word.range.first
            val end = lineStart + word.range.last + 1
            when {
                cell is GridToken.Chord -> addChords(word.value, start, tokens)
                cell is GridToken.Strum -> tokens += Token(TokenType.CHORD, start, end)
                !cell.isLabel || (index > lastCell && isCounted) -> tokens += Token(TokenType.ANNOTATION, start, end)
            }
        }
        return tokens
    }

    /** The chords of the cell [cell] written at [start], each a token, the `~` between them a mark. */
    private fun addChords(cell: String, start: Int, tokens: MutableList<Token>) {
        var partStart = 0
        for (index in 0..cell.length) {
            if (index < cell.length && cell[index] != CELL_SEPARATOR) continue
            if (index > partStart) tokens += Token(TokenType.CHORD, start + partStart, start + index)
            if (index < cell.length) tokens += Token(TokenType.ANNOTATION, start + index, start + index + 1)
            partStart = index + 1
        }
    }

    private val GridToken.isLabel get() = this is GridToken.Text && text != CHORD_POSITION
}
