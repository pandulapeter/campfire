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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isChordOrLatinName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.edit.ChordProChordLinesAbove
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.chordpro.text.replaceInOnePass

/**
 * Chord rows whose chords stand in brackets (`[G] [Am7]`) over the lyrics rather than in them. A text of them is no
 * ChordPro, which sets a chord against its syllable, and its brackets would be escaped as a lyric's are.
 */
internal object ChordSheetBracketedRows {

    /**
     * [lines] with the brackets of every such row blanked, each chord standing where its bracket opened, so that it is read
     * as any other chord row. Only where one of them holds two chords or there are two of them: a lone `[C]` is as likely
     * a footnote's mark, and over lyrics whose other chord rows stand without brackets it is the letter of a section.
     */
    fun unbracketed(lines: List<Rendered>): List<Rendered> {
        val rows = rowsWithoutBrackets(lines.map { it.text })
        return lines.mapIndexed { index, line ->
            val text = rows[index]?.takeIf { line.bidi == null } ?: return@mapIndexed line
            line.copy(text = text, positions = line.positions.copyOf(text.length))
        }
    }

    /**
     * How many of [lines] are such rows placed over a lyric by their spacing ([ChordProChordLinesAbove]), 0 where the text may
     * be ChordPro all the same, since reading that as a chord sheet would lose its chords. It may be where a line sets a chord
     * among words or holds an annotation (`[*stop]`), where chords stand over a lyric without being spaced over it, which is
     * how ChordPro writes an instrumental bar, and where a single row is all there is, as likely one over a remark.
     */
    fun countOverLyrics(lines: List<String>): Int {
        val rows = rowsWithoutBrackets(lines)
        val chordLines = lines.indices.filter { index -> ChordProDirectives.brackets(lines[index]).any { it.content.startsWith('*') || isChordOrLatinName(it.content) } }
        if (chordLines.any { rows[it] == null }) return 0
        val (placed, unplaced) = chordLines.filter { index -> lines.getOrNull(index + 1)?.let(::isLyric) == true }
            .partition { ChordProChordLinesAbove.isPlacedChordLine(lines[it]) }
        // A single chord at the start of a line is written alike either way.
        if (unplaced.any { ChordProDirectives.brackets(lines[it]).size >= 2 }) return 0
        return placed.size.takeIf { it >= 2 } ?: 0
    }

    /** Whether [line] is sung words, and not a remark on how the row over it is played (`(repeat)`, `x2 times`). */
    private fun isLyric(line: String) = '[' !in line && !line.trimStart().startsWith('#') && sungWord.containsMatchIn(line) &&
        !line.trim().let { it.startsWith('(') && it.endsWith(')') } && !repeatCount.containsMatchIn(line) && chordRow(line) == null && !ChordSheetConverter.isHeading(line)

    /** Each of [lines] that is such a row without its brackets, null for any other. */
    private fun rowsWithoutBrackets(lines: List<String>): List<String?> {
        val rows = lines.map(::rowOf)
        val chordCounts = rows.mapNotNull { it?.second }
        if (chordCounts.size < 2 && chordCounts.none { it >= 2 }) return lines.map { null }
        val hasPlainRows = lines.any { '[' !in it && chordRow(it) != null }
        return rows.map { row -> row?.takeIf { (_, count) -> count >= 2 || !hasPlainRows }?.first?.trimEnd() }
    }

    /**
     * The text of [line] without its brackets, as long as it was, and how many there are; null where it is no such row, one
     * with a chord outside brackets among them: there the brackets tell two kinds of chords apart ([ChordSheetLooseRows]).
     */
    private fun rowOf(line: String): Pair<String, Int>? {
        if ('[' !in line) return null
        val chords = bracket.findAllInOnePass(line).map { it.groupValues[1] }.toList()
        if (chords.isEmpty() || !chords.all(::rowChord)) return null
        if (chordRow(bracket.replaceInOnePass(line) { "" }) != null) return null
        val text = bracket.replaceInOnePass(line) { "${it.groupValues[1]}  " }
        return (text to chords.size).takeIf { chordRow(text) != null }
    }

    private val repeatCount = Regex("(?:^|\\s)(?:x\\s?[0-9]+|[0-9]+\\s?x)(?:\\s|$)", RegexOption.IGNORE_CASE)
    private val sungWord = Regex("\\p{L}{2}")
    private val bracket = Regex("""\[([^\[\]\s]+)]""")
}
