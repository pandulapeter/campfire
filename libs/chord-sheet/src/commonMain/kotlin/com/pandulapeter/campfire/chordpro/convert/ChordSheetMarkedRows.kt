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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.furniture
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowTokens
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/** The rows a format marks as chords itself, where a word that is no chord name is no reason to doubt the others. */
internal object ChordSheetMarkedRows {

    /**
     * [row] with every word that is no chord (`then`, `D/F#m`) made a note over the lyric, which is what a word in italics
     * among upright chords is, and with the punctuation around chords (`G.`, `C.Am.F.`, `(A  D  E)`) left out. A row more
     * of whose words are no chords than are (`Pace: G  Slowly`) is returned as it is, a line of text.
     */
    fun withNotes(row: ChordSheet.Line): ChordSheet.Line {
        if (row.spans.any { it.pieces.isNotEmpty() }) return row
        val words = row.spans.flatMap(::withoutPunctuation)
        val notes = words.filterNot(::isReadable)
        if (notes.size * 2 > words.size) return row
        return row.copy(spans = words.map { if (it in notes) it.copy(isItalic = true) else it })
    }

    private fun isReadable(word: ChordSheet.Span) = rowTokens(word.text).all { rowChord(it.text) || furniture(it.text) }

    /** The chords [word] holds between punctuation, each where it stands; [word] itself where any piece is no chord. */
    private fun withoutPunctuation(word: ChordSheet.Span): List<ChordSheet.Span> {
        if (isReadable(word)) return listOf(word)
        val pieces = unpunctuated.findAllInOnePass(word.text).toList()
        if (pieces.isEmpty() || !pieces.all { rowChord(it.value) }) return listOf(word)
        return pieces.map { word.copy(text = it.value, start = word.start + it.range.first, end = word.start + it.range.last + 1) }
    }

    private val unpunctuated = Regex("""[^.,()]+(?:\([^()]*\))?""")
}
