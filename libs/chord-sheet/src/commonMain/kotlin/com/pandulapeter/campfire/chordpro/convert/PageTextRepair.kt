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
 * The text of a page that was written in UTF-8 and read as Windows-1252 somewhere on its way (`itâ€™s Ã©tÃ©` for `it’s été`),
 * read again as it was written, before anything else reads a name or a lyric from it.
 */
public object PageTextRepair {

    /**
     * [lines] with their garbled letters and quotes restored. The signs a letter falls apart into may also stand side by
     * side in good text, a capital closing a word before a quote, a dash, or a no-break space (`IRMÃ”`), so they are
     * read as one letter only on a page that holds a pair no writing has (`Ã©`, `â€™`).
     */
    public fun repaired(lines: List<String>): List<String> {
        val isGarbled = lines.any { line -> line.indices.any { signAt(line, it)?.isSure == true } }
        return if (isGarbled) lines.map(::decoded) else lines
    }

    private class Sign(val char: Char, val length: Int, val isSure: Boolean)

    private fun decoded(line: String) = buildString(line.length) {
        var index = 0
        while (index < line.length) {
            val sign = signAt(line, index)
            append(sign?.char ?: line[index])
            index += sign?.length ?: 1
        }
    }

    /** The letter of a European alphabet, the quote, or the dash whose bytes stand from [index] of [line] as signs of their own; null for none. */
    private fun signAt(line: String, index: Int): Sign? {
        val lead = line[index]
        if (lead !in LETTER_LEADS && lead != PUNCTUATION_LEAD) return null
        val next = line.getOrNull(index + 1) ?: return null
        val second = byteOf(next)?.takeIf { it in CONTINUATION } ?: return null
        if (lead != PUNCTUATION_LEAD) return Sign((((lead.code and 0x1f) shl 6) or (second and 0x3f)).toChar(), length = 2, isSure = next !in ENDS_OF_WORDS)
        val third = line.getOrNull(index + 2)?.let(::byteOf) ?: return null
        return if (second == 0x80 && third in 0x90..0xba) Sign((0x2000 or (third and 0x3f)).toChar(), length = 3, isSure = true) else null
    }

    private fun byteOf(char: Char): Int? =
        if (char.code in 0x80..0xff) char.code else ChordSheetText.WINDOWS_1252.indexOf(char).takeIf { it >= 0 }?.plus(0x80)

    private val CONTINUATION = 0x80..0xbf

    /** The first bytes of Latin letters with an accent or a sign (`Ã`, `Ä`, and `Å`), and of the typeset quotes and dashes (`â`). */
    private const val LETTER_LEADS = "\u00c3\u00c4\u00c5"
    private const val PUNCTUATION_LEAD = '\u00e2'

    /** What may follow a word's last letter: a no-break space, a quote (`»GÅ«`), a dash, or an ellipsis. */
    private const val ENDS_OF_WORDS = "\u00a0\u00ab\u00bb\u2013\u2014\u2018\u2019\u201c\u201d\u2026\u203a"
}
