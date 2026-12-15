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
 * A key as Persian pages name it, by the solfège syllables in the Persian script, a sharp or a flat as a word, and the
 * mode after it (`لا مینور`, `فا دیز ماژور`), or by a letter with the mode in Persian (`A مینور`), read as the standard
 * chord name a file keeps (`Am`, `F#`). Only a key label's value is read so, since a syllable such as «می» is an
 * ordinary word on its own.
 */
internal object ChordSheetPersianKeys {

    /** The standard name of the key [value] names in Persian; null for any other value. */
    fun standard(value: String): String? {
        val match = persianKey.matchEntire(ChordSheetPersianText.folded(value.trim())) ?: return null
        val (letter, symbol, word, mode) = match.destructured
        val root = syllables[letter] ?: letter
        val sign = when (symbol.ifEmpty { word }) {
            SHARP, "#", "\u266f" -> "#"
            FLAT, "b", "\u266d" -> "b"
            else -> ""
        }
        return root + sign + if (mode == MINOR) "m" else ""
    }

    private const val SHARP = "دیز"
    private const val FLAT = "بمل"
    private const val MINOR = "مینور"
    private const val MAJOR = "ماژور"

    /** Do, re, mi, fa, sol, la, and si, with the spellings of re and sol pages also write. */
    private val syllables = mapOf(
        "دو" to "C",
        "ر" to "D",
        "ره" to "D",
        "ری" to "D",
        "می" to "E",
        "فا" to "F",
        "سل" to "G",
        "سول" to "G",
        "لا" to "A",
        "سی" to "B",
    )

    private val persianKey = Regex(
        "^(" + (syllables.keys.sortedByDescending { it.length } + listOf("[A-G]")).joinToString("|") + ")" +
            "(?:\\s*([#b\u266f\u266d])|\\s+($SHARP|$FLAT))?\\s+($MINOR|$MAJOR)$",
    )
}
