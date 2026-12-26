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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.furniture
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isRowOfSeveral
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isHeading

/**
 * Chord rows written on the line of their label, `Verse 1: G D Em C`, `[Intro] G D Em C`, or `Solo (Am F E Am)`: the row is
 * the section's progression, so it becomes a line of its own rather than being set by its columns into the lyric under it.
 *
 * A known heading is a label with a colon, in brackets, or straight before two chords or more (`Intro Em D G`), and so is
 * any short name in square brackets that is no chord. A name no list holds (`Most: C, Ami, E`) is one only by its colon
 * and what stands after it: nothing but chords, one of them fuller than a letter (`She said: A B C`).
 */
internal object ChordSheetLabelledRows {

    /** A label, from [start] to [end] of its line, and where the row [after] it starts, which is read without its last character where [isWrapped] is a bracket round both. */
    private class Label(val start: Int, val end: Int, val after: Int, val isKnown: Boolean, val isWrapped: Boolean = false)

    /** [lines], a song's whose names are in its [spelling], with each such row on a line of its own after its label's. */
    fun expanded(lines: List<Rendered>, spelling: ChordSheetSpelling?): List<Rendered> {
        val isSong by lazy { LineKinds.hasStructure(lines, ChordSheetConverter.chordCandidates(lines)) || lines.any(ChordSheetConverter::showsInlineChords) }
        val hasRows by lazy { lines.any { isRowOfSeveral(it.row?.tokens) } }
        return lines.flatMapIndexed { index, line ->
            val label = labelOf(line, isOverStaff = { isOverStaff(lines, index) }) ?: return@flatMapIndexed listOf(line)
            val end = if (label.isWrapped) line.text.trimEnd().length - 1 else line.text.length
            // Over a staff, or words set in as far as the row, chords are read by their columns, so the row keeps the label's room before it.
            val isOverWords = isOverWordsSetIn(lines, index, label)
            val start = if (isOverWords || isOverStaff(lines, index)) 0 else label.after
            val rest = line.copy(text = " ".repeat(label.after - start) + line.text.substring(label.after, end), positions = line.positions.copyOfRange(start, end), isFromLabel = !isOverWords, bidi = null)
            if (label.isKnown) {
                val row = rowOf(rest, spelling, isReadLoosely = line.bidi == null && !isInBracket(line, label)) ?: return@flatMapIndexed listOf(line)
                return@flatMapIndexed listOf(line.slice(label.start, label.end), row)
            }
            val name = named(line, label)
            val isListed = ChordSheetChordList.isLabel(line.text.substring(0, label.end)) && hasRows
            val row = if (isListed || !isSong) null else rowOf(rest, spelling, isReadLoosely = true)?.takeIf { isSurelyRow(it, rest) }
            if (row == null) listOf(line) else listOf(name, row)
        }
    }

    /** Whether the bracket the [label] opens with closes only behind the row, whose words may be a singer's name (`[Chorus: A & B]`). */
    private fun isInBracket(line: Rendered, label: Label) =
        line.text.substring(label.start, label.end).let { text -> text.trimStart().firstOrNull()?.let { it in "[(" } == true && text.none { it in "])" } }

    private fun labelOf(line: Rendered, isOverStaff: () -> Boolean): Label? {
        val text = line.text
        val colon = text.indexOf(':')
        val bracket = text.indexOf(']').takeIf { text.trimStart().startsWith('[') && text.getOrNull(it + 1) == ' ' } ?: -1
        val group = text.indexOf(')').takeIf { text.trimStart().startsWith('(') } ?: -1
        val start = line.indent
        // The colon is passed with the label, since a word that is also sung, "Hook: C G", is a heading by it.
        return when {
            colon > 0 && '|' !in text.substring(0, colon) && isHeading(text.substring(0, colon + 1)) -> Label(0, colon, colon + 1, isKnown = true)
            group > 0 && isHeading(text.substring(0, group + 1)) -> Label(0, group + 1, group + 1, isKnown = true)
            bracket > 0 && text.substring(0, bracket).any(Char::isLetterOrDigit) && LineKinds.isBracketedHeading(text.substring(0, bracket + 1)) -> Label(0, bracket + 1, bracket + 1, isKnown = true)
            // The label and its row in one pair of brackets, `(bridge: B A E)`.
            group == text.trimEnd().length - 1 && colon in start + 2..<group ->
                Label(start + 1, colon, colon + 1, isKnown = isHeading(text.substring(start + 1, colon + 1)), isWrapped = true).takeIf { it.isKnown || isName(line, it) }
            else -> bareLabelEnd(text)?.takeUnless { isOverStaff() }?.let { end -> Label(0, end, end, isKnown = true) }
                ?: if (colon > start) Label(start, colon, colon + 1, isKnown = false).takeIf { isName(line, it) } else null
        }
    }

    /** Whether a [label] no list holds may name the row after it, rather than a field of the song (`Tuning: E A D G B E`) or a chord. */
    private fun isName(line: Rendered, label: Label): Boolean {
        val text = line.text
        return !line.isDetail && line.bidi == null && "--" !in text && isNameOfWords(text.substring(label.start, label.end)) &&
            LineKinds.isBracketedHeading("[${text.substring(label.start, label.end)}]") &&
            line.metadata == null && ChordSheetMetadata.labelledRow(text, isHeader = true) == null && !ChordSheetSiteDetails.isTuningOrTranscriber(text)
    }

    /** Whether [name] says which verse or chorus it is for (`Chords for verse 1 and 2`) in a word that is not sung. */
    private fun namesSection(name: String) = tokens(name).any { word ->
        word.text.lowercase().let { it !in ChordSheetHeadingWords.sung && ChordSheetHeadingWords.types[it] in sungSections }
    }

    /** Whether [name] holds a few words or a section's, no bracket, and no chord by more than a letter: a row's remark (`G/D D (to v: Em D)`) is no name. */
    private fun isNameOfWords(name: String) = name.any(Char::isLetter) && name.none { it in "()" } && (tokens(name).size <= MAX_LABEL_WORDS || namesSection(name)) &&
        tokens(name).none { rowChord(it.text) && !ChordSheetLoneChords.isFormMark(it.text) && !isBareLatinNote(it.text) }

    /** The [label] no list holds as the line in square brackets that is a heading whatever it names ([LineKinds.isBracketedHeading]). */
    private fun named(line: Rendered, label: Label): Rendered {
        val name = line.slice(label.start, label.end)
        return name.copy(text = "[${name.text}]", positions = doubleArrayOf(name.positions.first()) + name.positions + name.positions.last())
    }

    /**
     * [rest], what stands after a label, as a row of chords written plainly, or null where it is none; a row in brackets
     * (`( Gm D# D Gm )`, `[Em][C]`) and one that is signs apart from its chords are read too where [isReadLoosely].
     */
    private fun rowOf(rest: Rendered, spelling: ChordSheetSpelling?, isReadLoosely: Boolean): Rendered? {
        val lead = rest.text.indexOfFirst { it !in LEADING_SIGNS }
        if (lead < 0) return null
        val row = rest.copy(text = " ".repeat(lead) + rest.text.substring(lead))
        val plain = row.takeIf { it.row != null }
        if (plain != null && spelling == null || !isReadLoosely) return plain
        val read = ChordSheetLooseRows.read(row.text, spelling = spelling)
            ?: ChordSheetLooseRows.read(row.text.replace('[', ' ').replace(']', ' '), spelling = spelling)
        val written = read?.words?.filter { rowChord(it.text) }.orEmpty().map { row.text.substring(it.index, it.end) }
        // One syllable sung over and over behind a chorus's label (`Refr.: la la la`) is no row.
        val isSung = written.all { it.first().isLowerCase() && isBareLatinNote(it.replaceFirstChar(Char::uppercaseChar)) } && written.distinct().size < 2
        return read?.takeUnless { it.chords == 0 || isSung }?.let { row.rewritten(it.words) }?.takeIf { it.row != null } ?: plain
    }

    /** Whether [row] is one by its names alone: two or more with one saying more than a note, and one a capital where it was read from ([rest]), but no singer's range. */
    private fun isSurelyRow(row: Rendered, rest: Rendered): Boolean {
        val names = tokens(row.text).map { it.text }.filter(::rowChord)
        val hasFullerName = names.any { !ChordSheetLoneChords.isFormMark(it) && !isBareLatinNote(it) }
        return names.size > 1 && hasFullerName && !pitchRange.matches(rest.text.trim()) && tokens(rest.text).any { word -> word.text.firstOrNull(Char::isLetter)?.isUpperCase() == true }
    }

    /** Whether the next line written under [index] is a tab's string. */
    private fun isOverStaff(lines: List<Rendered>, index: Int) = (index + 1..lines.lastIndex).firstOrNull { lines[it].text.isNotBlank() }?.let { "--" in lines[it].text } == true

    /**
     * Whether the line right under the row at [index] is words sung to it: they start under its first chord, clear of its
     * [label], and go on under every other one but the last. A remark on how the row is played is shorter, stands anywhere, or
     * names chords itself.
     */
    private fun isOverWordsSetIn(lines: List<Rendered>, index: Int, label: Label): Boolean {
        val under = lines.getOrNull(index + 1)?.takeIf { LineFeatures.isSung(it.text) && it.bidi == null && it.row == null && it.heading == null && !isRowOfSeveral(tokens(it.text)) } ?: return false
        val line = lines[index]
        val chords = tokens(line.text.substring(label.after)).filter { rowChord(it.text) }.map { line.positions[label.after + it.index] }
        return chords.size > 1 && under.left >= line.positions[label.after] && under.left < chords[1] && under.positions.last() > chords[chords.lastIndex - 1]
    }

    /**
     * Where a heading written straight before a row of two chords or more, in brackets or not, ends on its line, or null where
     * there is none; a row over a staff names its bars. A word that is also sung is one where a gap sets the row apart from it.
     */
    private fun bareLabelEnd(text: String): Int? {
        val words = tokens(text)
        fun opensRow(word: Token) = word.text in OPENING || word.text.first() in OPENING && rowChord(word.text.drop(1))
        val first = words.drop(1).take(MAX_LABEL_WORDS).firstOrNull { rowChord(it.text) || furniture(it.text) || opensRow(it) }?.takeIf { rowChord(it.text) || opensRow(it) } ?: return null
        val rest = text.substring(first.index)
        val row = chordRow(rest)?.tokens ?: if (opensRow(first)) ChordSheetLooseRows.read(rest, spelling = null)?.words else null
        if (!isRowOfSeveral(row)) return null
        return first.index.takeIf { text.substring(0, it).let { label -> isHeading(label) || label.endsWith("  ") && ChordSheetHeadings.parse(label) != null } }
    }

    /** The two notes a song is sung between, with their octaves (`A2 - C6`), of which the higher ones are chords' names too. */
    private val pitchRange = Regex("[A-H][#b\u266f\u266d]?[0-9]\\s*[-\u2013\u2014]\\s*[A-H][#b\u266f\u266d]?[0-9]")

    private const val OPENING = "(["
    private val sungSections = setOf("verse", "chorus")

    /** What may stand between a label and its row (`Intro:- F  Em`). */
    private const val LEADING_SIGNS = " .:-\u2013\u2014"

    /** The most words of a heading written straight before its chords, and of a name no list holds: a longer one that names no section is a sung line that ends in a colon. */
    private const val MAX_LABEL_WORDS = 3
}
