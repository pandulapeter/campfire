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

import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageTags
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.MarkupSymbols

/**
 * Words typed into a lyric line, written so that the line reads back as the same words and stays a lyric line: a `&` or a `<` is written as itself unless the parser would read a
 * character reference or a markup tag starting there once the edit is made, where it is written as the reference the
 * parser reads as itself (`&amp;`, `&lt;`). A `&` or a `<` already standing as itself in the line is written that way too
 * where the edit would make it start one (a bare `&` before typed `amp;`), so "Rock & Roll" stays as typed for every
 * program that does not read markup. A line written by an edit that would start with `#` (a source comment) or `{` (a
 * directive, a recall), or end in a backslash (going on in the next line), has that character written as a reference
 * too, and so has every `[` and `]` typed, which would make a chord of the words up to the next bracket, now or once one is
 * written. ChordPro reads lyrics as Pango markup, so a reference is the one way it writes these characters.
 */
internal object ChordProTypedWords {

    /**
     * [words] typed at [at] of [line] (a lyric line, its brackets taken out), the characters marked in [isTaken] going:
     * the [words] as they are written (line breaks kept) and the indices of [line] whose `&` or `<` has to be written as
     * a reference ([referenceOf]) for the line to read back as before around the words.
     */
    fun written(line: String, isTaken: BooleanArray, at: Int, words: String): Written {
        val wasRead = readAsItself(line)
        val escapedTyped = BooleanArray(words.length)
        val escapedLine = mutableSetOf<Int>()
        val segment = StringBuilder()
        // An index of the line, or -1 - the index of a typed character, for every character of the segment.
        val origins = mutableListOf<Int>()
        fun checkSegment() {
            val text = segment.toString()
            var index = 0
            while (index < text.length) {
                val origin = origins[index]
                val isItself = if (origin < 0) true else wasRead[origin]
                val length = when (text[index]) {
                    '&' -> MarkupSymbols.entityAt(text, index)?.second
                    '<' -> ChordProMarkup.tagAt(text, index)?.length
                    else -> null
                }
                if (length != null && isItself) {
                    if (origin < 0) escapedTyped[-1 - origin] = true else escapedLine += origin
                    index++
                } else {
                    index += length ?: 1
                }
            }
            segment.clear()
            origins.clear()
        }
        fun add(character: Char, origin: Int) {
            segment.append(character)
            origins += origin
        }
        for (index in 0 until at) if (!isTaken[index]) add(line[index], index)
        words.forEachIndexed { index, character -> if (character == '\n') checkSegment() else add(character, -1 - index) }
        for (index in at until line.length) if (!isTaken[index]) add(line[index], index)
        checkSegment()
        return Written(
            characters = words.mapIndexed { index, character -> if (escapedTyped[index] || character == '[' || character == ']') referenceOf(character) else character.toString() },
            escaped = escapedLine,
        )
    }

    /** [words] (line breaks kept) written as a line of their own, a bracket in them, which would write a chord, left out. */
    fun escaped(words: String): String = written(line = "", isTaken = BooleanArray(0), at = 0, words = words.filterNot { it == '[' || it == ']' }).characters.joinToString("")

    /** What [written] writes: each character of the words, and the characters of the line to be written as a reference. */
    class Written(val characters: List<String>, val escaped: Set<Int>)

    /** Which characters of [line] the parser reads as themselves: none inside a reference or a tag. */
    private fun readAsItself(line: String): BooleanArray {
        val result = BooleanArray(line.length)
        var index = 0
        while (index < line.length) {
            val length = when (line[index]) {
                '&' -> MarkupSymbols.entityAt(line, index)?.second
                '<' -> ChordProMarkup.tagAt(line, index)?.length
                else -> null
            }
            if (length == null) result[index] = true
            index += length ?: 1
        }
        return result
    }

    /** [line], written by an edit of lyrics, with what would make it a line of another kind written as a reference. */
    fun keptLyric(line: String): String {
        var result = line
        val first = result.indexOfFirst { !it.isWhitespace() }
        if (first >= 0 && (result[first] == '#' || result[first] == '{')) result = result.replaceRange(first, first + 1, referenceOf(result[first]))
        if (result.endsWith(ChordProContinuations.MARKER)) result = result.dropLast(1) + referenceOf(ChordProContinuations.MARKER)
        return result
    }

    /**
     * [line], a lyric line or the start of one, for a text that may hold a `]` to go after it: a `[` in it that nothing
     * closes is a character of the words, which that `]` would close, hiding them in a bracket, so it is written as a
     * reference, but in an `<img>` tag, which it is part of. Whatever puts text after a written line's own asks this.
     */
    fun withOpenBracketsWritten(line: String): String {
        val closedEnd = ChordProDirectives.brackets(line).lastOrNull()?.let { it.range.last + 1 } ?: 0
        if (line.indexOf('[', closedEnd) < 0) return line
        return buildString {
            append(line, 0, closedEnd)
            var consumedUntil = closedEnd
            (ChordProImageTags.rangesOn(line) + listOf(line.length..line.length)).forEach { tag ->
                if (tag.first < closedEnd) return@forEach
                append(line.substring(consumedUntil, tag.first).replace("[", referenceOf('[')))
                consumedUntil = minOf(tag.last + 1, line.length)
                append(line, tag.first, consumedUntil)
            }
        }
    }

    /** [character] written as the reference the parser reads as it: by name where it has a short one. */
    fun referenceOf(character: Char) = when (character) {
        '&' -> "&amp;"
        '<' -> "&lt;"
        else -> "&#${character.code};"
    }
}
