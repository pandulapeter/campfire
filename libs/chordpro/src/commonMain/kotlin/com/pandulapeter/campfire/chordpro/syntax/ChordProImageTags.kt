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

import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives.Attribute

/**
 * The files the `<img src=…>` tags of a line name, read and written in the text itself, for whoever keeps, moves, or
 * renames a song's pictures. Read on any line, as generously as [ChordProImageDirectives.sourcesOn] reads a directive.
 */
internal object ChordProImageTags {

    private const val OPENING = "<img"

    /** Whether [text] may hold a tag, a cheap answer that spares the many lines without one the reading. */
    fun mayHold(text: String) = '<' in text && text.contains(OPENING, ignoreCase = true)

    /** Every tag of [line] with where it starts. */
    private fun tagsOn(line: String): List<Pair<Int, ChordProMarkup.Tag>> {
        if (!mayHold(line)) return emptyList()
        val tags = mutableListOf<Pair<Int, ChordProMarkup.Tag>>()
        var start = line.indexOf(OPENING, ignoreCase = true)
        while (start >= 0) {
            val tag = ChordProMarkup.tagAt(line, start)?.takeIf { it.name == ChordProMarkup.IMAGE }
            if (tag != null) tags += start to tag
            start = line.indexOf(OPENING, startIndex = start + (tag?.length ?: OPENING.length), ignoreCase = true)
        }
        return tags
    }

    /** Where the tags of [line] stand, in order. */
    fun rangesOn(line: String): List<IntRange> = tagsOn(line).map { (start, tag) -> start until start + tag.length }

    /** The file attributes of the tags on [line], in order, their ranges in it. */
    fun sourcesOn(line: String): List<Attribute> = tagsOn(line).flatMap { (_, tag) -> sourcesOf(line, tag) }

    private fun sourcesOf(line: String, tag: ChordProMarkup.Tag) = tag.attributes?.attributes.orEmpty()
        .filter { it.name == ChordProImageDirectives.SRC && it.value.isNotBlank() }
        .map { attribute ->
            val end = attribute.valueStart + attribute.value.length
            val isQuoted = line[attribute.valueStart - 1].let { it == '"' || it == '\'' }
            // The value alone, without the spaces a quoted one may stand in, since that is what is looked up.
            val value = attribute.value.trim()
            val start = line.indexOf(value, attribute.valueStart)
            Attribute(
                key = attribute.name,
                value = value,
                valueRange = start until start + value.length,
                writtenRange = if (isQuoted) attribute.valueStart - 1..end else attribute.valueStart until end,
            )
        }

    /** [value] as the value of a tag's attribute, quoted where the tag would end in it or be read as another. */
    fun written(value: String): String =
        if (value.endsWith('/') || value.any { it == '<' || it == '>' }) "\"$value\"" else ChordProImageDirectives.written(value)

    /** [line] without the tags that name [source], every other character as written; null where none does. */
    fun withoutTagsNaming(line: String, source: String): String? {
        val named = tagsOn(line).filter { (_, tag) -> sourcesOf(line, tag).any { it.value == source } }
        if (named.isEmpty()) return null
        val kept = StringBuilder(line)
        named.asReversed().forEach { (start, tag) -> kept.deleteRange(start, start + tag.length) }
        return kept.toString()
    }

    /**
     * [lines] with those a tag naming a file goes on over (each ending in a backslash) as the one line they are read as, for
     * an edit that rewrites it. The same list where there is none.
     */
    fun withSplitTagsJoined(lines: List<String>): List<String> {
        if (lines.none { it.endsWith(ChordProContinuations.MARKER) && mayHold(it) }) return lines
        val result = mutableListOf<String>()
        var index = 0
        while (index < lines.size) {
            val written = lines.subList(index, index + ChordProContinuations.lineCountAt(lines, index))
            val joined = ChordProContinuations.joined(written)
            if (written.size > 1 && sourcesOn(joined).size > written.sumOf { sourcesOn(it).size }) result += joined else result += written
            index += written.size
        }
        return result
    }
}
