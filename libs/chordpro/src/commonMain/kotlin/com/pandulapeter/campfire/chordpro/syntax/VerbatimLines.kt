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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments.TEXTBLOCK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ABC

/** The lines of a song's environments handed to another program, each numbered by the environment it stands in; one holding no line numbers nothing. */
internal class VerbatimLines {

    private var tunes = 0
    private var blocks = 0

    /** What the start of the environment that is open says of its picture, see [ChordProLine.Verbatim.options]. */
    var options: Map<String, String> = emptyMap()

    /** [text], a line of [environment], the first of it where [isFirst]: a text block's is prose, the others' another program's notation. */
    fun lineOf(text: String, environment: String?, selector: String?, isFirst: Boolean, marks: List<LyricMark>): ChordProLine {
        if (environment == null || environment == TEXTBLOCK) return ChordProLine.Lyrics(text = text, chords = emptyList())
        if (isFirst) {
            blocks++
            if (environment == ABC) tunes++
        }
        return ChordProLine.Verbatim(
            text = text,
            environment = environment,
            selector = selector,
            tune = if (environment == ABC) tunes - 1 else null,
            block = blocks - 1,
            options = options,
            marks = marks,
        )
    }
}
