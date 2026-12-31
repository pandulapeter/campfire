/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

/**
 * The code page of a file in another script than the Latin one (Cyrillic, Greek, Hebrew, or Arabic), or null for a file that
 * is Latin or too short to tell. Decided in two steps:
 *
 * - **Whether it is Latin.** A Latin word of accented letters alone is a held vowel ("Ôôôô", "l[C]áá") or one of a few short
 *   words ("šíří"), however often it is sung, so it takes [MIN_WORDS] different words of nothing but letters above ASCII, each
 *   of [MIN_LETTERS] different ones, among them one on a byte the Latin code pages have a consonant on ([LATIN_CONSONANTS]),
 *   which every other script has common letters on. More such letters have to be in words of nothing else than in words with
 *   ASCII ones, too. A file of a few words stays with the Latin code pages.
 * - **Which script it is**: the one whose languages write the file's bytes the most often ([ScriptLetters.rarityOf]).
 */
internal fun ByteArray.scriptCodePage(): CodePage? {
    var alone = 0
    var amongAscii = 0
    val words = mutableSetOf<String>()
    val counts = IntArray(0x100)
    var index = 0
    while (index < size) {
        val start = index
        var letters = 0
        while (index < size && isLetterByte(index)) {
            val value = this[index++].toInt() and 0xFF
            if (value >= 0x80) letters++
            counts[value]++
        }
        when {
            index == start -> counts[this[index++].toInt() and 0xFF]++
            letters < index - start -> amongAscii += letters
            else -> {
                alone += letters
                if (words.size < MIN_WORDS) caselessWord(start, index).takeIf { it.isOfAnotherScript() }?.let { words += it }
            }
        }
    }
    if (alone <= amongAscii || words.size < MIN_WORDS) return null
    return CodePage.entries.minBy { codePage ->
        codePage.script?.let { script -> (0x80..0xFF).sumOf { value -> counts[value].toLong() * script.rarityOf(value) } } ?: Long.MAX_VALUE
    }
}

/** The bytes from [start] until [end], a character each, a capital of a Latin code page as its small letter. */
private fun ByteArray.caselessWord(start: Int, end: Int) = buildString(end - start) {
    for (index in start until end) append(((this@caselessWord[index].toInt() and 0xFF) or 0x20).toChar())
}

private fun String.isOfAnotherScript() = any { it in LATIN_CONSONANTS } && toSet().size >= MIN_LETTERS

/** `ç`, `ð` or `đ`, `ñ` or `ń`, and `þ` or `ţ`: the bytes that are a consonant in Windows-1252, Windows-1250, and ISO-8859-2 alike. */
private const val LATIN_CONSONANTS = "\u00E7\u00F0\u00F1\u00FE"
private const val MIN_LETTERS = 3
private const val MIN_WORDS = 2
