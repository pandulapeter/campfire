/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where a directive's value names a groove, so that the editor can tell such a name from a section's or a grid's, which
 * the same word may be (`{x_campfire_groove: Riff}` beside `{x_campfire_over: Riff}`): the value of every
 * `{x_campfire_groove}` line, the song's or a section's, and the label of an `{x_campfire_start_of_groove}` line. Found
 * by where the name is written, whether or not a groove answers to it. A selector's line (`{x_campfire_groove-guitar: …}`)
 * has another name, so it is none: it is not part of the format, and no reader counts it.
 */
internal object GrooveNameHighlights {

    /** The ranges of [value], the value of the directive [name] as written between its name and its closing brace. */
    fun rangesIn(name: String, value: String): List<IntRange> {
        val start = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return emptyList()
        val trimmed = value.trim()
        return when (name) {
            ChordProVocabulary.GROOVE -> listOf(start until start + trimmed.length)
            ChordProVocabulary.GROOVE_START -> listOfNotNull(BackingStyleLines.nameRangeOf(trimmed)?.let { start + it.first..start + it.last })
            else -> emptyList()
        }
    }
}
