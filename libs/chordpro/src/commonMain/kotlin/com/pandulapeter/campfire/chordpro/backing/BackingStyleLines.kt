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
 * their values quoted or bare as ChordPro writes them, or a name written as no attributes (`{x_campfire_style: Driving
 * rock}`); an attribute but `name` and `time` (a later `part="chorus"`), and a bare word among them, is kept as written
 * when the line is rewritten. Only reading takes bare values: every value written is quoted.
 */
internal object BackingStyleLines {

    private const val NAME = "name"
    private const val TIME = "time"

    /** What a style line says: its name, its meter, and every other attribute as written, in order. */
    class Header(val name: String, val beats: Int, val unit: Int, val otherAttributes: List<String>)

    /** An item of a style line's value: an attribute, or a bare word among them, whose [name] is null. */
    private class Attribute(val name: String?, val value: String, val written: String, val start: Int)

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

    /**
     * Where the `time` attribute [read] takes the meter from stands in the style line's [value] (an index range of
     * [value] itself, untrimmed), and whether it names a meter [ChordProTime] reads; null where the line names none.
     */
    fun timeAttributeOf(value: String): Pair<IntRange, Boolean>? {
        val offset = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val time = attributesOf(value.trim())?.firstOrNull { it.name == TIME } ?: return null
        return (offset + time.start until offset + time.start + time.written.length) to (ChordProTime.parse(time.value) != null)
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
     * The attributes [value] is written as, as ChordPro writes them: each a name, an `=`, and a value in either quotes or
     * bare up to the next whitespace, whitespace between them, and any other run of non-whitespace a bare word among them.
     * Null, which makes the whole value a name, unless every item is a quoted attribute standing apart (the one reading
     * there was before bare values) or one of them is a `name`: so a name such as `6=8 feel` or `Rock = Pop` stays a name.
     * Names are lowercased; walked by hand, since a regex of a repeated group is matched recursively by the JVM's engine.
     */
    private fun attributesOf(value: String): List<Attribute>? {
        if (value.isEmpty()) return null
        val items = mutableListOf<Attribute>()
        var isStrict = true
        var index = 0
        while (index < value.length) {
            if (index > 0 && !value[index - 1].isWhitespace()) isStrict = false
            val start = index
            while (index < value.length && (value[index].isLetterOrDigit() || value[index] == '_' || value[index] == '-')) index++
            val keyEnd = index
            while (index < value.length && value[index].isWhitespace()) index++
            if (keyEnd == start || value.getOrNull(index) != '=') {
                index = start
                while (index < value.length && !value[index].isWhitespace()) index++
                items += Attribute(name = null, value = "", written = value.substring(start, index), start = start)
                isStrict = false
            } else {
                index++
                while (index < value.length && value[index].isWhitespace()) index++
                val quote = value.getOrNull(index)?.takeIf { it == '"' || it == '\'' }
                val close = quote?.let { value.indexOf(it, index + 1) }?.takeIf { it >= 0 }
                val end = when {
                    close != null -> close + 1
                    quote != null -> value.length
                    else -> (index until value.length).firstOrNull { value[it].isWhitespace() } ?: value.length
                }
                val attributeValue = when {
                    close != null -> value.substring(index + 1, close)
                    quote != null -> value.substring(index + 1)
                    else -> value.substring(index, end)
                }
                items += Attribute(name = value.substring(start, keyEnd).lowercase(), value = attributeValue, written = value.substring(start, end), start = start)
                if (close == null) isStrict = false
                index = end
            }
            while (index < value.length && value[index].isWhitespace()) index++
        }
        return items.takeIf { isStrict || it.any { attribute -> attribute.name == NAME } }
    }
}
