/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_STYLE

/**
 * The `{x_campfire_style: name="…" time="3/4"}` line opening a backing style, read and written. Its value is attributes,
 * or a name written as no attributes (`{x_campfire_style: Driving rock}`); an attribute but `name` and `time` (a later
 * `part="chorus"`) is kept as written when the line is rewritten.
 */
internal object BackingStyleLines {

    private const val NAME = "name"
    private const val TIME = "time"

    /** What a style line says: its name, its meter, and every other attribute as written, in order. */
    class Header(val name: String, val beats: Int, val unit: Int, val otherAttributes: List<String>)

    private class Attribute(val name: String, val value: String, val written: String)

    fun read(value: String?): Header {
        val trimmed = value?.trim().orEmpty()
        val attributes = attributesOf(trimmed) ?: return Header(trimmed, BackingStyle.DEFAULT_BEATS, BackingStyle.DEFAULT_UNIT, emptyList())
        val time = ChordProTime.parse(attributes.firstOrNull { it.name == TIME }?.value)
        return Header(
            name = attributes.firstOrNull { it.name == NAME }?.value?.trim().orEmpty(),
            beats = time?.first ?: BackingStyle.DEFAULT_BEATS,
            unit = time?.second ?: BackingStyle.DEFAULT_UNIT,
            otherAttributes = attributes.filter { it.name != NAME && it.name != TIME }.map { it.written },
        )
    }

    /** The line opening [style], already normalized, in place of the one [written] was read from, if any. */
    fun write(style: BackingStyle, written: Header?): String =
        line(listOf(nameAttribute(style.name), "$TIME=\"${style.beats}/${style.unit}\"") + written?.otherAttributes.orEmpty())

    /**
     * The style line [value] was read from, named [name], already normalized: its `name` attribute rewritten where it
     * stands (first where it has none), every other attribute kept as written, in order; a value of no attributes, which
     * is the name alone, becomes the `name` attribute.
     */
    fun renamed(value: String?, name: String): String {
        val attributes = attributesOf(value?.trim().orEmpty()) ?: return line(listOf(nameAttribute(name)))
        val written = attributes.map { if (it.name == NAME) nameAttribute(name) else it.written }
        return line(if (attributes.any { it.name == NAME }) written else listOf(nameAttribute(name)) + written)
    }

    private fun nameAttribute(name: String) = "$NAME=" + if ('"' in name) "'$name'" else "\"$name\""

    private fun line(attributes: List<String>) = attributes.joinToString(" ", prefix = "{$BACKING_STYLE: ", postfix = "}")

    /**
     * The attributes [value] is written as, each a name, an `=`, and a value in either quotes, whitespace between them;
     * null where it is anything else, which is then a name. Names are lowercased; walked by hand, since a regex of a
     * repeated group is matched recursively by the JVM's engine.
     */
    private fun attributesOf(value: String): List<Attribute>? {
        if (value.isEmpty()) return null
        val attributes = mutableListOf<Attribute>()
        var index = 0
        while (index < value.length) {
            val start = index
            while (index < value.length && (value[index].isLetterOrDigit() || value[index] == '_' || value[index] == '-')) index++
            if (index == start) return null
            val name = value.substring(start, index).lowercase()
            while (index < value.length && value[index].isWhitespace()) index++
            if (value.getOrNull(index) != '=') return null
            index++
            while (index < value.length && value[index].isWhitespace()) index++
            val quote = value.getOrNull(index)?.takeIf { it == '"' || it == '\'' } ?: return null
            val end = value.indexOf(quote, index + 1).takeIf { it >= 0 } ?: return null
            attributes += Attribute(name = name, value = value.substring(index + 1, end), written = value.substring(start, end + 1))
            index = end + 1
            if (index < value.length && !value[index].isWhitespace()) return null
            while (index < value.length && value[index].isWhitespace()) index++
        }
        return attributes
    }
}
