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
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where a directive's value names a groove, so that the editor can tell such a name from a section's or a grid's, which
 * the same word may be (`{x_campfire_backing: Riff}` beside `{x_campfire_over: Riff}`): the value of the
 * `{x_campfire_backing}` line (in its `{meta}` spelling too), the label of an `{x_campfire_start_of_groove}` line, and every
 * attribute the backing reader counts as a reference (an `x_campfire_backing` on any directive, the `backing` of an
 * `x_campfire_` one). Found by where the name is written, whether or not a groove answers to it.
 */
internal object GrooveNameHighlights {

    private const val CAMPFIRE_PREFIX = ChordProVocabulary.CUSTOM_PREFIX + "campfire_"

    /** The ranges of [value], the value of the directive [name] as written between its name and its closing brace. */
    fun rangesIn(name: String, value: String): List<IntRange> {
        // A selector's line (`{x_campfire_backing-guitar: …}`) is not part of the format, and no reader counts it.
        if (ChordProDirectives.hasSelectorSuffix(name)) return emptyList()
        val start = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return emptyList()
        val trimmed = value.trim()
        return when (name) {
            ChordProVocabulary.BACKING -> listOf(start until start + trimmed.length)
            ChordProVocabulary.META -> metaRangeIn(trimmed)?.let { listOf(start + it.first..start + it.last) }.orEmpty()
            ChordProVocabulary.GROOVE_START -> listOfNotNull(BackingStyleLines.nameRangeOf(trimmed, BackingStyleLines.LABEL)?.let { start + it.first..start + it.last })
            else -> ChordProEnvironments.attributesOf(value)
                .filter { it.value.isNotBlank() && (it.name == ChordProVocabulary.BACKING || (name.startsWith(CAMPFIRE_PREFIX) && it.name == ChordProVocabulary.OVER_BACKING)) }
                .map { it.end - 1 - it.value.length until it.end - 1 }
                .toList()
        }
    }

    /** The name a `{meta: x_campfire_backing …}` item holds after its key, in its [trimmed] value. */
    private fun metaRangeIn(trimmed: String): IntRange? {
        val keyEnd = trimmed.indexOf(' ').takeIf { it >= 0 } ?: return null
        if (!trimmed.substring(0, keyEnd).equals(ChordProVocabulary.BACKING, ignoreCase = true)) return null
        val nameStart = (keyEnd until trimmed.length).firstOrNull { !trimmed[it].isWhitespace() } ?: return null
        return nameStart until trimmed.length
    }
}
