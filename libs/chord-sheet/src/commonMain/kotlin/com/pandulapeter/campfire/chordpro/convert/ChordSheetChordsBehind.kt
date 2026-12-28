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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLetter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Chords printed behind the words of each line rather than over them (`Down the long road      C  G  Am`), as Polish and
 * Czech songbooks set theirs. Such a line is read as the row of its chords and the lyric under it, before anything else
 * reads the song, so that every later rule meets the chords as a row's and they end the line they were printed on.
 *
 * One line proves nothing: a page read across two columns, or a list of songs with their keys, ends lines so too. A song
 * is written this way where several lines are, and more of them than it has chord rows over a lyric, a line under such a
 * row not counting: its chords go on from the row's, which they join. In any other song a line ends in chords only where
 * its rows play them ([withEndsSet]).
 */
internal object ChordSheetChordsBehind {

    /** A line's words up to [wordsEnd] and the chords from [start], both indexes of its text, the chords printed at [x], [isApart] by a gap no words leave. */
    class Tail(val wordsEnd: Int, val start: Int, val x: Double, val isApart: Boolean)

    /** The rows a book of [lines] prints behind its words, read from it as [split] reads a song's; none where it prints them otherwise. */
    fun rowsOf(lines: List<Rendered>): List<Rendered> {
        val tails = lines.map { it.tail }
        val behind = tails.count { it?.isApart == true }
        // A book of any size has a few lines that look so.
        if (!isWrittenIn(lines, tails, FEWEST_LINES) || behind * MOST_LINES_PER_TAIL < lines.count { LineFeatures.isSung(it.text) }) return emptyList()
        return lines.mapIndexedNotNull { index, line -> tails[index]?.takeIf { it.isApart }?.let { parts(line, it).first() } }
    }

    /**
     * [lines], a song's, with the chords behind their words as rows of their own. [isBook] is whether its book has such
     * [rowsOf], which one line of the song then is enough for, and [opensWithTitle] whether its first line may be its title,
     * behind which stands its key.
     */
    fun split(lines: List<Rendered>, isBook: Boolean = false, opensWithTitle: Boolean = true): List<Rendered> {
        val first = if (opensWithTitle) lines.indexOfFirst { it.text.isNotBlank() } else -1
        val tails = lines.mapIndexed { index, line -> if (index == first || line.isSongTitle) null else line.tail }
        if (!isWrittenIn(lines, tails, if (isBook) 1 else FEWEST_LINES)) return withEndsSet(lines, tails)
        // The longest line of a verse may reach the column its chords stand in, which is then all that tells them.
        val columns = tails.filterNotNull().filter { it.isApart }.groupingBy { it.x.roundToInt() }.eachCount()
        fun isInColumn(tail: Tail) = tail.x.roundToInt().let { x -> (x - 1..x + 1).sumOf { columns[it] ?: 0 } } > 1
        return withTailsSet(lines, lines.map(::isRowOver)) { index, _ -> tails[index]?.takeIf { it.isApart || isInColumn(it) } }
    }

    /**
     * [lines], a song's with its chords over the words, with the chords a line ends in after its last word (`and nobody is
     * home    G  D`) set apart from it ([withTailsSet]) where the song's rows play them.
     */
    private fun withEndsSet(lines: List<Rendered>, tails: List<Tail?>): List<Rendered> {
        val isRow = lines.map(::isRowOver)
        val played = lines.indices.filter { isRow[it] }.flatMapTo(HashSet()) { index ->
            namesIn(lines[index].text).takeIf { names -> names.size > 1 || lines.getOrNull(index + 1)?.let { LineFeatures.isSung(it.text) } == true }.orEmpty()
        }
        if (played.size < 2) return lines
        return withTailsSet(lines, isRow) { index, row -> tails[index]?.takeIf { !isRow[index] && isPlayed(lines[index], it, played, row) } }
    }

    private fun isRowOver(line: Rendered) = !line.isBehindWords && ChordSheetLooseRows.isReadable(line) && (line.row != null || ChordSheetSpellings.isRow(line.text))

    /**
     * [lines] with the chords [tailOf] finds behind a line, given its index and the row over it, put on that row, or on one
     * of their own where it has none. Chords already on that row where they stand are only typed twice.
     */
    private fun withTailsSet(lines: List<Rendered>, isRow: List<Boolean>, tailOf: (index: Int, row: Rendered?) -> Tail?): List<Rendered> {
        val set = mutableListOf<Rendered>()
        lines.forEachIndexed { index, line ->
            val row = set.lastOrNull()?.takeIf { index > 0 && isRow[index - 1] && it.bidi == null && '|' !in it.text }
            val tail = tailOf(index, row)
            if (tail == null) {
                set += line
                return@forEachIndexed
            }
            val (chords, words) = parts(line, tail)
            if (row == null) {
                set += chords
            } else if (!isAgain(row, chords)) {
                set[set.lastIndex] = joined(row, chords)
            }
            set += words
        }
        return set
    }

    /**
     * Whether the [tail] of [line], under the chord [row] or under none, is chords the song plays rather than its last words:
     * one of them a capital of its rows ([played]) and any other played too or more than a letter, behind words that hold no
     * chord and are no label, and after a gap no words leave, since a line may end in a letter it sings (`vitamin D`).
     */
    private fun isPlayed(line: Rendered, tail: Tail, played: Set<String>, row: Rendered?): Boolean {
        val head = line.text.substring(0, tail.wordsEnd)
        if (!tail.isApart || line.isDetail || line.hasInlineChords || '|' in line.text || isLabel(head)) return false
        val names = tokens(line.text.substring(tail.start)).map { it.text }.filterNot(::furniture).map { it.trim(',', '(', ')') }
        if (!names.all { it in played || isFullName(it) } || names.none { it in played && it.first().isUpperCase() }) return false
        if (names.all(::isSyllable)) return false
        // A chord may have a remark stuck to it (`G7{pause}`).
        val words = tokens(head).map { word -> word.text.trim { !it.isLetterOrDigit() && it != '#' }.substringBefore('{') }
        val isFirstChord = isChordAmongWords(words.first())
        return words.drop(1).none(::isChordAmongWords) && words.size >= (if (isFirstChord) 3 else if (row == null) 2 else 1)
    }

    private fun namesIn(row: String) = tokens(row).map { it.text.trim(',', '(', ')') }.filter { it.isNotEmpty() && (rowChord(it) || ChordSheetSpellings.any.nameOf(it) != null) }

    /** Whether [name] is a chord by more than a letter or a note, which a word may be too. */
    private fun isFullName(name: String) = name.firstOrNull()?.isUpperCase() == true && rowChord(name) && !isBareLetter(name) && !isBareLatinNote(name)

    /** Whether [name] is a Latin note written as a sung syllable is (`La`), not in capitals throughout. */
    private fun isSyllable(name: String) = name.any(Char::isLowerCase) && isBareLatinNote(name.replaceFirstChar(Char::uppercaseChar))

    private fun isChordAmongWords(word: String) = word.firstOrNull()?.isUpperCase() == true && rowChord(word) && !isSyllable(word)

    /**
     * Whether [head], what stands before a line's last chords, is a row's first ones, though a name in it is misspelt or
     * several run together (`Fa Do SOl7+`, `si LASOL si`): most of its words are Latin names, and one is typed as no word is,
     * since `la mi` is sung too, in capitals as well (`SI, MI AMOR`). So is a row of letters alone where two are run together (`C d gC`).
     */
    private fun isRowOfNames(head: String): Boolean {
        val words = tokens(head).map { word -> word.text.trim { !it.isLetterOrDigit() && it !in "#+-" } }
        val names = words.filter(latinNames::matches)
        val isMarked = names.any { name -> name.any { it.isDigit() || it == '#' } } ||
            words.any { word -> word.drop(1).any(Char::isUpperCase) && (word.any(Char::isLowerCase) || namesRunTogether.matches(word)) } ||
            names.any { it.endsWith('-') } && names.distinctBy { it.lowercase().filter(Char::isLetter) }.size > 1
        return isMarked && names.size * 2 > words.count { it.any(Char::isLetter) } || words.all(letterNames::matches) && words.any(lettersRunTogether::matches)
    }

    /** Whether [head] leads to what stands behind it (`Chords for beginners:`, `Intro: twice`). */
    private fun isLabel(head: String) = head.last() in ":]" || head.indexOf(':').let { it > 0 && ChordSheetHeadings.parse(head.substring(0, it + 1)) != null }

    /** Whether the [row] over a line ends in the same [chords] as the line, in the same places. */
    private fun isAgain(row: Rendered, chords: Rendered): Boolean {
        val typed = tokens(chords.text)
        val over = tokens(row.text).takeLast(typed.size)
        return typed.size > 1 && over.map { it.text } == typed.map { it.text } &&
            over.zip(typed).all { (first, second) -> abs(row.positions[first.index] - chords.positions[second.index]) <= 1.0 }
    }

    /** The [row] with [chords] among its own in the order they are printed, each where it stands or, where another reaches so far, right after that one. */
    private fun joined(row: Rendered, chords: Rendered): Rendered {
        val isInColumns = isCharacterColumns(row) && isCharacterColumns(chords)
        val step = if (isInColumns) 1.0 else TOLERANCE
        val typed = tokens(chords.text)
        val (before, behind) = tokens(row.text).partition { row.positions[it.index] <= chords.positions[typed.first().index] }
        val kept = if (behind.isEmpty()) row.text.length else before.lastOrNull()?.end ?: 0
        val text = StringBuilder(row.text.substring(0, kept))
        val positions = row.positions.take(kept).toMutableList()
        for ((line, word) in (behind.map { row to it } + typed.map { chords to it }).sortedBy { (line, word) -> line.positions[word.index] }) {
            val place = line.positions[word.index]
            val last = positions.lastOrNull()
            val moved = if (last == null) 0.0 else maxOf(0.0, last + 2 * step - place)
            if (last != null) repeat(if (isInColumns) (place + moved - last).roundToInt() - 1 else 1) { text.append(' '); positions += last + (it + 1) * step }
            word.text.forEachIndexed { index, char -> text.append(char); positions += line.positions[word.index + index] + moved }
        }
        return row.copy(text = text.toString(), positions = positions.toDoubleArray(), source = row.source.copy(spans = row.source.spans + chords.source.spans))
    }

    private fun parts(line: Rendered, tail: Tail): List<Rendered> {
        val (words, chords) = line.source.spans.flatMap { cut(it, tail.x) }.partition { it.start < tail.x - TOLERANCE }
        return listOf(
            line.slice(tail.start).copy(source = line.source.copy(spans = chords), isBehindWords = true),
            line.slice(0, tail.wordsEnd).copy(source = line.source.copy(spans = words.dropLastWhile { it.text.isBlank() })),
        )
    }

    private fun isWrittenIn(lines: List<Rendered>, tails: List<Tail?>, fewest: Int): Boolean {
        val behind = lines.indices.count { tails[it]?.isApart == true && lines.getOrNull(it - 1)?.row == null }
        // A list of songs with their keys has one chord behind each and none anywhere else.
        val isPlayed = fewest == 1 || lines.indices.any { index -> ChordSheetSpellings.isRowOfSeveral(lines[index].text.substring(tails[index]?.start ?: 0)) }
        return isPlayed && behind >= fewest && behind > lines.indices.count { tails[it] == null && isOverWords(lines, it) }
    }

    private fun isOverWords(lines: List<Rendered>, index: Int): Boolean {
        val words = lines.getOrNull(index + 1) ?: return false
        return LineFeatures.isSung(words.text) && lines[index].row != null && words.row == null
    }

    /** Where the chords behind the words of [line] start: at the leftmost wide gap only chords follow, else at the first of the chords ending it. */
    fun tail(line: Rendered): Tail? {
        // Brackets hold chords where they are played, those ending the line too. A right-to-left line ends at its left.
        if (ChordSheetInlineBrackets.holdsChord(line.text) || writingDirectionOf(line.text) == WritingDirection.RIGHT_TO_LEFT) return null
        if (!ChordSheetLooseRows.isReadable(line) || !LineFeatures.isSung(line.text) || line.metadata != null) return null
        val words = tokens(line.text)
        var narrow: Tail? = null
        for (index in maxOf(1, words.size - MOST_WORDS) until words.size) {
            val start = words[index].index
            val wordsEnd = words[index - 1].end
            // Every letter of the words takes this much of the line, the spaces between them included.
            val advance = (line.positions[wordsEnd - 1] - line.positions[words[0].index]) / maxOf(1, wordsEnd - 1 - words[0].index)
            val isApart = line.positions[start] - line.positions[wordsEnd - 1] >= advance * WIDE_GAP
            if (!isApart && narrow != null) continue
            if (!isRow(line.text.substring(start))) continue
            val head = line.text.substring(0, wordsEnd)
            // A row of chords, and one behind its section's name, is no line of words.
            if (!LineFeatures.isSung(head) || ChordSheetHeadings.parse(head) != null || ChordSheetSpellings.isRow(head) || isRowOfNames(head)) return null
            val tail = Tail(wordsEnd, start, line.positions[start], isApart)
            if (isApart) return tail
            narrow = tail
        }
        return narrow
    }

    /** Whether [text] is a row of chords, which one small syllable over and over (`la la la`) is not. */
    private fun isRow(text: String): Boolean = ChordSheetSpellings.isRow(text) &&
        tokens(text).let { words -> words.size < 2 || words.any { it.text.first().isUpperCase() } || words.distinctBy { it.text }.size > 1 }

    /** [span] in two at [x], where it holds text on both sides, as a line of plain text is one span. */
    private fun cut(span: ChordSheet.Span, x: Double): List<ChordSheet.Span> {
        if (span.start >= x - TOLERANCE || span.end <= x + TOLERANCE) return listOf(span)
        val columns = ChordSheetColumns.offsetsOf(span.text)
        val width = (span.end - span.start) / columns.last().coerceAtLeast(1)
        val at = columns.indexOfFirst { span.start + it * width >= x - TOLERANCE }.takeIf { it in 1..span.text.lastIndex } ?: return listOf(span)
        val words = span.text.substring(0, at).trimEnd()
        return listOf(
            span.copy(text = words, end = span.start + columns[words.length] * width),
            span.copy(text = span.text.substring(at), start = span.start + columns[at] * width),
        )
    }

    /** How many lines of a song say how it is written. */
    private const val FEWEST_LINES = 3

    /** A book written so has chords behind one line of words in this many at least. */
    private const val MOST_LINES_PER_TAIL = 10

    /** How many words from its end a line is looked through for its chords. */
    private const val MOST_WORDS = 24

    /** How many letters' widths from a word's last letter the chords behind it start at least; the next word starts at two. */
    private const val WIDE_GAP = 3

    private const val TOLERANCE = 0.01

    private const val LATIN_NAME = "(?:sol|do|re|mi|fa|la|si)[#b]?(?:maj|m|dim|sus|add|aug)?[0-9]*[+-]?"

    /** A Latin name, or several run together. */
    private val latinNames = Regex("(?:$LATIN_NAME)+", RegexOption.IGNORE_CASE)
    private val letterNames = Regex("(?:[A-Ha-h][#b]?[m7]?){1,2}")
    private val lettersRunTogether = Regex("[A-Ha-h][#b]?[m7]?[A-H][#b]?[m7]?")
    private val namesRunTogether = Regex("(?:$LATIN_NAME){2,}", RegexOption.IGNORE_CASE)
}
