/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.grid.GridSectionLabels.quoted
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The `{x_campfire_bars}` line, read and written. Its value is read as a style line's is ([BackingStyleLines]): quoted
 * attributes (`name="Intro" backing="folk"`), else the whole value is the name; any other attribute is kept as written
 * when the line is written again.
 */
internal object SungOverDirectives {

    private const val NAME = ChordProVocabulary.BARS_NAME
    private const val BACKING = ChordProVocabulary.BARS_BACKING

    /** What the directive says: the name, trimmed, and the groove as a writer writes a style's name, or null for none. */
    class Value(val name: String, val groove: String?)

    /** What a directive's [value] says, or null where it names nothing. */
    fun read(value: String?): Value? {
        val trimmed = value?.trim().orEmpty()
        val attributes = BackingStyleLines.attributesOf(trimmed)
        val name = if (attributes == null) trimmed else attributes.firstOrNull { it.name == NAME }?.value?.trim().orEmpty()
        if (name.isEmpty()) return null
        val groove = attributes?.firstOrNull { it.name == BACKING }?.value?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        return Value(name = name, groove = groove)
    }

    /**
     * The directive naming [name] with [groove] (none where null or blank), in place of one whose value was [value] (null
     * for a new one): every other attribute it wrote kept, in order. A name alone that reads back as itself is the plain
     * value (`{x_campfire_bars: Intro}`); anything more is quoted attributes.
     */
    fun lineOf(name: String, groove: String?, value: String? = null): String {
        val cleanName = ChordProDirectiveValues.name(name).orEmpty()
        val cleanGroove = groove?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val others = value?.trim()?.let(BackingStyleLines::attributesOf).orEmpty().filter { it.name != NAME && it.name != BACKING }.map { it.written }
        val isPlain = cleanGroove == null && others.isEmpty() && BackingStyleLines.attributesOf(cleanName) == null && '"' !in cleanName
        val written = if (isPlain) {
            cleanName
        } else {
            (listOf("$NAME=" + quoted(cleanName)) + listOfNotNull(cleanGroove?.let { "$BACKING=" + quoted(it) }) + others).joinToString(" ")
        }
        return "{${ChordProVocabulary.BARS}: $written}"
    }

    /** Whether [name], a directive's, names [candidate], a grid's or a section's name: any case, trimmed. */
    fun matches(name: String, candidate: String?) = candidate != null && name.trim().equals(candidate.trim(), ignoreCase = true)
}
