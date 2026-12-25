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

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isLatinChordBeyondNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName

/**
 * Rows of one chord with no lyric under them: a song's closing chord, a bar between two verses, a row over another. One is
 * as likely a word, a form mark, or a name in a list of diagrams, so its place and the song's other rows have to speak
 * for it.
 */
internal object ChordSheetLoneChords {

    /**
     * Whether a song with no row of several chords still shows its chords: [FEWEST_ROWS] rows of one or more, each right
     * over a line of text, [FEWEST_NAMES] of them naming more than a letter could mean, or as many as only a song has ([isSheet]).
     */
    fun areUnambiguous(lines: List<Rendered>, candidates: List<List<Token>?>) = areNamesFull(lines, candidates) || isSheet(lines, candidates)

    /**
     * Whether so many of [lines] are [rows] of nothing but chords in capital letters, [FEWEST_SHEET_ROWS] at least and one
     * line in [MOST_LINES_PER_ROW], that bare letters are chords too. One of them has to come back, as in no index or
     * lettered list; a list of songs with the key of each under it reads alike. Only in text laid out in characters.
     */
    fun isSheet(lines: List<Rendered>, rows: List<List<Token>?>): Boolean {
        val named = lines.indices.filter { isCharacterColumns(lines[it]) }.mapNotNull { rows[it] }.filter { row -> row.isNotEmpty() && row.all { rowChord(it.text) && it.text.first().isUpperCase() && !isBareLatinNote(it.text) } }
        if (named.size < FEWEST_SHEET_ROWS || named.size * MOST_LINES_PER_ROW < lines.count { it.text.isNotBlank() }) return false
        val names = named.flatten().map { it.text }
        return names.distinct().size in FEWEST_NAMES..<names.size
    }

    private fun areNamesFull(lines: List<Rendered>, candidates: List<List<Token>?>): Boolean {
        val names = lines.indices.filter { isOverText(lines, candidates, it) }.mapNotNull { nameOf(candidates[it]) }
        val isLatin = isLatin(names)
        return names.size >= FEWEST_ROWS && names.count { !isBare(it, isLatin) } >= FEWEST_NAMES
    }

    /**
     * Which of [lines], a song whose chords are unambiguous, are rows of one chord on their own, [runs] being the
     * runs of such rows each is in. A chord's full name (`Em9`, `Bb`) is one, a bare note or a form mark (`G`, `A2`)
     * only where the song plays it over a lyric or in a row of several and it is beside another line or row, or among
     * rows printed one under the other that hold a full name or lead to a lyric (`F` over `C` over its line). Names
     * under a label are its value (a colon alone may end a lyric, which names leading to the next one tell), names
     * set apart one under the other past the last lyric are a list, and names before the song's first row or heading
     * are the page's, unless they touch what they lead to or one full name the song plays stands right before it. Only in text laid out in characters: in a measured
     * document a chord alone is as likely cut off from the row it was printed on.
     */
    fun of(lines: List<Rendered>, features: List<LineFeatures>, candidates: List<List<Token>?>, runs: Array<IntRange?>): BooleanArray {
        val isPrinted = BooleanArray(lines.size) { lines[it].text.isNotBlank() }
        val above = IntArray(lines.size)
        var printed = -1
        for (index in lines.indices) { above[index] = printed; if (isPrinted[index]) printed = index }
        val below = IntArray(lines.size)
        printed = lines.size
        for (index in lines.indices.reversed()) { below[index] = printed; if (isPrinted[index]) printed = index }
        val names = candidates.map(::nameOf)
        if (candidates.none(::isRowOfSeveral) && !areNamesFull(lines, candidates) && isSheet(lines, candidates)) return BooleanArray(lines.size) { names[it] != null && isCharacterColumns(lines[it]) }
        val opens = lines.indices.firstOrNull { index ->
            isRowOfSeveral(candidates[index]) || features[index].heading != null || features[index].isLabel || names[index] != null && isOverText(lines, candidates, index)
        } ?: return BooleanArray(lines.size)
        val overText = lines.indices.filter { isOverText(lines, candidates, it) || isRowOfSeveral(candidates[it]) }
        val played = overText.flatMapTo(HashSet()) { index -> candidates[index].orEmpty().map { rowChordName(it.text) } }
        val isLatin = isLatin(played)
        val areFormMarks = names.filterNotNull().filter { isBare(it, isLatin) }.distinct().take(2).map { it.first() } == listOf('A', 'B')
        val differs = BooleanArray(lines.size)
        for (index in lines.indices) if (names[index] != null) {
            differs[index] = listOf(above[index], below[index]).any { other -> names.getOrNull(other)?.let { it != names[index] && !isOverText(lines, candidates, other) } == true }
        }
        val isNoRow = BooleanArray(lines.size)
        val holdsFullName = BooleanArray(lines.size)
        val leadsToLyric = BooleanArray(lines.size)
        for (run in runs.filterNotNull().distinct()) {
            val isSeveral = run.first < run.last
            val isApart = !isPrintedAt(isPrinted, run.first - 1) && !isPrintedAt(isPrinted, run.last + 1)
            val isList = isApart && run.first > (overText.lastOrNull() ?: -1) && run.any { differs[it] }
            val label = lines.getOrNull(above[run.first])?.text?.trim().orEmpty()
            val isOverLyric = isSeveral && isOverText(lines, candidates, run.last)
            val isValue = features.getOrNull(above[run.first])?.heading == null && (label.endsWith(':') && !isOverLyric || ChordSheetChordList.isLabel(label))
            val next = lines.getOrNull(run.last + 1)?.text
            val isLeading = if (isSeveral) !next.isNullOrBlank() && ChordSheetMetadata.metadata(next) == null else candidates.getOrNull(run.last + 1) != null
            val first = below[run.last].let { under -> if (under < lines.size && ChordSheetVerseNumbers.isLine(lines[under].text)) below[under] else under }
            val isOpening = !isSeveral && first == opens && names[run.first]?.let { it in played && !isBare(it, isLatin) } == true
            isNoRow.fill(isList || isValue || run.last < opens && !isLeading && !isOpening, run.first, run.last + 1)
            holdsFullName.fill(isSeveral && run.any { index -> names[index]?.let { !isBare(it, isLatin) } == true }, run.first, run.last + 1)
            leadsToLyric.fill(isOverLyric, run.first, run.last + 1)
        }
        return BooleanArray(lines.size) { index ->
            val name = names[index] ?: return@BooleanArray false
            if (runs[index] == null || isNoRow[index] || !isCharacterColumns(lines[index])) return@BooleanArray false
            val isBeside = isPrintedAt(isPrinted, index - 1) || isPrintedAt(isPrinted, index + 1) || listOf(above[index], below[index]).any { candidates.getOrNull(it) != null }
            val isPlayed = name in played && isBeside
            !isBare(name, isLatin) || holdsFullName[index] || !areFormMarks && (isPlayed || leadsToLyric[index])
        }
    }

    private fun isPrintedAt(isPrinted: BooleanArray, index: Int) = isPrinted.getOrElse(index) { false }

    private fun isRowOfSeveral(candidate: List<Token>?) = candidate != null && candidate.count { rowChord(it.text) } > 1

    private fun isOverText(lines: List<Rendered>, candidates: List<List<Token>?>, index: Int) =
        nameOf(candidates[index]) != null && index < lines.lastIndex && candidates[index + 1] == null &&
            lines[index + 1].text.trim().let { it.isNotEmpty() && !it.startsWith('[') && ChordSheetHeadings.parse(it)?.isAmbiguous != false && ChordSheetMetadata.metadata(it) == null }

    private fun nameOf(candidate: List<Token>?) =
        candidate?.filter { rowChord(it.text) }?.singleOrNull()?.text?.takeIf { it.first().isUpperCase() }?.let(::rowChordName)

    /**
     * A name that is as likely a letter, a sung syllable, a grade, a part of a form, or a number (`A`, `La`, `B+`, `A2`,
     * `B29`), or a word where the sheet is not written in Latin (`Lamb`).
     */
    private fun isBare(name: String, isLatin: Boolean) =
        formMark.matches(name) || if (isLatin) isBareLatinNote(name) else ChordProChordNames.latinExpanded(name) != null

    /** Whether [name] is one that a letter in either case, a part of a form, or a pitch is written as too (`a`, `H`, `A2`, `E4`). */
    fun isFormMark(name: String) = formMark.matches(name.replaceFirstChar(Char::uppercaseChar))

    /** Whether a song's [names] are Latin ones, one of which may be the word itself. */
    private fun isLatin(names: Collection<String>) = names.distinct().count(::isLatinChordBeyondNote) >= FEWEST_NAMES

    private val formMark = Regex("^[A-H](?:[+-]|(?!(?:6|7|9|11|13|69)$)[0-9]*)$")

    private const val FEWEST_ROWS = 3
    private const val FEWEST_NAMES = 2
    private const val FEWEST_SHEET_ROWS = 8
    private const val MOST_LINES_PER_ROW = 4
}
