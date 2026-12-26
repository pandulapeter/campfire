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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/**
 * The chords a printed sheet sets among its words in square brackets (`[C]Hello [G]world`), the way a ChordPro file writes
 * them. A text of them is ChordPro and handed back as it is, but a document of them is a page laid out like any other: it
 * has titles, headings, and several songs, so each is converted like the others and only keeps its brackets.
 */
internal object ChordSheetInlineBrackets {

    /** Whether [lines], a whole document's, set their chords so: a stray `[C]` after a word is as likely a footnote's mark. */
    fun areWrittenIn(lines: List<Rendered>): Boolean {
        val inline = lines.count { holdsInlineChords(it.text) }
        return inline > 0 && inline * LINES_PER_INLINE_LINE >= lines.count { it.text.isNotBlank() }
    }

    /**
     * A song's [lines] with the bracketed chords told from other brackets ([Rendered.hasInlineChords]) where its document
     * [isWrittenSo], or where it sets one against a letter itself. A row of nothing but them loses its brackets and is set over
     * the lyric under it ([ChordSheetBracketedRows]), unless that lyric holds chords of its own. Empty brackets, which a sheet
     * prints where a chord is struck again, are left out.
     */
    fun read(lines: List<Rendered>, isWrittenSo: Boolean): List<Rendered> {
        val rows = ChordSheetBracketedRows.unbracketed(lines)
        if (!isWrittenSo && lines.none { line -> isAgainstLetter(line.text) }) return rows
        return lines.mapIndexed { index, line ->
            when {
                rows[index].text != line.text && lines.getOrNull(index + 1)?.let { holdsInlineChords(it.text) } != true -> rows[index]
                else -> withoutEmptyBrackets(line).copy(hasInlineChords = chords(line.text).any())
            }
        }
    }

    /** Whether any brackets of [text] hold a chord, whatever stands around them. */
    fun holdsChord(text: String) = ChordProDirectives.brackets(text).any { chord(it.content) }

    private fun chords(text: String) = if ('[' !in text) emptySequence() else bracket.findAllInOnePass(text).filter { chord(it.groupValues[1]) }

    /** Whether [text] is a line of words with chords in brackets among them. */
    private fun holdsInlineChords(text: String): Boolean {
        val inBrackets = chords(text).sumOf { match -> match.value.count(Char::isLetter) }
        return inBrackets > 0 && text.count(Char::isLetter) > inBrackets
    }

    private fun isAgainstLetter(text: String) = chords(text).any { text.getOrNull(it.range.last + 1)?.isLetter() == true }

    private fun withoutEmptyBrackets(line: Rendered): Rendered {
        if ("[]" !in line.text) return line
        val dropped = BooleanArray(line.text.length)
        emptyBrackets.findAllInOnePass(line.text).forEach { match ->
            // One of the two spaces around them goes with them.
            val isSpaced = line.text.getOrNull(match.range.first - 1)?.isWhitespace() != false && line.text.getOrNull(match.range.last + 1)?.isWhitespace() == true
            for (index in match.range.first..match.range.last + if (isSpaced) 1 else 0) dropped[index] = true
        }
        return line.without { dropped[it] }
    }

    private const val LINES_PER_INLINE_LINE = 4
    private val bracket = Regex("""\[([^\[\]\s]+)]""")
    private val emptyBrackets = Regex("""\[]""")
}
