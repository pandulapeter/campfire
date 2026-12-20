/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.tabs.ChordProStaffNames

/** The words of a line, the cells of a grid line and the staff of a tab, see [words]. */
public object ChordProTokens {

    private const val PLAIN_BAR = "|"
    private val barLines = setOf(PLAIN_BAR, "||", "|.", "|:", ":|", ":|:")
    private val voltaRegex = Regex(":?\\|\\d+>?")

    internal const val GRID_CELL_CHORD_SEPARATOR = "~"

    private const val STAFF_DASH = '-'
    private const val MINIMUM_STAFF_DASH_COUNT = 3

    /** One word of a line and the range it covers, see [words]. */
    internal data class Word(val range: IntRange, val value: String)

    /**
     * The words of [line]: every run of characters no whitespace separates, each with the range it sits in, so that
     * a caller rewriting one of them can put the answer back in the same columns.
     *
     * Scanned by hand rather than with a `\\S+` regex. `\\s` is the six ASCII spaces to the JVM's and to
     * Kotlin/Native's regex engines and every Unicode space to a browser's, so the same line would be read one way
     * on a phone and another on the web; and a chart pasted from a web page is full of non-breaking spaces, which
     * the ASCII answer glues onto the chord beside them. [Char.isWhitespace] is the same answer on every platform,
     * and the one `trim` and [isStaffLine] already give this module.
     */
    internal fun words(line: String): List<Word> {
        val words = mutableListOf<Word>()
        var index = 0
        while (index < line.length) {
            while (index < line.length && line[index].isWhitespace()) index++
            if (index == line.length) break
            val start = index
            while (index < line.length && !line[index].isWhitespace()) index++
            words += Word(range = start until index, value = line.substring(start, index))
        }
        return words
    }

    /**
     * Splits a grid line into tokens. ChordPro puts whatever comes before the first bar line in the left margin and
     * whatever follows the last one in the right margin, so on a line that has a bar both are text: a margin label
     * such as `A` or `Coda` names a part of the song, and taking it for a chord would transpose it. A `/` marks where a
     * chord is played and is not one either.
     *
     * A row may also leave out its outer bar lines (`G | D | Em | C`), and then its first and last cells stand where
     * the margins would. A right margin made only of cells ([isMarginCell]: chords, beats, and repeats) is read as
     * cells, since a note there (`x2`, `(twice)`) is never a chord name. A left margin is read as cells only when it is
     * made of them, the line's first bar line is a plain `|`, and the right margin holds no label either: a part name
     * is written before a `||` or a `|:` (`A || G7 . |`), and a line with a label on its right has its margins in use.
     * Where the grid's shape ([margins], [GridShapes]) gives a side a margin, that side is in use whatever it holds: in
     * `{start_of_grid shape="1+4x2+4"}`, the `A` of `A | C . | G . |` is a label.
     *
     * A row opened by a `|S` is a strum pattern ([GridStrums]).
     */
    internal fun parseGridTokens(trimmedLine: String, margins: GridShapes.Margins? = null): List<GridToken> {
        val words = words(trimmedLine).map { it.value }
        if (words.firstOrNull()?.let(GridStrums::opensRow) == true) return GridStrums.parseRow(words)
        val firstBarIndex = words.indexOfFirst { isBar(it) }
        val lastBarIndex = words.indexOfLast { isBar(it) }
        val isRightMarginCells = firstBarIndex >= 0 && (margins?.right ?: 0) == 0 && words.drop(lastBarIndex + 1).all(::isMarginCell)
        val isLeftMarginCells = isRightMarginCells && (margins?.left ?: 0) == 0 && words[firstBarIndex] == PLAIN_BAR &&
            words.take(firstBarIndex).all(::isMarginCell)
        return words.mapIndexed { index, word ->
            when {
                index < firstBarIndex && !isLeftMarginCells -> GridToken.Text(word)
                firstBarIndex >= 0 && index > lastBarIndex && !isRightMarginCells -> GridToken.Text(word)
                isBar(word) -> GridToken.Bar(word)
                word == "." -> GridToken.Beat
                word == "%" || word == "%%" -> GridToken.Repeat(word)
                word == "/" -> GridToken.Text(word)
                else -> GridToken.Chord(word)
            }
        }
    }

    /** Whether [word], standing where a margin would, is a cell of the row instead: a beat, a repeat, or a cell of chords. */
    internal fun isMarginCell(word: String) =
        word == "." || word == "%" || word == "%%" || cellChords(word).all(ChordProChordNames::isChordName)

    /** The bar lines of a grid, the repeats and the voltas (`|1`, `:|2`, `:|2>`) included. */
    internal fun isBar(word: String) = word in barLines || voltaRegex.matches(word)

    /**
     * The chords of one grid cell: ChordPro writes several chords into a cell by joining them with a `~`, and each
     * of them is a chord of its own to transpose or respell.
     */
    internal fun cellChords(cell: String) = cell.split(GRID_CELL_CHORD_SEPARATOR)

    /**
     * A tablature line: enough dashes to be a staff, and made mostly of the characters a staff is made of. The letters
     * of a technique (`h`, `p`, `x`, …) and the string name in front of the line are the minority that is allowed. It
     * is what tells the staff of a `{start_of_tab}` environment from the chord names above it and the notes around
     * it, for the transposer (which moves frets on the one and chord names on the other) and for the viewer (which
     * cuts a staff at its columns and never a line of prose). A line too short for that, of a tab of a single chord, is
     * one where it opens with its string's name and a bar (`e|-0-|`). Only a line of a tab environment is asked about.
     */
    public fun isStaffLine(line: String): Boolean {
        var dashCount = 0
        var staffCharacterCount = 0
        var otherCharacterCount = 0
        line.forEach { character ->
            when {
                character == STAFF_DASH -> {
                    dashCount++
                    staffCharacterCount++
                }

                character == '|' || character.isDigit() -> staffCharacterCount++
                character.isWhitespace() -> Unit
                else -> otherCharacterCount++
            }
        }
        return if (dashCount >= MINIMUM_STAFF_DASH_COUNT) staffCharacterCount >= otherCharacterCount && !isRhythmRow(line) else isShortStaffLine(line)
    }

    /**
     * A row of chords written with a lone dash for each beat (`D - - - A - - -`, `| Am - - - | G - - - | x2`): chord
     * names, lone dashes, and the bars and other marks of a chord row ([isChordRowMarker]), which counts as many dashes as
     * a staff. It needs two chord names, or one that is more than a
     * bare note, since a staff spaced out by its writer has fretless strings (`B - - - - - - -`) of the same words, a
     * string's name being one bare note opening the line; so a rhythm row of one bare chord (`G - - -`) stays a staff.
     */
    private fun isRhythmRow(line: String): Boolean {
        var chordCount = 0
        var hasChordBeyondNote = false
        var hasLoneDash = false
        words(line).forEach { word ->
            val value = word.value
            when {
                value == STAFF_DASH.toString() -> hasLoneDash = true
                // A fret among a spaced out staff's dashes is a number alone, which a repeat count may also be.
                isChordRowMarker(value) && !value.all(Char::isDigit) -> Unit
                ChordProChordNames.isChordName(value) || ChordProChordNames.latinExpanded(value) != null -> {
                    chordCount++
                    if (!bareNoteRegex.matches(ChordProChordNames.latinExpanded(value) ?: value)) hasChordBeyondNote = true
                }
                else -> return false
            }
        }
        return hasLoneDash && (chordCount >= 2 || hasChordBeyondNote)
    }

    private val bareNoteRegex = Regex("[A-Ha-h][#b♯♭]?")

    /**
     * A word a row of chord names carries besides its chords without becoming prose: a bar, a word of no letter or digit
     * (`%`, `/`, `.`), a repeat count (`x2`, `(4x)`), or `N.C.`.
     */
    internal fun isChordRowMarker(word: String) =
        isBar(word) || word.none(Char::isLetterOrDigit) || repeatCountRegex.matches(word) || noChordRegex.matches(word)

    private val repeatCountRegex = Regex("\\(?[xX×]?\\d+[xX×]?\\)?")

    /**
     * `N.C.`, and the ways it is abbreviated further: the one word a row of chord names carries that names the absence
     * of a chord, so it stands in the row without making it prose.
     */
    private val noChordRegex = Regex("N\\.?C\\.?", RegexOption.IGNORE_CASE)

    /**
     * A row of chords may also open with a letter and hold a bar, but never with its chord glued to one (`G |-| x2`), and
     * never with a fret among dashes after it; nor is a chord's letter any part of a staff.
     */
    private fun isShortStaffLine(line: String): Boolean {
        val prefix = ChordProStaffNames.staffPrefix(line)
        if (prefix.note == null || line[prefix.bodyStart - 1] != '|') return false
        val body = line.substring(prefix.bodyStart).filterNot(Char::isWhitespace)
        val firstWord = line.substring(prefix.bodyStart).takeWhile { !it.isWhitespace() }
        val isNameApart = line[prefix.bodyStart - 2].isWhitespace()
        return firstWord.any { it == STAFF_DASH || it.isFret } && body.none { it in 'A'..'G' } &&
            (!isNameApart || firstWord.any { it.isFret }) &&
            body.count { it == STAFF_DASH || it == '|' || it.isFret } * 2 >= body.length
    }

    private val Char.isFret get() = this in '0'..'9' || this == 'x' || this == 'X'
}
