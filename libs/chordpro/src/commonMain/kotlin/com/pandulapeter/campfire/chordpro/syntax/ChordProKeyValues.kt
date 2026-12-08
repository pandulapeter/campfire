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
 * A directive's value read as attributes as ChordPro's `parse_kv` (`Utils.pm`) reads it, for the directives ChordPro
 * reads with it: an environment's start, a `{chorus}` recall.
 *
 * The value, trimmed, is attributes where it starts with a word, an `=`, and then a quote, a letter or digit, or a signed
 * digit (`label="Chorus"`, `label=Intro`, `shape=4`), and is the [read]'s default key's value as a whole otherwise. As
 * attributes it is cut into words at whitespace outside quotes, as Perl's `quotewords` cuts it (a quote may open inside
 * a word, and `\` escapes the next character). Each word is `key="value"` (either quote, the whole rest of the word,
 * `\n`, `\\`, `\"`, and `\'` read as the character and any other escaped character as itself), `key=value` (up to the
 * word's end, quotes and all), `noKey` or `no-key` (the key set to `0`), or a bare keyword, counted (`1`, then `2`). A
 * later key replaces an earlier one. Keys are case sensitive.
 *
 * A quote nothing closes makes ChordPro read nothing of the value; here it runs to the end of the value, so what the
 * writer meant is read, and [Word.unclosedQuote] says where it opens, for the editor to mark.
 */
internal object ChordProKeyValues {

    /** One word of a value read as attributes, see [wordsOf]. */
    class Word(
        /** The key it sets. */
        val key: String,
        /** What it sets the key to, or null for a keyword, which counts the key up. */
        val value: String?,
        /** Where it stands in the value it was read from. */
        val range: IntRange,
        /** Where a quote that nothing closes opens in it, in the value it was read from, or null. */
        val unclosedQuote: Int?,
    )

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
    fun read(value: String, defaultKey: String): Map<String, String> = wordsOf(value)?.let(::keyed) ?: mapOf(defaultKey to value.trim())

    /** [words] keyed: a later key replacing an earlier one, and a keyword counted. */
    fun keyed(words: List<Word>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        words.forEach { word ->
            // Perl counts a repeated keyword up; a key holding text counts from nothing, which only a value that is itself
            // a keyword's count ever reaches in practice.
            result[word.key] = word.value ?: ((result[word.key]?.toIntOrNull() ?: 0) + 1).toString()
        }
        return result
    }

    /**
     * The words of [value], each placed in [value], or null where [value] is no attributes. None at all where the value
     * ends in a lone backslash outside quotes, as `parse_line` then gives up on all of it.
     */
    fun wordsOf(value: String): List<Word>? {
        val start = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val trimmed = value.trim()
        if (!isKeyValues(trimmed)) return null
        return words(trimmed).map { word ->
            word(word.text, (word.range.first + start)..(word.range.last + start), word.unclosedQuote?.plus(start))
        }
    }

    private fun word(text: String, range: IntRange, unclosedQuote: Int?): Word {
        val quoted = quotedPair(text) ?: unclosedPair(text, unclosedQuote?.minus(range.first))
        val equals = text.indexOf('=')
        return when {
            quoted != null -> Word(quoted.first, quoted.second, range, unclosedQuote)
            equals >= 0 && equals < text.length - 1 -> Word(text.substring(0, equals), text.substring(equals + 1), range, unclosedQuote)
            text.length > 2 && text.startsWith("no") ->
                Word(text.substring(if (text.length > 3 && (text[2] == '-' || text[2] == '_')) 3 else 2), "0", range, unclosedQuote)
            else -> Word(text, null, range, unclosedQuote)
        }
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

    /** `key="value` with the quote at [quote] (in [word]) never closed: the key, and the rest of the word unescaped. */
    private fun unclosedPair(word: String, quote: Int?): Pair<String, String>? {
        if (quote == null || quote < 2 || word[quote - 1] != '=') return null
        return word.substring(0, quote - 1) to unescaped(word.substring(quote + 1))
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

    /** A word as [words] cuts it: as written, where it stands, and where a quote nothing closes opens in it. */
    private class WrittenWord(val text: String, val range: IntRange, val unclosedQuote: Int?)

    /**
     * Perl's `quotewords('\s+', 1, value)`: the words at whitespace outside quotes, quotes and backslashes kept. A quote
     * nothing closes runs to the end of the value. None at all where the value ends in a lone backslash outside quotes.
     */
    private fun words(value: String): List<WrittenWord> {
        val words = mutableListOf<WrittenWord>()
        val word = StringBuilder()
        var wordStart = 0
        var unclosedQuote: Int? = null
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char.isQuote()) {
                val close = closingQuote(value, index)
                if (close == null) unclosedQuote = index
                val end = close ?: value.lastIndex
                word.append(value, index, end + 1)
                index = end + 1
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
                words += WrittenWord(word.toString(), wordStart until index, unclosedQuote = null)
                while (index < value.length && value[index].isWhitespace()) index++
                word.clear()
                wordStart = index
            }
        }
        words += WrittenWord(word.toString(), wordStart until value.length, unclosedQuote)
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
