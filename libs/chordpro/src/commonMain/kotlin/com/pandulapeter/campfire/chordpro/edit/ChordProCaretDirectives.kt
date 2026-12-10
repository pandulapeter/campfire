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
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * The backing directive (and `{time}`) a caret stands on, read part by part where the line is written, for an editor that
 * offers what each part may hold: the editor's Shortcuts. The names are read as the parser reads them,
 * `{meta: x_campfire_backing …}` among them; a line is read alone, so one continued over several (a trailing backslash)
 * is none.
 */
public object ChordProCaretDirectives {

    /**
     * What a directive line is: [GROOVE] a groove's start line, [TRACK] and [FILL] a track's and a fill's line (whose
     * values are read alike).
     */
    public enum class Kind { BACKING, GROOVE, TRACK, FILL, GRID_START, SUNG_OVER, TIME }

    /**
     * A part of a directive's value, from [start] to [end] (offsets into the whole text, [end] exclusive): an attribute's
     * value by its [name] (between its quotes, or bare), or the value's own part where [name] is null: the groove a
     * `{x_campfire_backing}` names, a `{time}`'s meter, a groove's or a sung-over line's plain name, a grid's plain label,
     * or a track's steps (up to its `;`).
     *
     * @param opening What a value written into it must be preceded by while it is empty: `: ` after a directive written
     *   with no value (`{time}`), a space after `{meta: x_campfire_backing`; else nothing.
     * @param isQuoted Whether a quote closes it, which a caret moved past the value goes past too.
     */
    public data class Part(val name: String?, val start: Int, val end: Int, val opening: String = "", val isQuoted: Boolean = false) {

        /** Whether a caret at [offset] is in it, its edges included. */
        public fun holds(offset: Int): Boolean = offset in start..end
    }

    /**
     * A directive line of one of the [Kind]s: the written line [line], from [lineStart] to [lineEnd] (exclusive, its line
     * break not included), its directive name as written ([writtenName], `sog`), its value as written
     * ([value], trimmed, empty for none), its [parts], and where its closing brace stands ([closingBrace]).
     */
    public data class Directive(
        val kind: Kind,
        val line: Int,
        val lineStart: Int,
        val lineEnd: Int,
        val writtenName: String,
        val value: String,
        val parts: List<Part>,
        val closingBrace: Int,
    ) {

        /** The part named [name], or the value's own part where [name] is null. */
        public fun part(name: String?): Part? = parts.firstOrNull { it.name == name }

        /** The part a caret at [offset] stands in, an attribute before the value's own. */
        public fun partAt(offset: Int): Part? = parts.firstOrNull { it.name != null && it.holds(offset) } ?: parts.firstOrNull { it.name == null && it.holds(offset) }
    }

    /** The directive of the line [caret] stands on, or null where that line is no directive of the [Kind]s. */
    public fun at(text: String, caret: Int): Directive? {
        val offset = caret.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', offset - 1) + 1
        return onLine(text, lineStart)
    }

    /** The directive of the line starting at [lineStart], as [at] reads it. */
    public fun onLine(text: String, lineStart: Int): Directive? {
        val lineEnd = text.indexOf('\n', lineStart).takeIf { it >= 0 } ?: text.length
        val raw = text.substring(lineStart, lineEnd).trimEnd('\r')
        val indent = raw.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val trimmed = raw.trim()
        val directive = ChordProDirectives.matchDirective(trimmed) ?: return null
        val kind = kindOf(directive) ?: return null
        val nameStart = (1 until trimmed.length).first { !trimmed[it].isWhitespace() }
        var nameEnd = nameStart
        while (nameEnd < trimmed.length && trimmed[nameEnd] != ':' && trimmed[nameEnd] != '}' && !trimmed[nameEnd].isWhitespace()) nameEnd++
        val origin = lineStart + indent
        val closing = origin + trimmed.length - 1
        val valueStart = ChordProDirectives.directiveValueStart(trimmed)
        val parts = if (valueStart == null) {
            listOf(Part(null, closing, closing, opening = ": "))
        } else {
            val untrimmed = trimmed.substring(valueStart, trimmed.length - 1)
            val leading = untrimmed.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: untrimmed.length
            val value = untrimmed.trim()
            partsOf(kind, directive.name, value, origin + valueStart + leading, closing)
        }
        var line = 0
        for (index in 0 until lineStart) if (text[index] == '\n') line++
        return Directive(kind, line, lineStart, lineEnd, trimmed.substring(nameStart, nameEnd), directive.value.orEmpty(), parts, closing)
    }

    private fun kindOf(directive: ChordProDirectives.Directive): Kind? = when (directive.name) {
        ChordProVocabulary.BACKING -> Kind.BACKING
        ChordProVocabulary.GROOVE_START -> Kind.GROOVE
        ChordProVocabulary.BACKING_TRACK -> Kind.TRACK
        ChordProVocabulary.BACKING_FILL -> Kind.FILL
        ChordProVocabulary.OVER -> Kind.SUNG_OVER
        ChordProVocabulary.TIME -> Kind.TIME
        ChordProVocabulary.META -> Kind.BACKING.takeIf { isBackingMeta(directive.value.orEmpty()) }
        else -> Kind.GRID_START.takeIf { ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase() == ChordProVocabulary.GRID }
    }

    private fun isBackingMeta(value: String) =
        value.startsWith(ChordProVocabulary.BACKING, ignoreCase = true) && value.getOrNull(ChordProVocabulary.BACKING.length)?.isWhitespace() != false

    /** The parts of the trimmed [value] starting at [start] in the text, its line's closing brace at [closing]. */
    private fun partsOf(kind: Kind, name: String, value: String, start: Int, closing: Int): List<Part> = when (kind) {
        Kind.BACKING -> listOf(
            if (name == ChordProVocabulary.META) {
                val key = ChordProVocabulary.BACKING.length
                val rest = value.substring(key)
                val skipped = rest.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 }
                if (skipped == null) Part(null, start + key, start + key, opening = " ") else Part(null, start + key + skipped, start + value.length)
            } else {
                Part(null, start, start + value.length)
            },
        )
        Kind.TIME -> listOf(Part(null, start, start + value.length))
        Kind.TRACK, Kind.FILL -> {
            val layout = BackingTrackLayout.of(value)
            if (layout == null) {
                emptyList()
            } else {
                val stepsEnd = layout.attributes ?: value.length
                val stepsStart = (layout.headerEnd + 1 until stepsEnd).firstOrNull { !value[it].isWhitespace() } ?: stepsEnd
                val trimmedEnd = (stepsStart until stepsEnd).lastOrNull { !value[it].isWhitespace() }?.plus(1) ?: stepsStart
                listOf(Part(null, start + stepsStart, start + trimmedEnd))
            }
        }
        Kind.GROOVE, Kind.SUNG_OVER -> if (value.isEmpty()) {
            listOf(Part(null, closing, closing))
        } else if (BackingStyleLines.attributesOf(value, if (kind == Kind.GROOVE) BackingStyleLines.LABEL else ChordProVocabulary.OVER_NAME) == null) {
            listOf(Part(null, start, start + value.length))
        } else {
            attributeParts(value, start)
        }
        Kind.GRID_START -> when {
            value.isEmpty() -> emptyList()
            isAllAttributes(value) -> attributeParts(value, start)
            else -> GridShapes.labelOf(value)?.takeIf { value.endsWith(it) }?.let { listOf(Part(null, start + value.length - it.length, start + value.length)) }.orEmpty()
        }
    }

    /** Whether every item of a start line's [value] is an attribute, bare values (`label=Intro`) too, as ChordPro reads them. */
    private fun isAllAttributes(value: String) = itemsOf(value).all { it.key != null }

    private fun attributeParts(value: String, start: Int) = itemsOf(value).mapNotNull { item ->
        item.key?.let { Part(it, start + item.valueStart, start + item.valueEnd, isQuoted = item.isQuoted) }
    }

    /** One whitespace-separated item of a value: `key=value` (either quote, or bare), else a bare word ([key] null). */
    private class Item(val key: String?, val valueStart: Int, val valueEnd: Int, val isQuoted: Boolean)

    /** The items of [value], walked as `BackingStyleLines.attributesOf` walks them, with where each value stands. */
    private fun itemsOf(value: String): List<Item> {
        val items = mutableListOf<Item>()
        var index = 0
        while (index < value.length) {
            while (index < value.length && value[index].isWhitespace()) index++
            if (index >= value.length) break
            val start = index
            while (index < value.length && (value[index].isLetterOrDigit() || value[index] == '_' || value[index] == '-')) index++
            val keyEnd = index
            while (index < value.length && value[index].isWhitespace()) index++
            if (keyEnd == start || value.getOrNull(index) != '=') {
                index = start
                while (index < value.length && !value[index].isWhitespace()) index++
                items += Item(null, start, index, isQuoted = false)
                continue
            }
            index++
            while (index < value.length && value[index].isWhitespace()) index++
            val quote = value.getOrNull(index)?.takeIf { it == '"' || it == '\'' }
            if (quote != null) {
                val close = value.indexOf(quote, index + 1).takeIf { it >= 0 }
                items += Item(value.substring(start, keyEnd).lowercase(), index + 1, close ?: value.length, isQuoted = close != null)
                index = (close ?: value.length) + 1
            } else {
                val valueStart = index
                while (index < value.length && !value[index].isWhitespace()) index++
                items += Item(value.substring(start, keyEnd).lowercase(), valueStart, index, isQuoted = false)
            }
        }
        return items
    }
}
