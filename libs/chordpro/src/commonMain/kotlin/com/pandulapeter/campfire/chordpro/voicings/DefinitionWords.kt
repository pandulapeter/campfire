/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.voicings

/**
 * The words of a `{define}` or `{chord}` directive's value. The first names the chord, and may stand in brackets
 * (`{define: [Am] frets …}`), which ChordPro 6 marks a chord that is transposed with: every definition is here, so the
 * brackets are only kept in the file.
 */
internal object DefinitionWords {

    /** Where each word of [value] is, a bracketed name one word whatever whitespace is inside its brackets. */
    fun rangesIn(value: String): List<IntRange> = buildList {
        var index = 0
        while (index < value.length) {
            if (value[index].isWhitespace()) {
                index++
                continue
            }
            val start = index
            val closeIndex = if (isEmpty() && value[index] == '[') value.indexOf(']', index) else -1
            if (closeIndex >= 0) index = closeIndex + 1 else while (index < value.length && !value[index].isWhitespace()) index++
            add(start until index)
        }
    }

    /** The chord [word] names, without the brackets it may stand in. */
    fun chordName(word: String) = if (isBracketed(word)) word.substring(1, word.length - 1).trim() else word

    /** [word] with the chord it names renamed by [rename], in the brackets it was in. */
    fun renamed(word: String, rename: (String) -> String): String {
        if (!isBracketed(word)) return rename(word)
        val name = chordName(word)
        val start = word.indexOf(name, startIndex = 1)
        return word.replaceRange(start, start + name.length, rename(name))
    }

    private fun isBracketed(word: String) = word.length > 1 && word.startsWith('[') && word.endsWith(']')
}
