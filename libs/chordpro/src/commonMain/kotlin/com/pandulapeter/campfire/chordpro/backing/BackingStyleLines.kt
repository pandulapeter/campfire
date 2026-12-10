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
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GROOVE_END
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GROOVE_START
import kotlin.math.roundToInt

/**
 * The `{x_campfire_start_of_groove: label="…" time="3/4"}` line opening a backing style, read and written. Its value is
 * attributes, their values quoted or bare as ChordPro writes them, or a name written as no attributes
 * (`{x_campfire_start_of_groove: Driving rock}`); an attribute but `label`, `time`, and `swing` (a later version's), and a bare word among them, is kept as
 * written when the line is rewritten. Only reading takes bare values: every value written is quoted. `swing` is the
 * share of a triplet's delay the off-beat is moved by, a decimal from 0 to 1 ([BackingStyle.swing] in hundredths),
 * written only where the style swings; one that is no such number reads as straight.
 */
internal object BackingStyleLines {

    /** The attribute a groove's start line names it by, as ChordPro names a section. */
    const val LABEL = "label"

    /** The line closing a groove block, which every writer writes. */
    const val END_LINE = "{$GROOVE_END}"

    private const val TIME = "time"
    private const val SWING = "swing"
    private const val REQUIRES = "requires"

    /** What a style line says: its name, its meter, and every other attribute as written, in order. */
    class Header(val name: String, val beats: Int, val unit: Int, val swing: Int, val otherAttributes: List<String>)

    /** An item of a style line's value: an attribute, or a bare word among them, whose [name] is null. */
    class Attribute(val name: String?, val value: String, val written: String, val start: Int)

    fun read(value: String?): Header {
        val trimmed = value?.trim().orEmpty()
        val attributes = attributesOf(trimmed, LABEL)
            ?: return Header(trimmed, BackingStyle.DEFAULT_BEATS, BackingStyle.DEFAULT_UNIT, BackingStyle.STRAIGHT, emptyList())
        val time = ChordProTime.parse(attributes.firstOrNull { it.name == TIME }?.value)
        return Header(
            name = attributes.firstOrNull { it.name == LABEL }?.value?.trim().orEmpty(),
            beats = time?.first ?: BackingStyle.DEFAULT_BEATS,
            unit = time?.second ?: BackingStyle.DEFAULT_UNIT,
            swing = swingOf(attributes.firstOrNull { it.name == SWING }?.value),
            otherAttributes = attributes.filter { it.name != LABEL && it.name != TIME && it.name != SWING }.map { it.written },
        )
    }

    /**
     * Where the `time` attribute [read] takes the meter from stands in the style line's [value] (an index range of
     * [value] itself, untrimmed), and whether it names a meter [ChordProTime] reads; null where the line names none.
     */
    fun timeAttributeOf(value: String): Pair<IntRange, Boolean>? {
        val offset = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val time = attributesOf(value.trim(), LABEL)?.firstOrNull { it.name == TIME } ?: return null
        return (offset + time.start until offset + time.start + time.written.length) to (ChordProTime.parse(time.value) != null)
    }

    /**
     * Where the name stands in a [trimmed] value read as a style line's is (a groove's start line, whose name is its
     * [LABEL], an `{x_campfire_over}`, whose is its `name`), [nameAttribute] being the attribute holding it: what is
     * between that attribute's quotes, or the whole of a value that is no attributes; null where it names nothing.
     */
    fun nameRangeOf(trimmed: String, nameAttribute: String): IntRange? {
        val attributes = attributesOf(trimmed, nameAttribute) ?: return trimmed.indices.takeUnless { it.isEmpty() }
        val name = attributes.firstOrNull { it.name == nameAttribute }?.takeIf { it.value.isNotBlank() } ?: return null
        var valueStart = name.written.indexOf('=') + 1
        while (name.written[valueStart].isWhitespace()) valueStart++
        if (name.written[valueStart] == '"' || name.written[valueStart] == '\'') valueStart++
        return name.start + valueStart until name.start + valueStart + name.value.length
    }

    /** The line opening [style], already normalized, its other [BackingStyle.attributes] after the ones it reads. */
    fun write(style: BackingStyle): String = line(
        listOfNotNull(
            labelAttribute(style.name),
            "$TIME=\"${style.beats}/${style.unit}\"",
            style.swing.takeIf { it != BackingStyle.STRAIGHT }?.let { "$SWING=\"${swingText(it)}\"" },
        ) + style.attributes,
    )

    /**
     * The features the `requires` item among a style line's other [attributes] names, comma-separated, in order, each
     * trimmed and lowercased; none where it has no such item.
     */
    fun requiredFeaturesOf(attributes: List<String>): List<String> = attributes.flatMap { written ->
        val key = written.substringBefore('=', missingDelimiterValue = "").trim().lowercase()
        if (key != REQUIRES) return@flatMap emptyList()
        written.substringAfter('=').trim().trim('"', '\'').split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    }

    /**
     * Where the `requires` attribute stands in the style line's [value] (an index range of [value] itself, untrimmed), and
     * whether it names a feature this version does not know; null where the line names none.
     */
    fun requiresAttributeOf(value: String): Pair<IntRange, Boolean>? {
        val offset = value.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val requires = attributesOf(value.trim(), LABEL)?.firstOrNull { it.name == REQUIRES } ?: return null
        val isUnknown = requiredFeaturesOf(listOf(requires.written)).any { it !in BackingStyle.KNOWN_FEATURES }
        return (offset + requires.start until offset + requires.start + requires.written.length) to isUnknown
    }

    /** The hundredths a `swing` [value] names (a decimal from 0 to 1, rounded), or straight where it names none. */
    private fun swingOf(value: String?): Int {
        val share = value?.trim()?.takeIf { text -> text.isNotEmpty() && text.all { it.isDigit() || it == '.' } }?.toDoubleOrNull()
        return share?.takeIf { it <= 1.0 }?.let { (it * BackingStyle.MAX_SWING).roundToInt() } ?: BackingStyle.STRAIGHT
    }

    /** [swing] hundredths as the decimal the attribute holds (`0.6`, `0.35`, `1`), written the same on every platform. */
    private fun swingText(swing: Int) = when {
        swing >= BackingStyle.MAX_SWING -> "1"
        else -> "0." + swing.toString().padStart(2, '0').trimEnd('0')
    }

    /**
     * The style line [value] was read from, named [name], already normalized: its `label` attribute rewritten where it
     * stands (first where it has none), every other attribute kept as written, in order; a value of no attributes, which
     * is the name alone, becomes the `label` attribute.
     */
    fun renamed(value: String?, name: String): String {
        val attributes = attributesOf(value?.trim().orEmpty(), LABEL) ?: return line(listOf(labelAttribute(name)))
        val written = attributes.map { if (it.name == LABEL) labelAttribute(name) else it.written }
        return line(if (attributes.any { it.name == LABEL }) written else listOf(labelAttribute(name)) + written)
    }

    private fun labelAttribute(name: String) = "$LABEL=" + if ('"' in name) "'$name'" else "\"$name\""

    private fun line(attributes: List<String>) = attributes.joinToString(" ", prefix = "{$GROOVE_START: ", postfix = "}")

    /**
     * The attributes [value] is written as, as ChordPro writes them: each a name, an `=`, and a value in either quotes or
     * bare up to the next whitespace, whitespace between them, and any other run of non-whitespace a bare word among them.
     * Null, which makes the whole value a name, unless every item is a quoted attribute standing apart or one of them is
     * the [nameAttribute] (a groove's `label`, an `{x_campfire_over}`'s `name`): so a name such as `6=8 feel` or
     * `Rock = Pop` stays a name. Names are lowercased; walked by hand, since a regex of a repeated group is matched
     * recursively by the JVM's engine.
     */
    fun attributesOf(value: String, nameAttribute: String): List<Attribute>? {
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
        return items.takeIf { isStrict || it.any { attribute -> attribute.name == nameAttribute } }
    }
}
