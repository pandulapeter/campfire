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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives

/**
 * Bracketed chords written on a line of their own over the lyric they belong to, spaced out to stand over its syllables
 * the way a chord sheet is written (`[fa]` indented over the `c` of `No te preocupes mi amor`). ChordPro reads such a line as a row
 * of chords played without words, so the spacing is lost and every chord slides away from its syllable; [merged] sets
 * each chord into the lyric under it instead (`No te preo[fa]cupes mi amor`).
 *
 * A line of chords is taken for one written over a lyric only where its spacing places them: it is indented, or two of
 * its chords stand two spaces apart or more. `[Am] [G]` above a verse is how an instrumental bar is written, and stays.
 * The lyric under it is a line of words with no chord of its own, outside a tab, a grid, and a delegated environment.
 * Either is a line written on one line: a chord set into one half of a line going on in the next would part the two.
 *
 * Columns are the editor field's: a tab is one, a cluster as many as its letters (a mark none, a wide character or an
 * emoji two). A chord is never inserted inside a markup tag, a character reference, or a cluster: between a letter and
 * its marks, inside a conjunct or an emoji ([ChordProLyricColumns]); one before a word goes before the tags that open it.
 */
public object ChordProChordLinesAbove {

    /** Whether [text] holds a line of chords [merged] would set into the lyric under it. */
    public fun hasChordLinesAbove(text: String): Boolean = mergeableLines(ChordProLines.splitLines(text)).isNotEmpty()

    /**
     * [text] with every line of chords placed over a lyric set into that lyric, each chord before the character its name
     * starts over (one whose bracket stands over a word's first letter goes before the word, since a chord is never meant
     * between a word's first two letters), and one past the lyric's end after it, a space apart. The strokes of both stand
     * above the line they are now, those of the chords where their chords went. Null where there is none.
     */
    public fun merged(text: String): String? {
        val lines = ChordProLines.splitLines(text)
        val chordLines = mergeableLines(lines)
        if (chordLines.isEmpty()) return null
        val result = mutableListOf<String>()
        var index = 0
        while (index < lines.size) {
            val lyricLine = chordLines[index]
            if (lyricLine == null) {
                result += lines[index++]
                continue
            }
            val chords = lines[index]
            val merged = mergedLine(chords = chords, lyric = lines[lyricLine])
            for (stroke in LyricMarkLines.startOf(result, result.size) until result.size) result[stroke] = movedStroke(result[stroke], chords, merged)
            result += lines.subList(index + 1, lyricLine)
            result += merged
            index = lyricLine + 1
        }
        return ChordProLines.joinLines(result, text)
    }

    /**
     * The line [stroke] drawn on the row [chords] once that is set into its lyric as [merged]: as many characters after the
     * chord it stands on or after as it was, and no further than the next one or the line's end.
     */
    private fun movedStroke(stroke: String, chords: String, merged: String): String {
        val mark = LyricMarkLines.markOf(stroke)?.takeIf { it.anchor == LyricMark.Anchor.CHARACTER } ?: return stroke
        val line = ChordProParser.parseLyrics(merged)
        val from = listOf(0) + ChordProParser.parseLyrics(chords).chords.map { it.position }
        val to = listOf(0) + line.chords.filterNot { it.isMark }.map { it.position }
        val moved = with(LyricMarkLines) {
            mark.placed { position ->
                val chord = from.indexOfLast { it <= position }
                (to[chord] + position - from[chord]).coerceAtMost(to.getOrNull(chord + 1) ?: line.text.length)
            }
        }
        return if (moved == mark) stroke else LyricMarkDirectives.withPlaces(stroke, moved)
    }

    /** The indexes of the [lines] that are chords written over the lyric on the line after them, past its strokes, each with that lyric's. */
    private fun mergeableLines(lines: List<String>): Map<Int, Int> {
        val isPlain = BooleanArray(lines.size)
        ChordProLineScanner.read(lines).forEach { line ->
            isPlain[line.index] = line.writtenLines.size == 1 && line.directive == null && !line.isSourceComment && !line.isLiteral && line.raw.isNotBlank()
        }
        val chordLines = mutableMapOf<Int, Int>()
        var index = 0
        while (index < lines.size - 1) {
            val chords = lines[index]
            var lyric = index + 1
            while (isPlain[index] && lyric < lines.lastIndex && LyricMarkLines.isStroke(lines[lyric])) lyric++
            if (isPlain[index] && isPlain[lyric] && isPlacedChordLine(chords) && ChordProDirectives.brackets(lines[lyric]).isEmpty()) {
                chordLines[index] = lyric
                index = lyric + 1
            } else {
                index++
            }
        }
        return chordLines
    }

    /**
     * Whether [line] is only bracketed chords and whitespace, placed over a lyric by its spacing. Notation conversion and
     * transposition ask it too, to keep such a row's columns, and the converter, to tell a chord sheet from ChordPro.
     */
    public fun isPlacedChordLine(line: String): Boolean {
        val brackets = ChordProDirectives.brackets(line)
        if (brackets.isEmpty()) return false
        var outside = 0
        brackets.forEach { bracket ->
            if (line.substring(outside, bracket.range.first).any { !it.isWhitespace() }) return false
            outside = bracket.range.last + 1
        }
        if (line.substring(outside).any { !it.isWhitespace() }) return false
        val isPlaced = line.first().isWhitespace() || brackets.zipWithNext().any { (a, b) -> b.range.first - a.range.last > 2 }
        // Read last: every line of a song written in ChordPro has brackets, and reading each as a chord name is the
        // one costly question here, asked of the whole text on every keystroke.
        return isPlaced && brackets.all { isChord(it.content) }
    }

    private fun isChord(name: String) = name.isNotEmpty() && name.none(Char::isWhitespace) &&
        ChordProChordNames.isChordName(ChordProNotation.read(name, isGerman = ChordProNotation.isGermanName(name)))

    private fun mergedLine(chords: String, lyric: String): String {
        val trimmed = lyric.trimEnd()
        val atoms = ChordProLyricColumns.atoms(trimmed)
        // In a row of brackets and whitespace (isPlacedChordLine), every index is a column.
        val placed = ChordProDirectives.brackets(chords).map { bracket -> ChordProLyricColumns.chordIndex(atoms, bracket.range.first) to "[${bracket.content}]" }
        var written = 0
        return buildString {
            placed.forEach { (index, chord) ->
                // A bracket the lyric leaves open is one of its words, which the chord would close.
                append(ChordProTypedWords.withOpenBracketsWritten(trimmed.substring(written, index ?: trimmed.length)))
                append(if (index == null) " $chord" else chord)
                written = index ?: trimmed.length
            }
            append(trimmed, written, trimmed.length)
        }
    }
}
