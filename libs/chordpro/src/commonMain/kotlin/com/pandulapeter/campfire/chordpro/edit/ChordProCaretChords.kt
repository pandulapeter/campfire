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

import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.Written
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/** The chord in brackets a caret stands in on a lyric line, for the editor's Shortcuts to offer chords for and to write. */
public object ChordProCaretChords {

    /**
     * The chord at a caret: the written line [line], what its brackets hold from [start] to [end] (offsets into the whole
     * text), and which of the line's brackets holding something it is ([bracket], as [ChordProLyricChords] names a chord;
     * null where it holds nothing yet).
     */
    public data class ChordAtCaret(val line: Int, val bracket: Int?, val start: Int, val end: Int)

    /**
     * The chord whose brackets [caret] stands inside (the brackets' edges inside, their outsides not) on a lyric line; null
     * on any other line (a directive, a `#` line, a tab, a grid, an environment handed to another program) and in an
     * annotation (`[*softly]`).
     */
    public fun at(text: String, caret: Int): ChordAtCaret? {
        val offset = caret.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', offset - 1) + 1
        val raw = text.substring(lineStart, text.indexOf('\n', offset).takeIf { it >= 0 } ?: text.length)
        val brackets = ChordProDirectives.brackets(raw)
        val index = brackets.indexOfFirst { offset - lineStart in it.range.first + 1..it.range.last }.takeIf { it >= 0 } ?: return null
        val found = brackets[index]
        if (found.content.trimStart().startsWith(ChordProVocabulary.ANNOTATION_MARKER)) return null
        var line = 0
        for (character in 0 until lineStart) if (text[character] == '\n') line++
        if (!isLyricLine(text, line)) return null
        val isEmpty = ChordProMarkup.bracketText(found.content).isEmpty()
        val bracket = brackets.subList(0, index).count { ChordProMarkup.bracketText(it.content).isNotEmpty() }.takeUnless { isEmpty }
        return ChordAtCaret(line, bracket, lineStart + found.range.first + 1, lineStart + found.range.last)
    }

    /** [text] with [name] in the brackets [chord] stands in, the caret past their closing bracket. */
    public fun chordWritten(text: String, chord: ChordAtCaret, name: String): Written {
        val cleaned = name.filter { it != '[' && it != ']' && it != '\n' && it != '\r' }.trim()
        return Written(text.replaceRange(chord.start, chord.end, cleaned), chord.start + cleaned.length + 1)
    }

    private fun isLyricLine(text: String, line: Int): Boolean {
        val scanned = ChordProLineScanner.read(text).firstOrNull { it.index + it.writtenLines.size > line } ?: return false
        if (scanned.index != line || scanned.directive != null || scanned.isSourceComment || scanned.isDelegated) return false
        val environment = scanned.environment?.lowercase()?.substringBefore('-') ?: return true
        return environment != ChordProVocabulary.TAB && environment != ChordProVocabulary.GRID && environment !in ChordProEnvironments.delegateEnvironments
    }
}
