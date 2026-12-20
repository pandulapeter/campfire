/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The words of a song as they are sung, for a search through them. One walk over the file's lines rather than a parse of
 * the song, since it is asked about every song of a library at once, and the words need none of what the sections,
 * recalls, and transpositions cost.
 */
public object ChordProSungLines {

    /**
     * Every sung line of [text], in the order the file writes them and each with its whitespace closed up to single
     * spaces: the chords, annotations, marks, and markup taken out, so that a word a chord is written inside is one word.
     * Directives (comments and recalls among them), tabs, grids, and the blocks handed to another program (`abc`, `ly`,
     * `svg`, `textblock`) are left out, and so is a line of chords alone.
     */
    public fun of(text: String): List<String> = ChordProLineScanner.read(text).mapNotNull { line ->
        val isSung = line.directive == null && !line.isSourceComment && !line.isDelegated && line.trimmed.isNotEmpty() &&
            line.environment != ChordProVocabulary.TAB && line.environment != ChordProVocabulary.GRID
        if (isSung) ChordProParser.parseLyrics(line.raw).text.withSingleSpaces().ifEmpty { null } else null
    }.toList()

    private fun String.withSingleSpaces(): String {
        val words = StringBuilder(length)
        forEach { character ->
            if (!character.isWhitespace()) words.append(character) else if (words.isNotEmpty() && words.last() != ' ') words.append(' ')
        }
        return words.trimEnd().toString()
    }
}
