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

import com.pandulapeter.campfire.chordpro.language.isEuropeanAlphabet

/** The text a sheet's lines are cleaned to and the values the converter writes from it. */
internal object ChordSheetText {
    /**
     * [text] without the invisible characters a copy or an extraction leaves in it, its ligatures spelled out, and its
     * spaces plain. A joiner stays only after a character of a script that uses one: a zero-width joiner holds an emoji
     * sequence together and asks for an Indic half form, and a non-joiner keeps a Persian word's letters apart, which taken
     * out would change the word drawn. After a European letter or a space it shapes nothing and would only hide in the song,
     * gluing a chord name to it so that its row is no chord row; with nothing before it, the character after it decides.
     */
    internal fun clean(text: String): String = buildString {
        for ((index, c) in text.withIndex()) appendCleaned(c, text.getOrNull(index - 1), text.getOrNull(index + 1))
    }

    /** [c] cleaned as [clean] cleans it between [before] and [after]: what a right-to-left span's characters are counted by. */
    internal fun clean(c: Char, before: Char?, after: Char?): String = buildString { appendCleaned(c, before, after) }

    private fun StringBuilder.appendCleaned(c: Char, before: Char?, after: Char?) {
        when (c) {
            '\u00ad', '\u200b', '\u2060', '\ufeff', '\u007f', in '\u202a'..'\u202e', in '\u2066'..'\u2069' -> Unit
            '\u200c', '\u200d' -> if (keepsJoiner(before, after)) append(c)
            // Hyphens and a minus typeset as characters of their own, which a minor chord or a tab may be written with.
            '\u2010', '\u2011', '\u2212' -> append('-')
            '\ufb00' -> append("ff")
            '\ufb01' -> append("fi")
            '\ufb02' -> append("fl")
            '\ufb03' -> append("ffi")
            '\ufb04' -> append("ffl")
            '\ufb05', '\ufb06' -> append("st")
            // Bars drawn in characters of their own. A broken one behind a letter with an accent is what is left of a garbled letter.
            '\u2502', '\u2503' -> append('|')
            '\u00a6' -> append(if (before != null && before.code > 0x7f) c else '|')
            // A line break of its own rather than the encoding's ellipsis.
            '\u0085' -> append(' ')
            in '\u0080'..'\u009f' -> append(WINDOWS_1252[c - '\u0080'])
            else -> if (c.code >= 0x20 || c.isWhitespace()) append(if (c.isWhitespace() || c == '\u00a0' || c in '\u2000'..'\u200a' || c == '\u202f') ' ' else c)
        }
    }

    /**
     * Whether a joiner between [before] and [after] shapes something: it follows a letter of a joining script, an emoji (a
     * surrogate half, a variation selector), or a mark, never a European letter or a space. A joiner alone is kept.
     */
    private fun keepsJoiner(before: Char?, after: Char?): Boolean = before?.let(::joins) ?: after?.let(::joins) ?: true

    private fun joins(c: Char) = !c.isWhitespace() && !isEuropeanAlphabet(c.code)

    /** The punctuation that marks an extracted heading is not part of the section's name. */
    internal fun headingLabel(text: String) = ChordSheetHeadings.parse(text)?.label
        ?: text.trim().removeSurrounding("[", "]").removeSurrounding("(", ")").removeSuffix(":").trim()

    /** [value] as a header line holds it: on one line, no brace ending its directive, and no run of spaces a page's layout left. */
    internal fun headerValue(value: String) = value.replace('{', '(').replace('}', ')').replace(WHITE_SPACE, " ").trim()

    /** What Windows-1252 writes with the codes from 0x80 to 0x9F, which other encodings keep for controls no text holds; its five unused ones as they are. */
    internal const val WINDOWS_1252 = "\u20ac\u0081\u201a\u0192\u201e\u2026\u2020\u2021\u02c6\u2030\u0160\u2039\u0152\u008d\u017d\u008f" +
        "\u0090\u2018\u2019\u201c\u201d\u2022\u2013\u2014\u02dc\u2122\u0161\u203a\u0153\u009d\u017e\u0178"

    private val WHITE_SPACE = Regex("\\s+")
}
