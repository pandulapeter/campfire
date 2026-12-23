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

/** What the bare line under a plain text's title says by itself of being the artist's name. */
internal object ChordSheetArtistLine {

    /**
     * Whether [line] shows by its capitals that it is a name, whatever its length: two of its words at least and half of
     * them are capitalized, the last one too, and every other word is a short one ("Florence and the Machine", "Kispál és
     * a Borz"). A lyric taken for the artist would leave the song, so what may as well be sung is no name: a line in
     * capitals or in a script without them, one word (every line starts with a capital), an English "I", more than
     * [MAX_WORDS] words, or a line ending as a phrase does.
     */
    fun isName(line: String): Boolean {
        val words = line.split(spaces).filter { word -> word.any(Char::isLetter) }
        if (words.isEmpty() || words.size > MAX_WORDS || line.none(Char::isLowerCase) || ':' in line || line.last() in PHRASE_ENDS) return false
        if (ChordSheetTitles.isPageHeading(line)) return false
        val capitalized = words.filter { word -> word.first(Char::isLetter).isUpperCase() && !englishI.matches(word) }
        return words.last() in capitalized && capitalized.size >= 2 && capitalized.size * 2 >= words.size &&
            words.all { word -> word.first(Char::isLetter).isUpperCase() || word.count(Char::isLetter) < MIN_LONG_WORD }
    }

    /**
     * Whether [line] can be no artist's name, however short: a rule of dashes, an address, or a line naming the tuning or who
     * tabbed the song ([ChordSheetSiteDetails.isTuningOrTranscriber]).
     */
    fun isFurniture(line: String) = line.isNotEmpty() && line.none(Char::isLetterOrDigit) || address.containsMatchIn(line) || ChordSheetSiteDetails.isTuningOrTranscriber(line)

    private const val MAX_WORDS = 6
    private const val MIN_LONG_WORD = 4
    private const val PHRASE_ENDS = ",;?!"
    private val spaces = Regex("[\\s\\u00A0]+")
    private val address = Regex("https?://|\\bwww\\.|\\S@\\S+\\.\\S|\\S\\.(?:com|net|org|info)\\b", RegexOption.IGNORE_CASE)
    private val englishI = Regex("\\W*I(?:['\u2019]\\p{L}+)?\\W*")
}
