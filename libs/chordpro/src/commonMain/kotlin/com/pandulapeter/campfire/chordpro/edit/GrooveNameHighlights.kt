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
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where a directive's value names a groove, so that the editor can tell such a name from a section's or a grid's, which
 * the same word may be (`{x_campfire_backing: Riff}` beside `{x_campfire_over: Riff}`): the value of the
 * `{x_campfire_backing}` line (in its `{meta}` spelling too), the name of an `{x_campfire_groove}` line, and every
 * attribute the backing reader counts as a reference (an `x_campfire_backing` on any directive, the `backing` of an
 * `x_campfire_` one). Found by where the name is written, whether or not a groove answers to it.
 */
internal object GrooveNameHighlights {

    private const val CAMPFIRE_PREFIX = ChordProVocabulary.CUSTOM_PREFIX + "campfire_"
    private const val GROOVE_NAME = "name"

    /** The ranges of [value], the value of the directive [name] as written between its name and its closing brace. */
    fun rangesIn(name: String, value: String): List<IntRange> {
        val start = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return emptyList()
        val trimmed = value.trim()
        return when (name) {
            ChordProVocabulary.BACKING -> listOf(start until start + trimmed.length)
            ChordProVocabulary.META -> metaRangeIn(trimmed)?.let { listOf(start + it.first..start + it.last) }.orEmpty()
            ChordProVocabulary.GROOVE -> listOfNotNull(grooveRangeIn(trimmed)?.let { start + it.first..start + it.last })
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

    /** The name of a groove line's [trimmed] value: its `name` attribute's value, or the whole of a value that is no attributes. */
    private fun grooveRangeIn(trimmed: String): IntRange? {
        val attributes = BackingStyleLines.attributesOf(trimmed) ?: return trimmed.indices
        val name = attributes.firstOrNull { it.name == GROOVE_NAME }?.takeIf { it.value.isNotBlank() } ?: return null
        var valueStart = name.written.indexOf('=') + 1
        while (name.written[valueStart].isWhitespace()) valueStart++
        if (name.written[valueStart] == '"' || name.written[valueStart] == '\'') valueStart++
        return name.start + valueStart until name.start + valueStart + name.value.length
    }
}
