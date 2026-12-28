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
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ANNOTATION_MARKER
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.chordpro.text.replaceInOnePass

/** What the converter takes for a chord, and which rows of a sheet are rows of chords. */
internal object ChordSheetChordWords {
    /** The words of [text], each where it stands. The pattern matters to bar lines alone, and is too slow for every line of a book. */
    internal fun tokens(text: String): List<Token> = if ('|' in text) token.findAllInOnePass(text).map { Token(it.value, it.range.first) }.toList() else buildList {
        var start = -1
        for (index in 0..text.length) {
            val isInWord = index < text.length && text[index] !in SPACES
            if (isInWord) {
                if (start < 0) start = index
            } else if (start >= 0) {
                add(Token(text.substring(start, index), start))
                start = -1
            }
        }
    }

    /**
     * The words of a row that may be one of chords, a chord held with a run of dashes (`Dm7-----`, `Am----Am7`) read as
     * the chords it holds, each where it stands: the dashes draw how long it rings, and no chord name holds two in a row.
     * Two chords joined by one dash (`Em-G`), half a bar each, are read the same way, but only where every piece is a
     * chord: a word such as `D-Day`, or a chord name that spells a flat fifth with one (`Cm7-5`), stays whole. A row
     * padded with runs of dots instead of spaces (`B....A.....C#m`), as a poster lines chords up in a proportional font
     * that collapses spaces, is read the same way, each chord where it stands; a single dot (`Am.`) is no run.
     */
    internal fun rowTokens(text: String): List<Token> = unpunctuated(tokens(text).flatMap(::dotted).flatMap { word ->
        if ('-' !in word.text || rowChord(word.text)) return@flatMap listOf(word)
        val pieces = if ("--" in word.text) held.findAllInOnePass(word.text).map { Token(it.value.trimEnd('-'), word.index + it.range.first) }.toList() else listOf(word)
        val chords = pieces.flatMap(::joinedChords)
        if (chords.isNotEmpty() && chords.all { rowChord(it.text) }) chords else listOf(word)
    })

    /**
     * [words] without the comma or slash after a chord and the dash before one (`Emi, B`, `C/ G`, `C -G`), where every word
     * is then a chord or stands among them; [words] themselves where one is not. A dash after a chord is its minor, and a
     * slash with no other set apart in the row may lead to its bass (`Fmaj/ A`). Notes named in Latin are sung with commas (`La, La`).
     */
    private fun unpunctuated(words: List<Token>): List<Token> {
        if (words.size < 2 || words.none { it.text.last() in ",/" || it.text.first() == '-' }) return words
        val areSlashesBars = words.any { it.text == "/" }
        val bare = words.map { word ->
            if (furniture(word.text) || rowChord(word.text)) return@map word
            val start = if (word.text.first() == '-') 1 else 0
            val name = word.text.drop(start).removeSuffix(",").let { if (areSlashesBars) it.removeSuffix("/") else it }
            if (rowChord(name) && (!word.text.endsWith(',') || name.first().isUpperCase() && !isBareLatinNote(name))) Token(name, word.index + start, word.end) else word
        }
        return if (bare.all { rowChord(it.text) || furniture(it.text) }) bare else words
    }

    /** The chords [word] holds between runs of dots, each where it stands; [word] itself where any piece is no chord. */
    private fun dotted(word: Token): List<Token> {
        if (".." !in word.text || rowChord(word.text)) return listOf(word)
        val pieces = dots.findAllInOnePass(word.text).map { Token(it.value.trimEnd('.'), word.index + it.range.first) }.toList()
        return if (pieces.isNotEmpty() && pieces.all { rowChord(it.text) }) pieces else listOf(word)
    }

    /** The chords [piece] joins with single dashes, each where it stands; [piece] itself where it is no such pair. */
    private fun joinedChords(piece: Token): List<Token> {
        if (rowChord(piece.text) || '-' !in piece.text || piece.text.split('-').any(String::isEmpty)) return listOf(piece)
        return joined.findAllInOnePass(piece.text).map { Token(it.value, piece.index + it.range.first) }.toList()
    }

    private val held = Regex("[^-]+(?:-(?!-)[^-]*)*")
    private val joined = Regex("[^-]+")
    private val dots = Regex("[^.]+(?:\\.(?!\\.)[^.]*)*")

    /**
     * [value] with the typed signs for a sharp and a flat, one of a wide keyboard (`F\uff03`) included. A sharp in front of its letter (`#Fm`), where an editor laying
     * out text from the right shows one typed after it, is put back behind it; in front of a letter that has a sign of its
     * own (`#F#`) it belongs to no note and is dropped.
     */
    internal fun ascii(value: String): String {
        val name = value.replace('\u266f', '#').replace('\uff03', '#').replace('\u266d', 'b')
        if (name.length < 2 || name[0] != '#' || name[1] !in 'A'..'G') return name
        val rest = name.substring(2)
        return if (rest.startsWith('#') || rest.startsWith('b')) name.substring(1) else "${name[1]}#$rest"
    }

    /**
     * [value] with the signs a printed songbook writes a chord name with as the notation has them: a sign after its number
     * and a slash between two inside parentheses (`Bm7(5-)`, `A7(4/9)`), a `7+` there for a major seventh, and the
     * ordinal sign and the capital a keyboard has for the diminished ones (`C\u00ba`, `A\u00d8`).
     */
    internal fun chordName(value: String): String {
        val name = ascii(value).replace('\u00ba', '\u00b0').replace('\u00d8', '\u00f8')
        return if ('(' !in name || name.length > LONGEST_NAME) name else group.replaceInOnePass(name) { match ->
            match.groupValues[1].split(',', '/').joinToString(separator = ",", prefix = "(", postfix = ")") { written ->
                val item = written.trim()
                when {
                    item == "7+" -> "maj7"
                    item.last() in "-b" -> "b" + item.dropLast(1)
                    item.last() in "+#" -> "#" + item.dropLast(1)
                    else -> item
                }
            }
        }
    }

    /** No name is longer, and the pattern below would nest as deep as a hostile one is long. */
    private const val LONGEST_NAME = 40

    /** What a chord name holds in parentheses: numbers with a sign or a word on either side. */
    private val group = Regex("\\(((?:[0-9]+[-+#b]|(?:[-+#b]|add|maj|sus)?[0-9]+)(?:[,/] ?(?:[0-9]+[-+#b]|(?:[-+#b]|add|maj|sus)?[0-9]+))*)\\)")

    /** Whether [value] is a chord's name, which always holds a letter: a flat sign alone (`\u266d7`) is a step of a scale, no B. */
    internal fun chord(value: String): Boolean {
        val written = value.removeSurrounding("(", ")")
        if (written.startsWith('\u266d')) return false
        val name = chordName(written)
        return isChordOrLatinName(name) ||
            name.firstOrNull() in 'a'..'h' && ChordProChordNames.isChordName(name.replaceFirstChar { it.uppercase() })
    }

    /**
     * Whether [name] is a chord in the standard notation or in the Latin one, which a Spanish, French or Italian sheet
     * is written in; the import brings it into the standard notation afterwards, with the rest of the song.
     */
    internal fun isChordOrLatinName(name: String) = ChordProChordNames.isChordName(name) || ChordProChordNames.latinExpanded(name) != null
    internal fun isBareLatinNote(value: String) = ascii(value).removeSurrounding("(", ")").let { ChordProChordNames.latinNoteLength(it) == it.length }
    internal fun isLatinChordBeyondNote(value: String) = chordName(value).removeSurrounding("(", ")").let { ChordProChordNames.latinExpanded(it) != null && !isBareLatinNote(it) }
    internal fun isPositioned(row: List<Token>) = row.zipWithNext().any { (a, b) -> b.index - a.end >= 2 }
    internal fun furniture(value: String) = value in rowMarks || value in noChord || value.isNotEmpty() && value.all { it == '/' } || ChordProRowMarks.isRepeatCount(value)

    /**
     * A backslash a sheet ends a chord row with, or sets among its chords, to mark a strum or a chord let ring (`F  \`).
     * It is no chord and no beat, so the row is chords all the same and the mark is left out of it, every chord keeping
     * its column.
     */
    private const val STRUM_MARK = "\\"

    /**
     * The row [line] is, which it keeps ([Rendered.row]). A sheet that prints a song's annotations (`[*twice]`) in
     * italics among a row's chords makes a run of italic words there a note wherever it stands, in parentheses or not; a
     * chord name or a bar line in italics is no note, nor is any word of a row set in italics throughout. Where the only chord is in italics too the words are sung, and it is
     * a small one of them; behind a section's label they stay apart from it either way.
     */
    internal fun chordRow(line: Rendered): ChordRow? {
        val isItalic = italicWordsOf(line)
        val hasUpright = line.source.spans.any { !it.isItalic && it.text.isNotBlank() }
        val hasNotes = hasUpright && (line.isFromLabel || !isChordInItalics(line))
        fun isRemark(word: Token) = line.remarks.isNotEmpty() && line.positions[word.index].let { x -> line.remarks.any { x in it } }
        val isNote = { word: Token -> !rowChord(word.text) && !furniture(word.text) && (hasNotes && isItalic(word) || isRemark(word)) }
        return chordRow(line.text, isNote.takeIf { hasNotes || line.remarks.isNotEmpty() })
    }

    /** Whether the only chord of [line] is in italics, where the words beside it are sung if they are too, and it is one of them. */
    internal fun isChordInItalics(line: Rendered): Boolean {
        if (line.source.spans.none { it.isItalic }) return false
        val chords = rowTokens(line.text).filter { rowChord(it.text) }
        return chords.distinctBy { it.text }.size == 1 && chords.all(italicWordsOf(line))
    }

    private fun italicWordsOf(line: Rendered): (Token) -> Boolean {
        val italics = italics(line)
        return { word ->
            word.text.indices.all { offset ->
                val x = line.positions.getOrNull(word.index + offset)
                x != null && italics.binarySearch { if (x < it.start) 1 else if (x >= it.endExclusive) -1 else 0 } >= 0
            }
        }
    }

    /** Where [line] is set in italics, from the left, no two stretches overlapping, for a long row to be searched by its letters. */
    private fun italics(line: Rendered): List<OpenEndRange<Double>> {
        val stretches = mutableListOf<OpenEndRange<Double>>()
        line.source.spans.filter { it.isItalic && it.start < it.end }.sortedBy { it.start }.forEach { span ->
            val last = stretches.lastOrNull()
            if (last == null || span.start > last.endExclusive) stretches += span.start..<span.end
            else if (span.end > last.endExclusive) stretches[stretches.lastIndex] = last.start..<span.end
        }
        return stretches
    }

    /**
     * The row [text] is. A remark in parentheses is a few words with no chord among them (`(let ring)`), since a line sung
     * after one letter reads alike; beside two chords or more it may be a sentence that names some (`(hit the E on the D
     * string)`).
     */
    internal fun chordRow(text: String, isNote: ((Token) -> Boolean)? = null): ChordRow? {
        val words = rowTokens(text)
        return chordRow(text, words, isNote, longest = 4) { inner -> inner.none { rowChord(it.text) } && !isChords(inner) }
            ?: if (')' !in text) null else chordRow(text, words, isNote, LONGEST_REMARK) { inner -> !isChords(inner) }
                ?.takeIf { row -> row.tokens.count { rowChord(it.text) } > 1 }
    }

    /** Whether [words], in parentheses, are a part of their row rather than a remark (`(C    G)`). */
    private fun isChords(words: List<Token>): Boolean {
        val bare = words.map { it.text.trim('(', ')') }
        return bare.any(::rowChord) && bare.all { it.isEmpty() || rowChord(it) || furniture(it) }
    }

    /** The words from [index] to the parenthesis closed before [limit] without the pair, where they are chords of the row; null otherwise. */
    private fun chordsInParentheses(words: List<Token>, index: Int, limit: Int): List<Token>? {
        val end = (index until limit).firstOrNull { words[it].text.endsWith(')') } ?: return null
        val group = words.subList(index, end + 1)
        if (!isChords(group)) return null
        return group.map { word ->
            val opening = word.text.length - word.text.trimStart('(').length
            word.text.trim('(', ')').let { if (it.isEmpty()) word else Token(it, word.index + opening) }
        }
    }

    private fun chordRow(text: String, words: List<Token>, isNote: ((Token) -> Boolean)?, longest: Int, isRemark: (List<Token>) -> Boolean): ChordRow? {
        val start = words.indexOfLast { it.text.startsWith('(') }.takeIf { start ->
            start > 0 && words.size - start <= longest && words.last().text.endsWith(')') && isRemark(words.drop(start)) && (longest > 4 || words.drop(start).none { furniture(it.text) }) &&
                // Past a parenthesis closed on the way the row goes on where a chord stands (`(4x) D G(4x)`).
                words.drop(start).dropWhile { !it.text.endsWith(')') }.drop(1).none { rowChord(it.text) }
        } ?: endNote(words) ?: words.size
        val row = mutableListOf<Token>()
        val notes = mutableListOf<Token>()
        var index = 0
        while (index < start) {
            val word = words[index]
            if (word.text == STRUM_MARK) { index++; continue }
            val end = if (isNote?.invoke(word) == true) {
                (index until start).takeWhile { isNote(words[it]) }.last()
            } else if (word.text.startsWith('(') && !rowChord(word.text)) {
                (index until minOf(start, index + longest)).firstOrNull { words[it].text.endsWith(')') }
                    ?.takeIf { end -> isRemark(words.subList(index, end + 1)) }
                    // A repeat count ending the row whose parenthesis was never closed, `Am F C (x2`, is the same note.
                    ?: index.takeIf { it == start - 1 && ChordProRowMarks.isRepeatCount(word.text) }
            } else null
            if (end == null) {
                val group = if (word.text.startsWith('(') && !rowChord(word.text)) chordsInParentheses(words, index, minOf(start, index + longest)) else null
                row += group ?: listOf(word)
                index += group?.size ?: 1
                continue
            }
            notes += Token(text.substring(word.index, words[end].index + words[end].text.length), word.index)
            index = end + 1
        }
        if (row.none { rowChord(it.text) } || !row.all { rowChord(it.text) || furniture(it.text) }) return null
        return ChordRow(row, text.substring(words.getOrNull(start)?.index ?: text.length).trim().ifEmpty { null }, notes)
    }

    /**
     * Where the note ending a row of [words] starts, one that never sits among its chords: something in brackets, a repeat
     * count (`Am7 D7 G7 C [2x]`, `C G x 3`, `C G x [2]`, or digits of a script chords are not written in), or a
     * footnote's stars; null for none.
     */
    private fun endNote(words: List<Token>): Int? {
        val last = words.lastIndex.takeIf { it > 0 } ?: return null
        val text = words[last].text
        val isBracketed = text.length > 2 && text.startsWith('[') && text.endsWith(']') && !rowChord(text) && !furniture(text)
        val isCount = text.removeSurrounding("[", "]").let { it.isNotEmpty() && it.all(Char::isDigit) }
        return when {
            isCount && last > 1 && words[last - 1].text.lowercase() in timesSigns -> last - 1
            isBracketed || text.all { it == '*' } || isCount && text.none { it in '0'..'9' } -> last
            else -> null
        }
    }

    /** The most words of a remark in parentheses among a row's chords. */
    internal const val LONGEST_REMARK = 12
    private val timesSigns = setOf("x", "\u00d7")

    /** A note printed among a row's chords, written as the annotation ChordPro sets over a lyric the way it sets a chord. */
    internal fun note(value: String) = "[$ANNOTATION_MARKER${noteText(value)}]"

    /** What a note in brackets says, without the pair round the whole of it; two stuck together (`(slow)(x2)`) are one. */
    internal fun noteText(value: String): String {
        val text = value.trim().replace(")(", ", ").replace('[', '(').replace(']', ')')
        var depth = 0
        val closing = text.indices.firstOrNull { index ->
            if (text[index] == '(') depth++ else if (text[index] == ')') depth--
            depth == 0
        }
        return if (text.startsWith('(') && (closing == null || closing == text.lastIndex)) text.removePrefix("(").removeSuffix(")").trim() else text
    }

    /** A chord of a chord row, where a star marks the one a footnote under the song explains (`C*`). */
    internal fun rowChord(value: String) = chord(value.removeSuffix("*").removeSuffix("*"))
    internal fun rowChordName(value: String) = chordName(value.removeSuffix("*").removeSuffix("*").removeSurrounding("(", ")"))

    /** Whether the [row] of a line, null where it is none, holds two chords or more. */
    internal fun isRowOfSeveral(row: List<Token>?) = row.orEmpty().count { rowChord(it.text) } > 1

    internal fun isBareLetter(value: String) = value.length == 1 && value[0] in 'A'..'G'

    /** Text laid out in characters, whose columns are where its chords stand; a measured row's spacing says nothing. */
    internal fun isCharacterColumns(line: Rendered) = line.source.spans.all { it.isMonospace }

    /**
     * Whether [char], stuck to a chord, is plain punctuation, a line drawn beside it, or a mark nobody sees, and no part of a
     * name, a bar, or a sentence. Any other sign may say which chord it is (`F\u266e`), as may punctuation in a form of its
     * own (a wide minus), and is never dropped.
     */
    internal fun isSign(char: Char) = char in PLAIN_SIGNS || char in '\u2500'..'\u257f' || char.category in punctuation && char !in "#-*/%:!?\u00a1\u00bf" && char < '\ufe10'
    private const val PLAIN_SIGNS = "=~<>`\u00b4\u2190\u2192"
    private val punctuation = setOf(CharCategory.CONNECTOR_PUNCTUATION, CharCategory.DASH_PUNCTUATION, CharCategory.OTHER_PUNCTUATION, CharCategory.FORMAT)

    internal val noChord = setOf("N.C.", "NC")
    private val rowMarks = setOf("|", "||", "|:", ":|", "||:", ":||", ":|:", "-", "%", "(", ")", "...", "\u2026", ".", STRUM_MARK)

    /** What parts two words, named, since what `\s` means is not the same on Android: a no-break space stays inside its word. */
    private const val SPACES = " \t\n\u000B\u000C\r"

    /**
     * A word, or a bar line or repeat sign standing for itself even where a chord is glued to it (`||:Am`). A final bar
     * (`|.`) and a volta (`|1`, `:|2>`) are one only where a space or the line's end follows them, which a glued chord or
     * a tab's frets never are.
     */
    private val token = Regex("\\|\\.(?=[$SPACES]|$)|:?\\|\\d+>?(?=[$SPACES]|$)|\\|\\|:?|:\\|:|:\\|\\|?|\\|:?|[^$SPACES|]+")

    internal val parentheses = Regex("\\(([^()]+)\\)")
}
