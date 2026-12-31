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
     * [lines] with [edits] of the line they are written as ([joined]), in the order they stand in it, made where each
     * stands: as many lines, indented and ending as they were, what replaces a word written over the end of one on the line
     * that begins it, and what a word grows by on the line that ends it.
     */
    fun withEdits(lines: List<String>, edits: List<LineEdit>): List<String> {
        if (edits.isEmpty()) return lines
        lines.singleOrNull()?.let { return listOf(it.withEdits(edits)) }
        val indents = lines.mapIndexed { index, line -> if (index == 0) "" else line.takeWhile(Char::isWhitespace) }
        val parts = lines.mapIndexed { index, line -> line.drop(indents[index].length).let { if (index < lines.lastIndex) it.removeSuffix(MARKER.toString()) else it } }
        val line = parts.joinToString("")
        val ends = parts.runningFold(0) { end, part -> end + part.length }.drop(1)
        val written = List(parts.size) { StringBuilder() }
        var index = 0
        var position = 0
        fun walkTo(end: Int, isKept: Boolean) {
            while (position < end) {
                while (ends[index] <= position) index++
                val until = minOf(end, ends[index])
                if (isKept) written[index].append(line, position, until)
                position = until
            }
        }
        edits.mapNotNull { it.trimmedOn(line) }.forEach { edit ->
            walkTo(edit.range.first, isKept = true)
            if (!edit.range.isEmpty()) while (ends[index] <= position) index++
            written[index].append(edit.text)
            walkTo(edit.range.last + 1, isKept = false)
        }
        walkTo(line.length, isKept = true)
        // The space a line now begins with would be taken for its indentation.
        for (at in written.lastIndex downTo 1) {
            val word = written[at].trimStart().toString()
            written[at - 1].append(written[at], 0, written[at].length - word.length)
            written[at].clear().append(word)
        }
        return written.mapIndexed { at, part -> indents[at] + part + if (at < written.lastIndex) MARKER else "" }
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
