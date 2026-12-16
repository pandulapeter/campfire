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

import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner

/**
 * One attribute ([key]) of a block's own `x_campfire_*` directive ([name]), written: a tab's `play`, a tune's
 * `instrument`. Any other attribute such a line writes is a later version's, and is kept by every edit.
 *
 * @param valueOn What a line says of the attribute, as a writer writes it, or null where it says nothing that counts.
 */
internal class AttributeLines(
    private val name: String,
    private val key: String,
    private val valueOn: (ChordProLineScanner.ScannedLine) -> String?,
) {

    fun isOne(line: ChordProLineScanner.ScannedLine) = !line.isSourceComment && line.directive?.name == name

    /**
     * Has the block whose directive lines are [directives] say [value]: its first line saying something of it rewritten
     * (else its first such line), or a new one written at the line [insertAt], the attribute taken off every other one.
     * Null says nothing: it is taken off them all. A line left with no attribute is taken out.
     */
    fun write(edit: BackingEdit, directives: List<ChordProLineScanner.ScannedLine>, value: String?, insertAt: Int) {
        val lines = directives.filter(::isOne)
        val kept = if (value == null) null else lines.firstOrNull { valueOn(it) != null } ?: lines.firstOrNull()
        lines.filter { it != kept && (it.directive?.value?.let(::holdsKey) == true || otherAttributesOf(it).isEmpty()) }
            .forEach { edit.replace(it, lineOf(it, value = null)) }
        when {
            value == null -> Unit
            kept == null -> edit.insert(insertAt, listOfNotNull(lineOf(null, value)))
            valueOn(kept) != value -> edit.replace(kept, lineOf(kept, value))
        }
    }

    /** The attributes [line] writes besides [key], as written, in order. */
    private fun otherAttributesOf(line: ChordProLineScanner.ScannedLine) =
        line.directive?.value?.trim()?.let(BackingStyleLines::attributesOf).orEmpty().filter { it.name != key }.map { it.written }

    /** Whether a line saying [value] writes [key], as an attribute or as its whole value. */
    private fun holdsKey(value: String) = ChordProKeyValues.read(value, key)[key] != null

    /** The line in place of [line] (null for a new one), its indentation and other attributes kept; null where it would say nothing. */
    private fun lineOf(line: ChordProLineScanner.ScannedLine?, value: String?): String? {
        val attributes = listOfNotNull(value?.let { "$key=\"$it\"" }) + line?.let(::otherAttributesOf).orEmpty()
        if (attributes.isEmpty()) return null
        return line?.raw?.takeWhile { it.isWhitespace() }.orEmpty() + "{$name: ${attributes.joinToString(" ")}}"
    }
}
