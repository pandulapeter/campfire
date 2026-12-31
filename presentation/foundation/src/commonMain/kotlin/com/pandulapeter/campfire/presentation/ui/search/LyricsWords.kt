/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.search

/**
 * Calls [onWord] with the start and the end of each word of [line]: a run of letters, digits, and the marks written on
 * them, with the apostrophes and hyphens inside it, which the search's folding drops (`don't` is found by `dont`, as in
 * a title). Anything else sets two words apart. A run without a letter or a digit is no word.
 */
internal inline fun forEachWord(line: String, onWord: (start: Int, end: Int) -> Unit) {
    var start = -1
    var hasLetter = false
    for (index in 0..line.length) {
        val character = if (index < line.length) line[index] else ' '
        val isLetter = character.isWordLetter()
        if (isLetter || character.isInsideWord()) {
            if (start < 0) {
                start = index
                hasLetter = false
            }
            hasLetter = hasLetter || isLetter
        } else if (start >= 0) {
            if (hasLetter) onWord(start, index)
            start = -1
        }
    }
}

/**
 * The words of [line] folded by [normalize], the search's own folding, and appended to [into] with a space between any
 * two, the words already there included. [normalize] is only called for a word it could change more than the case of:
 * nearly every word of nearly every library is ASCII, and the call is most of what folding one costs.
 */
internal fun appendFoldedWords(line: String, into: StringBuilder, normalize: (String) -> String) = forEachWord(line) { start, end ->
    if (into.isNotEmpty()) into.append(' ')
    val length = into.length
    if (isAscii(line, start, end)) {
        for (index in start until end) {
            val character = line[index]
            if (character.isAsciiLetterOrDigit()) into.append(if (character in 'A'..'Z') character + ('a' - 'A') else character)
        }
    } else {
        into.append(normalize(line.substring(start, end)))
    }
    // A word of nothing but what the folding drops leaves no gap behind.
    if (into.length == length && length > 0) into.setLength(length - 1)
}

/**
 * Whether a word may start or end beside this letter without a space: Chinese, Japanese, Thai, Lao, Khmer, and Burmese
 * write none between words, so in them every letter counts as the start of one.
 */
internal fun Char.isOfUnspacedScript() = this >= '\u0E00' && when (this) {
    in '\u0E00'..'\u0EFF', in '\u1000'..'\u109F', in '\u1780'..'\u17FF', in '\u3040'..'\u30FF', in '\u3400'..'\u9FFF' -> true
    else -> false
}

private fun isAscii(text: String, start: Int, end: Int): Boolean {
    for (index in start until end) if (text[index] >= '\u0080') return false
    return true
}

private fun Char.isAsciiLetterOrDigit() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

/** The same characters the search's folding keeps (`NormalizeSearchTextUseCase`). */
private fun Char.isWordLetter() = if (this < '\u0080') {
    isAsciiLetterOrDigit()
} else {
    // The modifier apostrophe is a letter to Unicode and an apostrophe to the search.
    this != '\u02BC' && isLetterOrDigit() || when (category) {
        CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK -> true
        else -> false
    }
}

/** The straight, typographic, and modifier apostrophes, the hyphens, the soft hyphen, the joiners, and the Hebrew geresh and gershayim. */
private fun Char.isInsideWord() = when (this) {
    '\'', '-', '`', '\u00B4', '\u02BC', '\u2018', '\u2019', '\u2010', '\u2011', '\u00AD', '\u200C', '\u200D', '\u05F3', '\u05F4' -> true
    else -> false
}
