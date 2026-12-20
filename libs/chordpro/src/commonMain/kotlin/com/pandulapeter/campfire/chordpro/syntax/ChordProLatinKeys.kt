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

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyNames.wordAt

/**
 * A `{key}` whose note is written in Latin (`Re mayor`, `Sol (cejilla 2)`, `Mi bemol mayor`, `Lam`), which a transposition
 * moves in Latin, so that a file keeps the key in the notation it was written in: the syllable in the case it was written
 * in, an accidental written as a word written as a word of the same language, and everything after the note as it was.
 */
internal object ChordProLatinKeys {

    /** [key] with its Latin note moved by [move], which is given it in the standard notation; null where it has none. */
    fun moved(key: String, move: (String) -> String): String? {
        val note = noteOf(key) ?: return null
        val moved = move(note.standard).takeIf { it != note.standard } ?: return key
        val latin = ChordProNotation.toLatin(moved)
        val syllable = latin.substring(0, ChordProChordNames.latinNoteLength(latin) ?: return key)
        val written = key.substring(0, note.syllableLength)
        val cased = when {
            written.length > 1 && written.all { !it.isLetter() || it.isUpperCase() } -> syllable.uppercase()
            written.first().isLowerCase() -> syllable.lowercase()
            else -> syllable
        }
        val rest = latin.substring(syllable.length)
        val sign = rest.firstOrNull()?.takeIf { it == '#' || it == 'b' }
        val word = note.accidentalWord
        val spelled = if (sign == null || word == null) {
            cased + rest
        } else {
            cased + key.substring(note.syllableLength, note.wordStart) + wordFor(word, isFlat = sign == 'b') + rest.substring(1)
        }
        return spelled + key.substring(note.end)
    }

    /** [key] by its note in the standard notation and the rest as written (`D mayor` for `Re mayor`), or null where its note is no Latin one. */
    fun standardOf(key: String): String? = noteOf(key)?.let { note -> note.standard + key.substring(note.end) }

    private fun noteOf(key: String): LatinNote? {
        val end = ChordProKeyNames.noteEnd(key)
        val written = key.substring(0, end)
        val title = written.lowercase().replaceFirstChar(Char::uppercaseChar)
        val syllableLength = ChordProChordNames.latinNoteLength(title) ?: return null
        val standard = ChordProChordNames.latinExpanded(written, isLowercaseRead = true) ?: return null
        if (syllableLength == written.length) {
            val word = ChordProKeyNames.wordAfter(key, end)
            val apart = word?.let { ChordProKeyNames.accidentalApart(key, it) }
            if (word != null && apart != null) {
                // A lone `b` is the sign written apart, not a word of any language.
                val isWord = key[word.first].isLetter() && key.wordAt(word) != "b"
                return LatinNote(standard + apart.first, syllableLength, apart.second, word.first, if (isWord) key.substring(word) else null)
            }
        }
        return LatinNote(standard, syllableLength, end, end, accidentalWord = null)
    }

    /**
     * A Latin note read from a key: [standard] in the standard notation, its syllable [syllableLength] long, the note
     * ending at [end], and the accidental written apart as [accidentalWord] at [wordStart], as written, or null.
     */
    private class LatinNote(val standard: String, val syllableLength: Int, val end: Int, val wordStart: Int, val accidentalWord: String?)

    /** The word for a flat or a sharp in the language and the case of [word], which names one of them. */
    private fun wordFor(word: String, isFlat: Boolean): String {
        val lowercase = word.lowercase()
        val pair = accidentalWords.firstOrNull { (flat, sharp) -> lowercase.startsWith(flat) || lowercase.startsWith(sharp) } ?: accidentalWords.last()
        if (lowercase.startsWith(if (isFlat) pair.first else pair.second)) return word
        val other = if (isFlat) pair.first else pair.second
        return if (word.first().isUpperCase()) other.replaceFirstChar(Char::uppercaseChar) else other
    }

    /** The flat and the sharp of each language a Latin key is written in, the longer spellings before those they start with. */
    private val accidentalWords = listOf(
        "bemolle" to "diesis",
        "bémol" to "dièse",
        "bemol" to "sostenido",
        "bemol" to "sustenido",
        "flat" to "sharp",
    )
}
