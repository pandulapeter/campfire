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
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageTags

/**
 * Follows a text edited one keystroke at a time and tells which of its edits are **lyric edits**: an edit that stays
 * inside one lyric line (not a directive, not a `#` comment, outside any tab, grid, or block handed to another program,
 * with no line before it continued with a backslash), outside its brackets, that removes and inserts no ChordPro syntax
 * and no line break, and leaves the line a non-blank lyric line that does not end in a backslash. Such an edit changes
 * the line's words and nothing else any reader of the text sees: no directive, chord name, section, paragraph, grid,
 * tab, style, or line count. So whatever is worked out of a text from everything but the words of its lyric lines is
 * the same for the text after a lyric edit, and whatever copies those words as they are, line by line, differs only in
 * that line. Anything this class cannot prove to be a lyric edit is not one: a caller then works its answer out again,
 * which is always correct, so the rule may be stricter than it has to be, never looser.
 *
 * One instance follows one text; it is not safe to share between threads.
 */
public class ChordProLyricEdits {

    private var followed: String? = null

    /** The line of [followed] a lyric edit may stay inside, see [safeLineAt]; its `last` is exclusive, a line end. */
    private var safeLine: IntRange? = null

    /** Forgets the text followed so far, so that the next [follow] proves nothing. */
    public fun clear() {
        followed = null
        safeLine = null
    }

    /**
     * Follows [text] from the text followed so far: where [text] is that text changed by a lyric edit, the offset its
     * edited line starts at, the same in both texts; null otherwise, for the first text followed and for [text] equal
     * to the one followed too, which a caller compares first.
     */
    public fun follow(text: String): Int? {
        val old = followed
        followed = text
        if (old == null) {
            safeLine = safeLineAt(text, 0)
            return null
        }
        if (text === old || text == old) return null
        val change = ChordProTextChange.between(old, text)
        val line = safeLine
        val lineEnd = (line?.last ?: 0) + text.length - old.length
        // A line the edit leaves ending in a backslash is read with the one below it from now on.
        if (line != null && change.oldStart >= line.first && change.oldEnd <= line.last && change.newEnd >= line.first &&
            isHarmlessEdit(old, text, change, line.first) && isLyricLine(text, line.first, lineEnd) &&
            text.getOrNull(lineEnd - 1) != ChordProContinuations.MARKER
        ) {
            safeLine = line.first..lineEnd
            return line.first
        }
        safeLine = safeLineAt(text, change.newEnd)
        return null
    }

    /**
     * The line around [cursor] as a range whose end is exclusive, where a lyric edit may be made, or null. The
     * environment the line stands in is worked out the way the parser works it out, and has to stay that way: a line of
     * a tab or a grid is chords even without a bracket.
     */
    private fun safeLineAt(text: String, cursor: Int): IntRange? {
        val position = cursor.coerceIn(0, text.length)
        var start = position
        while (start > 0 && text[start - 1] != '\n' && text[start - 1] != '\r') start--
        var end = position
        while (end < text.length && text[end] != '\n' && text[end] != '\r') end++
        if (!isLyricLine(text, start, end) || text[end - 1] == ChordProContinuations.MARKER) return null
        // ChordProLineScanner's rule, walked over the offsets before the line instead of over a list of every line, since
        // it runs on each keystroke and only needs the environment the line stands in.
        var environment: String? = null
        var offset = 0
        while (offset < start) {
            var lineEnd = offset
            while (lineEnd < start && text[lineEnd] != '\n' && text[lineEnd] != '\r') lineEnd++
            // Read with the line below it, so it may be anything once that changes.
            if (lineEnd > offset && text[lineEnd - 1] == ChordProContinuations.MARKER && ChordProContinuations.mayContinue(environment)) return null
            val trimmed = text.substring(offset, lineEnd).trim()
            val isDelegated = environment in ChordProEnvironments.delegateEnvironments
            if (!(trimmed.startsWith('#') && !isDelegated)) {
                val directive = when {
                    !trimmed.startsWith('{') -> null
                    isDelegated -> ChordProDirectives.matchDelegatedDirective(trimmed)
                    else -> ChordProDirectives.matchDirective(trimmed)
                }
                if (directive != null && !ChordProDirectives.hasSelectorSuffix(directive.name)) {
                    ChordProEnvironments.startOfEnvironment(directive.name)?.let { environment = it.lowercase() }
                    ChordProEnvironments.endOfEnvironment(directive.name)?.let { environment = null }
                }
            }
            offset = lineEnd + if (text.getOrNull(lineEnd) == '\r' && text.getOrNull(lineEnd + 1) == '\n') 2 else 1
        }
        return if (environment == "tab" || environment == "grid" || environment in ChordProEnvironments.delegateEnvironments) null else start..end
    }

    /**
     * Non-blank, not a directive and not a `#` comment, which is what makes the parser read it as lyrics; chords are
     * allowed, since only the edit itself is checked for syntax. A line starting with a `{` that is not a directive is
     * lyrics to the parser too, and is simply never a lyric edit's, nor is one with an `<img>`, whose file an edit may rename.
     */
    private fun isLyricLine(text: String, start: Int, end: Int): Boolean {
        if (start < 0 || end > text.length || start >= end) return false
        var first = start
        while (first < end && text[first].isWhitespace()) first++
        return first < end && text[first] != '{' && text[first] != '#' && !ChordProImageTags.mayHold(text.substring(start, end)) && (start until end).none { text[it] == '\r' || text[it] == '\n' }
    }

    /**
     * Whether [change] neither removes nor inserts any syntax and starts outside every closed bracket pair of the line
     * that begins at [lineStart], which leaves every bracket pair and its content as it was. Stricter than it has to be:
     * a hyphen or a slash in a lyric line changes nothing either, but they are how tabs and grids are written, and an
     * edit holding one is simply not a lyric edit.
     */
    private fun isHarmlessEdit(old: String, new: String, change: ChordProTextChange, lineStart: Int): Boolean {
        for (offset in change.oldStart until change.oldEnd) if (old[offset] in EDIT_SENSITIVE) return false
        for (offset in change.oldStart until change.newEnd) if (new[offset] in EDIT_SENSITIVE) return false
        // The text before the edit is the same on both sides, so the bracket the edit follows is read from either.
        val open = new.lastIndexOf('[', change.oldStart - 1).takeIf { it >= lineStart } ?: return true
        return new.lastIndexOf(']', change.oldStart - 1) > open
    }

    private companion object {
        const val EDIT_SENSITIVE = "{}[]#|/\\-\r\n"
    }
}
