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
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ACCIDENTALS

/**
 * Reads a `{key}` value: whether it names a key, the key's name alone among what else the value says about it, and the
 * note a transposition or a change of notation rewrites in it, everything written after the note kept.
 */
internal object ChordProKeyNames {

    /** See `SongKeys.nameOf`. */
    fun nameOf(key: String): String {
        val text = key.trim()
        if (!isKey(text)) return text
        var end = noteEnd(text)
        while (true) {
            val word = wordAfter(text, end) ?: return text.substring(0, end)
            // An accidental apart from its note ("F #m"): the note alone would name another key.
            if (text[word.first] in ACCIDENTAL_SIGNS) return text
            if (!isNameWord(text.wordAt(word))) return text.substring(0, end)
            end = word.last + 1
        }
    }

    /**
     * [rename] applied to a key: a chord name is renamed whole, and of a key saying more (`G major`, `Bb-Dur`, `Sol mayor`,
     * `D dorian`, `Dm (capo 2)`) the note it starts with, the rest kept. Anything else is handed to [rename] as it is,
     * which leaves what is not a chord name alone.
     *
     * A note [ownNoteOf] reads says which note it is in every notation, so only a transposition rewrites it, with
     * [moveNote], which is given the note in the standard notation; null leaves it as it is written. So is a Latin note
     * moved, written in Latin again ([ChordProLatinKeys]), which a change of notation renames as it does a chord.
     */
    fun renameKey(key: String, moveNote: ((String) -> String)? = null, rename: (String) -> String): String {
        if (moveNote != null) ChordProLatinKeys.moved(key, moveNote)?.let { return it }
        ownNoteOf(key)?.let { note -> return if (moveNote == null) key else note.movedIn(key, moveNote) }
        val length = spelledOutNoteLength(key) ?: noteEnd(key).takeIf { end -> !isNote(key) && isNote(key.substring(0, end)) } ?: return rename(key)
        return rename(key.substring(0, length)) + key.substring(length)
    }

    /** See `SongKeys.standardNameOf`. */
    fun inStandardLetters(key: String): String {
        val name = nameOf(key)
        ChordProLatinKeys.standardOf(name)?.let { return it }
        val note = ownNoteOf(name) ?: return name
        val rest = name.substring(note.end)
        return (note.standard ?: return name) + (if (note.isLowercase && rest.isEmpty()) "m" else "") + rest
    }

    /**
     * The note [key] starts with where the key is written so that it is the same note in every notation, and null where it
     * starts with a plain one: a note in small letters before the word naming its mode (`a-moll`, `g major`), whose case
     * is no minor of its own, a Central European name (`Esz-dúr`, `Fis`), and an accidental written apart (`B flat major`,
     * `F #m`). A name that is a word too (`As written`) is read only alone or before `dur` or `moll`.
     */
    private fun ownNoteOf(key: String): OwnNote? {
        val end = noteEnd(key)
        val written = key.substring(0, end)
        val isLowercase = written.firstOrNull()?.isLowerCase() ?: return null
        val letter = written.first().uppercaseChar().takeIf { it in 'A'..'H' } ?: return null
        val standardLetter = if (letter == 'H') 'B' else letter
        val next = wordAfter(key, end)
        if (end == 1 && next != null) {
            accidentalApart(key, next)?.let { (sign, signEnd) -> return OwnNote("$standardLetter$sign", signEnd, isLowercase, isGerman = false) }
        }
        val word = next?.let { key.wordAt(it) }
        val isGerman = word in germanKeyWords
        centralEuropeanAccidental(letter, written.substring(1).lowercase())?.let { sign ->
            return if (isGerman || end == key.length) OwnNote("$letter$sign", end, isLowercase, isGerman) else null
        }
        val isPlain = end == 1 || end == 2 && written[1] in ACCIDENTALS
        if (!isPlain || !isLowercase || word == null || !isNameWord(word)) return null
        // A `b-moll` is B flat minor to its German writer and B minor to the standard notation, and nothing in it tells which.
        val standard = if (isGerman && written == "b") null else standardLetter + written.substring(1)
        return OwnNote(standard, end, isLowercase, isGerman)
    }

    /**
     * A note [ownNoteOf] read, [standard] in the standard notation or null where it could be two, up to [end] of its key.
     * [isGerman] is whether the mode is named in German or Hungarian, which name B natural `h`.
     */
    private class OwnNote(val standard: String?, val end: Int, val isLowercase: Boolean, val isGerman: Boolean) {

        /** [key] with this note moved by [move], as it is where the note stays the same one, so that its spelling does too. */
        fun movedIn(key: String, move: (String) -> String): String {
            val moved = standard?.let(move)?.takeIf { it != standard } ?: return key
            val written = when {
                !isLowercase -> moved
                isGerman && moved == "B" -> "h"
                else -> moved.replaceFirstChar(Char::lowercaseChar)
            }
            return written + key.substring(end)
        }
    }

    /** The sign of the accidental written apart at [word] of [key], and where it ends, or null where the word is none. */
    fun accidentalApart(key: String, word: IntRange): Pair<Char, Int>? {
        key[word.first].takeIf { it in ACCIDENTAL_SIGNS }?.let { return (if (it == '♭') 'b' else '#') to word.first + 1 }
        val name = key.wordAt(word)
        return when {
            name == "b" || flatWordStarts.any(name::startsWith) -> 'b'
            sharpWordStarts.any(name::startsWith) -> '#'
            else -> null
        }?.let { it to word.last + 1 }
    }

    /** The sign [suffix] of a Central European note name adds to [letter]; not to B and H, whose flat differs by language. */
    private fun centralEuropeanAccidental(letter: Char, suffix: String): Char? = when {
        letter == 'B' || letter == 'H' -> null
        suffix == "is" || suffix == "isz" -> '#'
        suffix == "es" || suffix == "esz" -> 'b'
        (suffix == "s" || suffix == "sz") && (letter == 'A' || letter == 'E') -> 'b'
        else -> null
    }

    /**
     * Whether [key] names a key at all, however much is written after its note: it has to start with a chord name
     * (`F#m`, `a`, `Lam`) or a note in the Central European spelling (`Esz`, `fisz`, `Fis`), ended by whitespace, a
     * dash or a parenthesis, so that `D dorian`, `Dm (capo 2)`, `Bb-Dur`, `a-moll` and `Esz-dúr` are keys and `S` and
     * `capo 2` are not.
     */
    fun isKey(key: String): Boolean {
        val text = key.trim()
        val note = text.substring(0, noteEnd(text))
        return isNote(note) || centralEuropeanNote.matches(note)
    }

    /** See `ChordProTransposer.typedKey`. */
    fun typedKey(key: String, isLowercaseMinor: Boolean): String {
        val text = key.trim()
        val capitalized = text.replaceFirstChar(Char::uppercaseChar)
        return when {
            !isKey(capitalized) -> text
            isLowercaseMinor && isKey(text) && spelledOutNoteLength(capitalized) == null -> text
            else -> capitalized
        }
    }

    /** The word a key spelled out in words names its mode with, in lowercase: `minor` for `A minor`, `moll` for `a-moll`. */
    fun keyWordOf(suffix: String) = suffix.trimStart { it.isWhitespace() || it == '-' }.lowercase()

    /**
     * The length of the note a key spelled out in words starts with, the word written together with it or not (`Gmajor`),
     * or null for a key that is not one. The note has to start with a capital, in the standard notation or the Latin one.
     */
    private fun spelledOutNoteLength(key: String): Int? {
        val letterLength = if (key.firstOrNull() in 'A'..'H') 1 else ChordProChordNames.latinNoteLength(key) ?: return null
        val noteLength = if (key.getOrNull(letterLength)?.let { it in ACCIDENTALS } == true) letterLength + 1 else letterLength
        return noteLength.takeIf { keyWordOf(key.substring(noteLength)) in keyWords }
    }

    /** Whether [name] is a chord name where its place says it is one, as a key's does: a small or a Latin one too. */
    private fun isNote(name: String) = ChordProChordNames.isChordName(name) ||
        ChordProChordNames.lowercaseMinorExpanded(name) != null ||
        ChordProChordNames.latinExpanded(name, isLowercaseRead = true) != null

    /** Where the note a trimmed [key] starts with ends, see [isKey]. */
    fun noteEnd(key: String) = (1 until key.length).firstOrNull { key[it].isWhitespace() || key[it] == '-' || key[it] == '(' } ?: key.length

    /** Where the next word of [key] from [end] on stands, empty where a sign or a number is next, or null at its end. */
    fun wordAfter(key: String, end: Int): IntRange? {
        val start = (end until key.length).firstOrNull { !key[it].isWhitespace() && key[it] != '-' } ?: return null
        return start until ((start until key.length).firstOrNull { !key[it].isLetter() } ?: key.length)
    }

    fun String.wordAt(range: IntRange) = substring(range).lowercase()

    private fun isNameWord(word: String) = word in keyWords || word == "m" || word == "b" || nameWordStarts.any(word::startsWith) ||
        flatWordStarts.any(word::startsWith) || sharpWordStarts.any(word::startsWith)

    /** A note as a German or Hungarian chart names it: `B`, `H`, `Fis`, `Es`, `As`, `Cisz`, `Esz`, in either case. */
    private val centralEuropeanNote = Regex("[a-h]((is|es|s)z?)?", RegexOption.IGNORE_CASE)

    private val germanKeyWords = setOf("dur", "dúr", "moll")

    val keyWords = germanKeyWords + setOf("major", "minor", "maj", "min", "mayor", "menor", "majeur", "mineur", "maggiore", "minore")

    /** The accidentals but for the `b` a word may start with, which [isNameWord] knows alone. */
    private const val ACCIDENTAL_SIGNS = "#♯♭"

    /** How an accidental spelled out starts, in the languages of the app (`B flat`, `Si bemol`, `F sharp`, `Fa diesis`). */
    private val flatWordStarts = listOf("flat", "bem", "bém")
    private val sharpWordStarts = listOf("sharp", "dies", "dièse", "sosten", "susten")

    /**
     * How the other words that are part of a key's name start, in the languages of the app: the modes and scales, and
     * major and minor in other scripts. What none of them starts is said about the key.
     */
    private val nameWordStarts = listOf(
        "dor", "dór", "phr", "fry", "fri", "fríg", "lyd", "lid", "líd", "mix", "misolid", "miks", "aeo", "eol", "eól", "éol", "äol", "loc", "lok", "ion",
        "jon", "jón", "harmon", "melod", "natur", "pent", "blues", "domin", "modal",
        "μείζ", "ελάσσ", "ματζ", "μινό", "маж", "мін", "мин", "мол", "дур", "מז", "מינ", "ماژ", "مین",
    )
}
