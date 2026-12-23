/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.SOURCE_COMMENT

/**
 * How the value of an `{image}` directive is split into its attributes, and which of them name a file.
 *
 * ChordPro writes `key=value` pairs separated by whitespace, a value holding whitespace quoted with `"` or `'`, and
 * still reads its older short form, whose first bare word is the file (`{image: score.png width=200}`). A bare word
 * that is a flag (`center`, `border`) is that flag; any other bare word after the file is no attribute at all. Inside
 * quotes a backslash escapes the character after it, as ChordPro reads it: `\n` is a line break, any other character
 * itself (`src="a\"b.png"`). Where ChordPro rejects or passes over a line, it is read generously instead: a quote nothing
 * closes runs to the end of the value, so a half-typed line is read rather than refused, and keys are read in any case
 * (`SRC=`).
 */
internal object ChordProImageDirectives {

    const val IMAGE = "image"
    const val SRC = "src"
    const val ID = "id"

    private val flags = setOf("center", "border")

    /**
     * One attribute as written. [key] is lowercase, or null for a bare word. [value] is the text between the quotes,
     * escapes read where [attributes] reads them, which [valueRange] spans in the value it was read from, and
     * [writtenRange] spans the value with its quotes.
     */
    class Attribute(
        val key: String?,
        val value: String,
        val valueRange: IntRange,
        val writtenRange: IntRange,
    )

    /** Whether [name] (lowercase) is an image directive, with a selector suffix (`image-piano`) or without. */
    fun isImageName(name: String) = name == IMAGE ||
        (ChordProDirectives.hasSelectorSuffix(name) && name.substringBeforeLast('-') == IMAGE)

    /**
     * Every attribute [value] writes, in order. Never throws, whatever it holds. Without [readsEscapes] a backslash is
     * text like any other and the first quote of a value's kind closes it, which is how the set of pictures a song keeps
     * reads it besides ([keptSourcesOn]).
     */
    fun attributes(value: String, readsEscapes: Boolean = true): List<Attribute> {
        val attributes = mutableListOf<Attribute>()
        var index = 0
        while (index < value.length) {
            while (index < value.length && value[index].isWhitespace()) index++
            if (index >= value.length) break
            if (value[index].isQuote) {
                val (range, written) = quoted(value, index, readsEscapes)
                attributes += Attribute(null, value.substring(range).unescaped(readsEscapes), range, written)
                index = written.last + 1
                continue
            }
            val keyStart = index
            while (index < value.length && !value[index].isWhitespace() && value[index] != '=') index++
            val word = value.substring(keyStart, index)
            if (index >= value.length || value[index] != '=') {
                attributes += Attribute(null, word, keyStart until index, keyStart until index)
                continue
            }
            index++
            if (index < value.length && value[index].isQuote) {
                val (range, written) = quoted(value, index, readsEscapes)
                attributes += Attribute(word.lowercase(), value.substring(range).unescaped(readsEscapes), range, written)
                index = written.last + 1
            } else {
                val valueStart = index
                while (index < value.length && !value[index].isWhitespace()) index++
                attributes += Attribute(word.lowercase(), value.substring(valueStart, index), valueStart until index, valueStart until index)
            }
        }
        return attributes
    }

    /**
     * The attributes that name a file: every `src=`, or where there is none, the first bare word that is not a flag
     * (the short form). Usually one; a file repeating `src=` names each.
     */
    fun sources(attributes: List<Attribute>): List<Attribute> = attributes.filter { it.key == SRC }.ifEmpty {
        listOfNotNull(attributes.firstOrNull { it.key == null && !it.isFlag })
    }

    /**
     * [attributes] as the model keeps them: keys lowercase, the first of a repeated key winning, a flag with an empty
     * value, and the short form's file as [SRC]. Other bare words are left out.
     */
    fun attributeMap(attributes: List<Attribute>): Map<String, String> {
        val legacySource = sources(attributes).firstOrNull()?.takeIf { it.key == null }
        val map = LinkedHashMap<String, String>()
        attributes.forEach { attribute ->
            val (key, value) = when {
                attribute === legacySource -> SRC to attribute.value
                attribute.key != null -> attribute.key to attribute.value
                attribute.isFlag -> attribute.value.lowercase() to ""
                else -> return@forEach
            }
            if (key !in map) map[key] = value
        }
        return map
    }

    /**
     * The files the image directive on [rawLine] names, or the `<img>` tags on any other line
     * ([ChordProImageTags.sourcesOn]), read as generously as a line can be: a directive's as [sourcesOn] reads them,
     * and with escapes read as the song view draws them besides, so that a picture is kept whichever of the two its
     * file name was written for. This decides which pictures a song keeps.
     */
    fun keptSourcesOn(rawLine: String): Set<String> =
        (sourcesOn(rawLine) + sourcesOn(rawLine, readsEscapes = true)).ifEmpty { ChordProImageTags.sourcesOn(rawLine) }.mapTo(mutableSetOf()) { it.value }

    /**
     * The file attributes of the image directive on [rawLine], their ranges moved onto [rawLine], read as generously as
     * a line can be: in any environment, with a selector suffix, and behind the `#` of a source comment. Empty for any
     * other line. A line the parser does not draw still counts: a picture must not be deleted because its line was
     * commented out for a moment, or sits where another program reads it. Escapes are read only with [readsEscapes].
     */
    fun sourcesOn(rawLine: String, readsEscapes: Boolean = false): List<Attribute> {
        var start = 0
        while (start < rawLine.length && (rawLine[start].isWhitespace() || rawLine.startsWith(SOURCE_COMMENT, start))) start++
        if (start >= rawLine.length || rawLine[start] != '{') return emptyList()
        val directiveLine = rawLine.substring(start).trimEnd()
        val directive = ChordProDirectives.matchDirective(directiveLine) ?: return emptyList()
        if (!isImageName(directive.name)) return emptyList()
        val valueStart = ChordProDirectives.directiveValueStart(directiveLine) ?: return emptyList()
        val offset = start + valueStart
        return sources(attributes(directiveLine.substring(valueStart, directiveLine.length - 1), readsEscapes))
            .filter { it.value.isNotEmpty() }
            .map { Attribute(it.key, it.value, it.valueRange.shift(offset), it.writtenRange.shift(offset)) }
    }

    /** [value] as an attribute value: bare where it can be, else quoted with a quote it does not hold. */
    fun written(value: String): String {
        val needsQuotes = value.isEmpty() || value.any { it.isWhitespace() || it == '=' || it.isQuote }
        if (!needsQuotes) return value
        val quote = if ('"' in value) '\'' else '"'
        return "$quote$value$quote"
    }

    /**
     * The content of the quote opening at [start] and the quote with its quotes, a backslash escaping the character after
     * it where [readsEscapes]; one nothing closes runs to the end.
     */
    private fun quoted(value: String, start: Int, readsEscapes: Boolean): Pair<IntRange, IntRange> {
        var close = start + 1
        while (close < value.length && value[close] != value[start]) close += if (readsEscapes && value[close] == '\\') 2 else 1
        return if (close >= value.length) (start + 1 until value.length) to (start until value.length) else (start + 1 until close) to (start..close)
    }

    /** This quoted text with ChordPro's escapes read where [readsEscapes]: `\n` a line break, any other character itself. */
    private fun String.unescaped(readsEscapes: Boolean): String {
        if (!readsEscapes || '\\' !in this) return this
        val result = StringBuilder(length)
        var index = 0
        while (index < length) {
            if (this[index] == '\\' && index + 1 < length) {
                result.append(if (this[index + 1] == 'n') '\n' else this[index + 1])
                index += 2
            } else {
                result.append(this[index++])
            }
        }
        return result.toString()
    }

    private val Attribute.isFlag get() = key == null && value.lowercase() in flags

    private val Char.isQuote get() = this == '"' || this == '\''

    private fun IntRange.shift(offset: Int) = (first + offset)..(last + offset)
}
