/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

/** The `w:` lines under a line of music. */
object AbcLyrics {

    /**
     * The syllables of [notes] (each sounding note's), one line per verse up to the last one sung here. Each verse writes two
     * characters or more for every note, so no more of them are written than take the tune past the length it is refused at.
     */
    internal fun lines(notes: List<List<MusicXmlScore.Lyric>>): List<String> {
        if (notes.isEmpty()) return emptyList()
        val byVerse = notes.map { note -> note.distinctBy { it.verse }.associateBy { it.verse } }
        val verses = verseOrder(byVerse.flatMapTo(linkedSetOf()) { it.keys }.toList())
        return verses.take(MusicXmlToAbc.MAX_TUNE_LENGTH / 2 / notes.size + 1).map { verse -> "w: " + line(byVerse.map { it[verse] }) }
    }

    /** The verses called [names], by their numbers where each is one, else in the order they are first sung. */
    fun verseOrder(names: List<String>) = if (names.all { it.toIntOrNull() != null }) names.sortedBy { it.toInt() } else names

    private fun line(syllables: List<MusicXmlScore.Lyric?>): String {
        var last: MusicXmlScore.Lyric? = null
        return syllables.joinToString(" ") { syllable ->
            if (syllable != null) {
                last = syllable
                syllable.text.map { character -> if (character == ' ') "~" else if (character in SYNTAX) "\\$character" else "$character" }.joinToString("") +
                    if (syllable.isWordEnd) "" else "-"
            } else {
                val held = last
                when {
                    held == null -> "*"
                    !held.isWordEnd -> "-"
                    held.isExtended -> "_"
                    else -> "*"
                }
            }
        }
    }

    private const val SYNTAX = "-_*|~\\$%"
}
