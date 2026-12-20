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

/** Tells the name of the key a `{key}` value starts with from what else the value says about it. */
internal object ChordProKeyNames {

    /** See `SongKeys.nameOf`. */
    fun nameOf(key: String): String {
        val text = key.trim()
        if (!ChordProChordRewriter.isKey(text)) return text
        var end = ChordProChordRewriter.keyNoteEnd(text)
        while (true) {
            val start = (end until text.length).firstOrNull { !text[it].isWhitespace() && text[it] != '-' } ?: return text.substring(0, end)
            // An accidental apart from its note ("F #m"): the note alone would name another key.
            if (text[start] in ACCIDENTAL_SIGNS) return text
            val wordEnd = (start until text.length).firstOrNull { !text[it].isLetter() } ?: text.length
            if (!isNameWord(text.substring(start, wordEnd).lowercase())) return text.substring(0, end)
            end = wordEnd
        }
    }

    private fun isNameWord(word: String) = word in ChordProChordRewriter.keyWords || word == "m" || word == "b" || nameWordStarts.any(word::startsWith)

    /** The accidentals but for the `b` a word may start with, which [isNameWord] knows alone. */
    private const val ACCIDENTAL_SIGNS = "#♯♭"

    /**
     * How the other words that are part of a key's name start, in the languages of the app: the modes and scales, an
     * accidental spelled out (`B flat`), and major and minor in other scripts. What none of them starts is said about the key.
     */
    private val nameWordStarts = listOf(
        "dor", "dór", "phr", "fry", "fri", "fríg", "lyd", "lid", "líd", "mix", "misolid", "miks", "aeo", "eol", "eól", "éol", "äol", "loc", "lok", "ion",
        "jon", "jón", "harmon", "melod", "natur", "pent", "blues", "domin", "modal",
        "flat", "sharp", "bem", "bém", "dies", "dièse", "sosten",
        "μείζ", "ελάσσ", "ματζ", "μινό", "маж", "мін", "мин", "мол", "дур", "מז", "מינ", "ماژ", "مین",
    )
}
