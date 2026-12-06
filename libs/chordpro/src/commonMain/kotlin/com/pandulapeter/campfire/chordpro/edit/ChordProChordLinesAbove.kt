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

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * Bracketed chords written on a line of their own over the lyric they belong to, spaced out to stand over its syllables
 * the way a chord sheet is written (`[fa]` indented over the `c` of `No te preocupes mi amor`). ChordPro reads such a line as a row
 * of chords played without words, so the spacing is lost and every chord slides away from its syllable; [merged] sets
 * each chord into the lyric under it instead (`No te preo[fa]cupes mi amor`).
 *
 * A line of chords is taken for one written over a lyric only where its spacing places them: it is indented, or two of
 * its chords stand two spaces apart or more. `[Am] [G]` above a verse is how an instrumental bar is written, and stays.
 * The lyric under it is a line of words with no chord of its own, outside a tab, a grid, and a delegated environment.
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
     * between a word's first two letters), and one past the lyric's end after it, a space apart. Null where there is none.
     */
    public fun merged(text: String): String? {
        val lines = ChordProLines.splitLines(text)
        val chordLines = mergeableLines(lines)
        if (chordLines.isEmpty()) return null
        val result = lines.mapIndexedNotNull { index, line ->
            when {
                index in chordLines -> null
                index - 1 in chordLines -> mergedLine(chords = lines[index - 1], lyric = line)
                else -> line
            }
        }
        return ChordProLines.joinLines(result, text)
    }

    /** The indexes of the [lines] that are chords written over the lyric on the line after them. */
    private fun mergeableLines(lines: List<String>): Set<Int> {
        val scanned = ChordProLineScanner.scan(lines).toList()
        val isPlain = scanned.map { line -> line.directive == null && !line.isSourceComment && !line.isLiteral && line.raw.isNotBlank() }
        val chordLines = mutableSetOf<Int>()
        var index = 0
        while (index < lines.size - 1) {
            val chords = lines[index]
            val lyric = lines[index + 1]
            if (isPlain[index] && isPlain[index + 1] && isPlacedChordLine(chords) && ChordProDirectives.brackets(lyric).isEmpty()) {
                chordLines += index
                index += 2
            } else {
                index++
            }
        }
        return chordLines
    }

    /**
     * Whether [line] is only bracketed chords and whitespace, placed over a lyric by its spacing. Notation conversion and
     * transposition ask it too, to keep such a row's columns.
     */
    internal fun isPlacedChordLine(line: String): Boolean {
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
        val result = StringBuilder(trimmed)
        // From the last, so that every insertion leaves the indexes of the ones still to be made where they were.
        placed.asReversed().forEach { (index, chord) ->
            if (index == null) result.insert(trimmed.length, " $chord") else result.insert(index, chord)
        }
        return result.toString()
    }
}
