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

import com.pandulapeter.campfire.chordpro.edit.ChordProTypedWords

/**
 * Lines written over several: one ending in a backslash goes on in the next, whose leading whitespace is dropped, as the
 * reference program joins them (`\\` at the end is therefore one backslash and still goes on). Reading joins: the
 * file keeps its lines, and a text edit sees them as they are written, except that an editor of one kind of directive
 * joins that kind's ([withDirectivesJoined]) and finds its lines as the song reads them ([ChordProLineScanner.directivesOn]).
 */
internal object ChordProContinuations {

    const val MARKER = '\\'

    /** Whether a line in [environment] may go on in the next: a tab's and another program's backslashes are their own. */
    fun mayContinue(environment: String?) = environment != ChordProVocabulary.TAB && environment !in ChordProEnvironments.delegateEnvironments

    /** How many of [lines] the one at [index] is written over, 1 for a line that ends where it ends. */
    fun lineCountAt(lines: List<String>, index: Int): Int {
        var end = index
        while (end < lines.lastIndex && lines[end].endsWith(MARKER)) end++
        return end - index + 1
    }

    /**
     * [lines], a whole text's, for an edit putting something after the one at [index]: the last line of a text may end in
     * a backslash with nothing to go on in, a character of it until then, which is written as a reference, or the line
     * would go on in what is put there. Any other line is as it was.
     */
    fun endedAt(lines: List<String>, index: Int): List<String> {
        if (index < 0 || index != lines.lastIndex || !lines[index].endsWith(MARKER)) return lines
        if (!mayContinue(ChordProLineScanner.scan(lines).last().environment)) return lines
        return lines.dropLast(1) + (lines[index].dropLast(1) + ChordProTypedWords.referenceOf(MARKER))
    }

    /** The line [lines] are written as. */
    fun joined(lines: List<String>): String = lines.singleOrNull() ?: buildString {
        lines.forEachIndexed { index, line ->
            val continued = if (index == 0) line else line.trimStart()
            append(if (index < lines.lastIndex) continued.removeSuffix(MARKER.toString()) else continued)
        }
    }

    /**
     * What [lines] come to where the line they are written as is to read [line]: as many of them, with what changed on the
     * one the change starts on and every other end, indentation, and word where it was. Null where that would read otherwise.
     */
    fun rewritten(lines: List<String>, line: String): List<String>? {
        val indents = lines.mapIndexed { index, written -> if (index == 0) "" else written.takeWhile(Char::isWhitespace) }
        val parts = lines.mapIndexed { index, written -> written.drop(indents[index].length).let { if (index < lines.lastIndex) it.removeSuffix(MARKER.toString()) else it } }
        val before = parts.joinToString("")
        val kept = before.commonPrefixWith(line).length
        val keptAtEnd = before.drop(kept).commonSuffixWith(line.drop(kept)).length
        val starts = parts.runningFold(0) { start, part -> start + part.length }
        val changedPart = parts.indices.last { starts[it] <= kept }
        val result = parts.mapIndexed { index, part ->
            val head = part.take((kept - starts[index]).coerceAtLeast(0))
            val tail = part.drop((before.length - keptAtEnd - starts[index]).coerceIn(head.length, part.length))
            val changed = if (index == changedPart) line.substring(kept, line.length - keptAtEnd) else ""
            indents[index] + head + changed + tail + if (index < parts.lastIndex) MARKER else ""
        }
        return result.takeIf { joined(it) == line }
    }

    /**
     * [lines] with every directive written over several that [isJoined] holds for on a line of its own, for an edit that
     * rewrites it. The same list where there is none.
     */
    fun withDirectivesJoined(lines: List<String>, isJoined: (ChordProDirectives.Directive) -> Boolean): List<String> {
        if (lines.none(::opensDirective)) return lines
        val result = mutableListOf<String>()
        var index = 0
        while (index < lines.size) {
            val count = if (opensDirective(lines[index])) lineCountAt(lines, index) else 1
            val written = lines.subList(index, index + count)
            val line = if (count > 1) joined(written) else null
            if (line != null && ChordProDirectives.matchDirective(line.trim())?.let(isJoined) == true) result += line else result += written
            index += count
        }
        return if (result.size == lines.size) lines else result
    }

    /** Whether [line] begins a directive that goes on in the next line. */
    fun opensDirective(line: String) = line.endsWith(MARKER) && line.trimStart().startsWith('{')
}
