/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.language

/**
 * The blocks of the European alphabets past Armenian, as inclusive ranges in ascending order: Georgian, Cyrillic
 * Extended-C with Georgian Extended, the phonetic extensions with Latin Extended Additional and Greek Extended, General
 * Punctuation, Latin Extended-C, Georgian Supplement, Cyrillic Extended-A and -B, and Latin Extended-D and -E. Everything
 * below U+0590 (Basic Latin through Armenian, the combining diacriticals among them) counts as well.
 *
 * Left out on purpose: fullwidth Latin, drawn an em wide among CJK characters, and the symbol blocks past General
 * Punctuation, whose emoji (`♀`) are joined into sequences of a script of their own.
 */
private val europeanAlphabetRanges = intArrayOf(
    0x10A0, 0x10FF, 0x1C80, 0x1CBF, 0x1D00, 0x1FFF, 0x2000, 0x206F, 0x2C60, 0x2C7F, 0x2D00, 0x2D2F,
    0x2DE0, 0x2DFF, 0xA640, 0xA69F, 0xA720, 0xA7FF, 0xAB30, 0xAB6F,
)

/**
 * Whether [codePoint] is of Latin, Greek, Cyrillic, Armenian, or Georgian (their extensions included), or the
 * punctuation and spaces they are written with: alphabets of narrow letters a glyph each, in which no letter is a
 * syllable drawn as one wide glyph and no joiner shapes a word. Every other script (Indic, Southeast Asian, East Asian,
 * Hebrew, Arabic) and emoji answer false.
 *
 * It answers how a script is drawn, not which language a text is in: a decomposed letter counts by its base letter,
 * since the combining diacriticals are below U+0590.
 */
public fun isEuropeanAlphabet(codePoint: Int): Boolean {
    if (codePoint < 0x0590) return true
    for (index in europeanAlphabetRanges.indices step 2) {
        if (codePoint < europeanAlphabetRanges[index]) return false
        if (codePoint <= europeanAlphabetRanges[index + 1]) return true
    }
    return false
}
