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

    /** The syllables of [notes] (each sounding note's), one line per verse up to the last one sung here. */
    internal fun lines(notes: List<List<MusicXmlScore.Lyric>>): List<String> {
        val verses = verseOrder(notes.flatMap { note -> note.map { it.verse } }.distinct())
        return verses.map { verse -> "w: " + line(notes.map { note -> note.firstOrNull { it.verse == verse } }) }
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
