/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * What a song asks of the version reading it: `{x_campfire_requires: <feature>[, …]}`, written by a later version whose
 * song holds something the ones before it read as nothing. Such a song is read, played, and edited as ever, its other
 * lines kept as they are; only the user is told to update, as they are of a backing style's `requires`
 * ([com.pandulapeter.campfire.chordpro.backing.BackingStyle.needsNewerVersion]).
 */
public object ChordProRequirements {

    /** The features this version knows, none so far: a version that adds one names it here and writes it in the songs using it. */
    public val KNOWN_FEATURES: Set<String> = emptySet()

    /** Whether [text] asks for a feature that is not [KNOWN_FEATURES]'s. */
    public fun needsNewerVersion(text: String): Boolean = ChordProVocabulary.mayHold(text, ChordProVocabulary.REQUIRES) &&
        text.lineSequence().any { line ->
            featuresOf(line).orEmpty().split(',').any { it.isNotBlank() && it.trim().lowercase() !in KNOWN_FEATURES }
        }

    /** What [line] asks for, null where it is no such line. Taken apart by hand, since a pattern tries every split of a long run of spaces. */
    private fun featuresOf(line: String): String? {
        val directive = line.trim()
        if (!directive.startsWith('{') || directive.indexOf('}') != directive.lastIndex) return null
        val content = directive.substring(1, directive.lastIndex).trimStart()
        if (!content.startsWith(ChordProVocabulary.REQUIRES, ignoreCase = true)) return null
        val value = content.substring(ChordProVocabulary.REQUIRES.length)
        return if (value.firstOrNull()?.let { it == ':' || it.isWhitespace() } == true) value.trimStart().removePrefix(":") else null
    }
}
