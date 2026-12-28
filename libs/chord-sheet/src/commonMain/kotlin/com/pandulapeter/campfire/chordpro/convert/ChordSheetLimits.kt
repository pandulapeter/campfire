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
 * How much text is read as one sheet. A conversion judges a sheet as a whole, so all of it is held at once, up to a few
 * hundred bytes for each of its words and lines, which a text well within a file's own limit has too many of.
 *
 * The limits are what a desktop heap of 256 MB was measured to take whatever shape the text has, assumed to be what the
 * smallest Android devices give an app asking for a large one. A book of songs at the limit, about 2,100 of them with their
 * chords over the words, took less than 192 MB, which leaves room for the app itself.
 */
public object ChordSheetLimits {

    /** Whether [text] has more lines, directives, and bracketed chords than ChordPro is parsed with, however few bytes they take. */
    public fun hasTooManyMarks(text: String): Boolean = text.count { it == '\n' || it == '[' || it == '{' } > MAX_MARKS

    /** Throws a [ChordSheetTooLargeException] where [text] [hasTooManyMarks]. */
    public fun requireReadable(text: String) {
        if (hasTooManyMarks(text)) throw ChordSheetTooLargeException()
    }

    /** Whether [text] is more than [ChordSheet.ofPlainText] lays out: ChordPro, which is kept as it is, is held to its marks alone. */
    public fun isTooLong(text: String): Boolean =
        hasTooManyMarks(text) || (text.length > MAX_CHARACTERS || piecesOf(text) > MAX_PIECES || text.lineSequence().any { it.length > MAX_LINE_LENGTH }) && !ChordSheetConverter.isWritten(text)

    internal fun requireFits(text: String) {
        if (isTooLong(text)) throw ChordSheetTooLargeException()
    }

    /** The same for the lines of a document, whose text is never kept as it is. */
    internal fun requireFits(sheet: ChordSheet) {
        val pieces = sheet.pages.sumOf { page -> page.lines.sumOf { line -> 1 + wordsIn(line.spans.asSequence().flatMap { it.text.asSequence() }) } }
        if (pieces > MAX_PIECES) throw ChordSheetTooLargeException()
    }

    /** The words of [text] and its line breaks. */
    private fun piecesOf(text: String) = wordsIn(text.asSequence()) + text.count { it == '\n' }

    private fun wordsIn(characters: Sequence<Char>): Int {
        var words = 0
        var isInWord = false
        for (character in characters) {
            val isBlank = character.isWhitespace()
            if (!isBlank && !isInWord) words++
            isInWord = !isBlank
        }
        return words
    }

    private const val MAX_MARKS = 1_000_000
    private const val MAX_PIECES = 550_000
    private const val MAX_CHARACTERS = 3 shl 20

    /** A row is read as several lists of its words at once, so one endless line takes more than as many words on lines of their own. */
    private const val MAX_LINE_LENGTH = 1 shl 19
}

/** Thrown where a sheet is longer than [ChordSheetLimits] allows, before anything is held of it. */
public class ChordSheetTooLargeException : RuntimeException("The chord sheet is too long to convert")
