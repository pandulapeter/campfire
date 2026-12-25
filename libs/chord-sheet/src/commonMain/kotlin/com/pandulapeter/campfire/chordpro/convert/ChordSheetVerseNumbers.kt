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

/**
 * Verses numbered at the start of their first line (`1. A hundred days`, or glued to it, `1.When`) or on a line of their
 * own above it (`1.`, `(1)`, `1.)`, `1`), the way many songbooks number them instead of heading them: each is a verse under its number,
 * which is no word of the lyric. A song numbers its verses 1, 2, … in order, or from 2 where it leaves its first verse
 * unnumbered, so only lines that do so, two at least, are taken for numbered; a lyric that happens to open with a number
 * (`1. place`) stays a lyric. A number with no stop numbers a verse only in text that was typed: on a printed page it may
 * as well be the page's own.
 */
internal object ChordSheetVerseNumbers {

    /** The lyrics of [lines] (of the kinds in [kinds]) that open a numbered verse, by index, with their numbers. */
    fun of(lines: List<Rendered>, kinds: List<LineKind>): Map<Int, String> {
        // Numbered in one form throughout: a song's title in a book (`3) Red River`) is no verse of the songs numbered `1.`.
        val numbered = lines.indices.filter { kinds[it] == LineKind.LYRIC }.mapNotNull { at ->
            // A number with no stop right under a heading may count its repeats or its beats.
            val match = number.find(lines[at].text) ?: alone.matchEntire(lines[at].text)
                ?: bare.matchEntire(lines[at].text)?.takeIf { lines[at].source.baseline == null && kinds.getOrNull(at - 1) != LineKind.SECTION }
            match?.let { Numbered(at, it.groupValues[2], isParenthesized = it.groupValues[1].isNotEmpty(), end = if (it.groupValues.size > 3) it.groupValues[3].ifEmpty { "." } else "") }
        }
        return numbered.groupBy { it.isParenthesized to it.end }.values.fold(emptyMap()) { found, form -> found + verses(form.map { it.at to it.number }, lines, kinds) }
    }

    private class Numbered(val at: Int, val number: String, val isParenthesized: Boolean, val end: String)

    /** The lyrics [numbered] in one form, where they are a song's verses in order. */
    private fun verses(numbered: List<Pair<Int, String>>, lines: List<Rendered>, kinds: List<LineKind>): Map<Int, String> {
        val first = numbered.firstOrNull()?.second?.toInt()
        // A number typed twice (`3.`, `4.`, `4.`) is a slip.
        val isInOrder = numbered.zipWithNext { one, next -> next.second.toInt() - one.second.toInt() }.let { steps -> steps.all { it in 0..1 } && 1 in steps }
        if ((first != 1 && first != 2) || !isInOrder) return emptyMap()
        // A verse goes on past its first line, which a numbered list of one line each (a contents page) does not.
        val starts = numbered.map { it.first }.toSet()
        val isStanza = starts.all { at ->
            val isAlone = isLine(lines[at].text)
            ((at + 1)..lines.lastIndex).firstOrNull { kinds[it] != LineKind.CHORD && !(isAlone && kinds[it] == LineKind.BLANK) }?.let { kinds[it] == LineKind.LYRIC && it !in starts } == true
        }
        return if (isStanza) numbered.toMap() else emptyMap()
    }

    /** Whether [text], where it is known to number a verse, is its number alone, on the line above the verse. */
    fun isLine(text: String) = isAlone(text) || bare.matches(text)

    /** Whether [text] is a number alone that its stop or its parentheses show to be a verse's, which a bare one may not be. */
    fun isAlone(text: String) = alone.matches(text)

    /** [line] without the number it opens with. */
    fun withoutNumber(line: Rendered): Rendered {
        val start = number.find(line.text)?.range?.last?.plus(1) ?: return line
        return line.copy(text = line.text.substring(start), positions = line.positions.copyOfRange(start, line.positions.size))
    }

    private val number = Regex("^\\s*(\\(?)([1-9][0-9]?)(?:(\\.\\)|[.):])\\s+(?=\\S)|([.])(?=\\p{Lu}\\p{Ll}))")
    private val bare = Regex("^\\s*()([1-9][0-9]?)\\s*$")
    private val alone = Regex("^\\s*(\\(?)([1-9][0-9]?)(\\.\\)|[.):])\\s*$")
}
