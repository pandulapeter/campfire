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

/**
 * Words typed into a lyric line, written so that the line reads back as the same words and stays a lyric line: a typed
 * bracket is left out (it would write a chord), a `<` and a `&` are written as the character references the parser reads
 * as themselves (`&lt;`, `&amp;`), and so is a `>` that would close a tag a `<` written before it opened. A line written
 * by an edit that would start with `#` (a source comment) or `{` (a directive, a recall), or end in a backslash (going on
 * in the next line), has that character written as a reference too. ChordPro reads lyrics as Pango markup, so a
 * reference is the one way it writes these characters.
 */
internal object ChordProTypedWords {

    /** [words] (line breaks kept) as they are written after [before], the text of the line standing before them. */
    fun escaped(words: String, before: String): String {
        var isTagOpen = before.lastIndexOf('<') > before.lastIndexOf('>')
        val result = StringBuilder(words.length)
        words.forEach { character ->
            when (character) {
                '[', ']' -> Unit
                '<' -> result.append("&lt;")
                '&' -> result.append("&amp;")
                '>' -> result.append(if (isTagOpen) "&gt;" else ">").also { isTagOpen = false }
                '\n' -> result.append(character).also { isTagOpen = false }
                else -> result.append(character)
            }
        }
        return result.toString()
    }

    /** [line], written by an edit of lyrics, with what would make it a line of another kind written as a reference. */
    fun keptLyric(line: String): String {
        var result = line
        val first = result.indexOfFirst { !it.isWhitespace() }
        if (first >= 0 && (result[first] == '#' || result[first] == '{')) result = result.replaceRange(first, first + 1, referenceOf(result[first]))
        if (result.endsWith(ChordProContinuations.MARKER)) result = result.dropLast(1) + referenceOf(ChordProContinuations.MARKER)
        return result
    }

    private fun referenceOf(character: Char) = "&#${character.code};"
}
