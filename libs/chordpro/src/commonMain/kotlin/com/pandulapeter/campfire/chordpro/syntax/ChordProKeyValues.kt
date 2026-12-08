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

/**
 * A directive's value read as attributes exactly as ChordPro's `parse_kv` (`Utils.pm`) reads it, for the directives
 * ChordPro reads with it: an environment's start, a `{chorus}` recall.
 *
 * The value, trimmed, is attributes where it starts with a word, an `=`, and then a quote, a letter or digit, or a signed
 * digit (`label="Chorus"`, `label=Intro`, `shape=4`), and is the [read]'s default key's value as a whole otherwise. As
 * attributes it is cut into words at whitespace outside quotes, as Perl's `quotewords` cuts it (a quote may open inside
 * a word, `\` escapes the next character, and a quote nothing closes makes the whole value say nothing). Each word is
 * `key="value"` (either quote, the whole rest of the word, `\n`, `\\`, `\"`, and `\'` read as the character and any other
 * escaped character as itself), `key=value` (up to the word's end, quotes and all), `noKey` or `no-key` (the key set to
 * `0`), or a bare keyword, counted (`1`, then `2`). A later key replaces an earlier one. Keys are case sensitive.
 */
internal object ChordProKeyValues {

    /** Whether [trimmed] is read as attributes, ChordPro's `^\w+=(?:['"]|[-+]?\d|\w)`. */
    fun isKeyValues(trimmed: String): Boolean {
        var index = 0
        while (index < trimmed.length && trimmed[index].isWordCharacter()) index++
        if (index == 0 || trimmed.getOrNull(index) != '=') return false
        val next = trimmed.getOrNull(index + 1) ?: return false
        return next == '"' || next == '\'' || next.isWordCharacter() ||
            ((next == '-' || next == '+') && trimmed.getOrNull(index + 2)?.isDigit() == true)
    }

    /** What [value] says, keyed as ChordPro keys it, the whole of it under [defaultKey] where it is no attributes. */
    fun read(value: String, defaultKey: String): Map<String, String> {
        val trimmed = value.trim()
        if (!isKeyValues(trimmed)) return mapOf(defaultKey to trimmed)
        val result = LinkedHashMap<String, String>()
        words(trimmed).forEach { word ->
            val quoted = quotedPair(word)
            val equals = word.indexOf('=')
            when {
                quoted != null -> result[quoted.first] = quoted.second
                equals >= 0 && equals < word.length - 1 -> result[word.substring(0, equals)] = word.substring(equals + 1)
                word.length > 2 && word.startsWith("no") -> result[word.substring(if (word.length > 3 && (word[2] == '-' || word[2] == '_')) 3 else 2)] = "0"
                // Perl counts a repeated keyword up; a key holding text counts from nothing, which only a value that
                // is itself a keyword's count ever reaches in practice.
                else -> result[word] = ((result[word]?.toIntOrNull() ?: 0) + 1).toString()
            }
        }
        return result
    }

    /**
     * `^(.*?)=(["'])(.*)\2$`: the key up to the first `=` that a quote follows, the word ending in that quote, and the
     * value between them unescaped; null where the word is no such pair.
     */
    private fun quotedPair(word: String): Pair<String, String>? {
        var equals = word.indexOf('=')
        while (equals >= 0) {
            val quote = word.getOrNull(equals + 1)
            if ((quote == '"' || quote == '\'') && word.length >= equals + 3 && word.last() == quote) {
                return word.substring(0, equals) to unescaped(word.substring(equals + 2, word.length - 1))
            }
            equals = word.indexOf('=', equals + 1)
        }
        return null
    }

    private fun unescaped(text: String): String {
        if ('\\' !in text) return text
        val result = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val char = text[index]
            if (char == '\\' && index + 1 < text.length) {
                result.append(if (text[index + 1] == 'n') '\n' else text[index + 1])
                index += 2
            } else {
                result.append(char)
                index++
            }
        }
        return result.toString()
    }

    /**
     * Perl's `quotewords('\s+', 1, value)`: the words at whitespace outside quotes, quotes and backslashes kept; none at
     * all where a quote is never closed or the value ends in a lone backslash, as `parse_line` then gives up on all of it.
     */
    private fun words(value: String): List<String> {
        val words = mutableListOf<String>()
        val word = StringBuilder()
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '"' || char == '\'') {
                val close = closingQuote(value, index) ?: return emptyList()
                word.append(value, index, close + 1)
                index = close + 1
                continue
            }
            val start = index
            // A quote ends the unquoted part and opens a quoted one of the same word.
            while (index < value.length && !value[index].isWhitespace() && !value[index].isQuote()) {
                if (value[index] == '\\') {
                    if (index + 1 >= value.length) return emptyList()
                    index++
                }
                index++
            }
            word.append(value, start, index)
            if (index < value.length && value[index].isWhitespace()) {
                while (index < value.length && value[index].isWhitespace()) index++
                words += word.toString()
                word.clear()
            }
        }
        words += word.toString()
        return words
    }

    /** Where the quote opening at [start] closes, a backslash escaping the character after it; null where none does. */
    private fun closingQuote(value: String, start: Int): Int? {
        var index = start + 1
        while (index < value.length) {
            when (value[index]) {
                '\\' -> index++
                value[start] -> return index
            }
            index++
        }
        return null
    }

    private fun Char.isQuote() = this == '"' || this == '\''

    /** Perl's `\w`, as near as Kotlin says it on every platform. */
    private fun Char.isWordCharacter() = isLetterOrDigit() || this == '_'
}
