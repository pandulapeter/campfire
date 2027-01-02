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

    private val LINE = Regex("""\s*\{\s*${ChordProVocabulary.REQUIRES}\s*[:\s]\s*([^}]*)\}\s*""", RegexOption.IGNORE_CASE)

    /** Whether [text] asks for a feature that is not [KNOWN_FEATURES]'s. */
    public fun needsNewerVersion(text: String): Boolean = ChordProVocabulary.mayHold(text, ChordProVocabulary.REQUIRES) &&
        text.lineSequence().any { line ->
            LINE.matchEntire(line)?.groupValues?.get(1)?.split(',').orEmpty().any { it.isNotBlank() && it.trim().lowercase() !in KNOWN_FEATURES }
        }
}
