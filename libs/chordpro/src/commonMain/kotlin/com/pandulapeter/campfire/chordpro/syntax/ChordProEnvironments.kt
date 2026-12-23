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

/** The `{start_of_…}` and `{end_of_…}` environments and the labels they give their sections, see [startOfEnvironment]. */
internal object ChordProEnvironments {

    const val LABEL = "label"
    const val START_OF_PREFIX = "start_of_"
    const val END_OF_PREFIX = "end_of_"
    const val TEXTBLOCK = "textblock"
    const val SVG = "svg"

    internal val startShortNames = mapOf(
        "soc" to "chorus",
        "sov" to "verse",
        "sob" to "bridge",
        "sot" to "tab",
        "sog" to "grid",
    )
    internal val endShortNames = mapOf(
        "eoc" to "chorus",
        "eov" to "verse",
        "eob" to "bridge",
        "eot" to "tab",
        "eog" to "grid",
    )

    /**
     * The environments ChordPro hands to another program — ABC and LilyPond notation, SVG, a block of preformatted
     * text. Their lines are that program's input rather than lyrics: `[CEG]` is an ABC chord of three notes, and moving
     * it as a ChordPro chord would corrupt music nobody asked to change. They are kept line for line and nothing in
     * them is a chord.
     */
    val delegateEnvironments = setOf(ChordProVocabulary.ABC, "ly", SVG, TEXTBLOCK)

    /**
     * The label the start of an environment or a `{chorus}` recall gives it, read as ChordPro reads it
     * ([ChordProKeyValues]): the whole value (`{sov: Verse 1}`), or its `label` attribute where the value is attributes
     * (`{sov: label="Verse 1"}`, `{soc: label=Chorus}`). An empty label is null.
     *
     * ChordPro refuses the label of a section or a tab beside any of [strayWords], and drops a label of `0`, which Perl
     * reads as false: both are kept here, as the writer clearly meant them.
     */
    fun label(value: String?): String? {
        val trimmedValue = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return ChordProKeyValues.read(trimmedValue, LABEL)[LABEL]?.takeIf { it.isNotEmpty() }
    }

    /** The `id` the start of an [environment] of [SVG] gives its picture in [value], or null, see `ChordProLine.Verbatim.id`. */
    fun pictureId(environment: String, value: String?): String? =
        if (environment.lowercase() != SVG || value == null) null else ChordProKeyValues.read(value.trim(), LABEL)[ID]?.takeIf { it.isNotEmpty() }

    /**
     * Where [value], the value of the start of a section or a tab, holds what ChordPro warns of as garbage and refuses
     * the label for: any attribute but `label`, `cc`, and `name` (the last only where `cc` says nothing), and a stray word
     * (`{sov: label="Verse" twice}`), which it reads as a keyword. A word whose quote nothing closes is left to
     * [ChordProKeyValues.Word.unclosedQuote].
     */
    fun strayWords(value: String): List<IntRange> {
        val words = ChordProKeyValues.wordsOf(value) ?: return emptyList()
        val allowed = if (ChordProKeyValues.keyed(words)[CC].isFalse()) setOf(LABEL, CC, NAME) else setOf(LABEL, CC)
        return words.filter { it.key !in allowed && it.unclosedQuote == null }.map { it.range }
    }

    private const val ID = "id"
    private const val CC = "cc"
    private const val NAME = "name"

    /** Whether Perl reads this as false: no value, an empty one, or `0`. */
    private fun String?.isFalse() = isNullOrEmpty() || this == "0"

    /**
     * One `name="value"` attribute of a directive's value, as [attributesOf] finds it: where it stands, for the rewrites
     * that replace one in place. What a value says is [ChordProKeyValues]' to read.
     */
    class Attribute(
        val name: String,
        /** Where its name starts in the value. */
        val start: Int,
        /** What stands between its quotes. */
        val value: String,
        /** Just after its closing quote. */
        val end: Int,
    )

    /** The first attribute of [value] named exactly [name] (case matters), as [attributesOf] finds them. */
    fun attributeOf(value: String, name: String) = attributesOf(value).firstOrNull { it.name == name }

    /**
     * Every `name="value"` attribute (either quote, any spaces around the `=`) of [value], in order, whether or not the
     * whole value is attributes. Read a word at a time, a word starting at the value's start or after a space: one that
     * is a name, an `=`, and a quoted value that closes is an attribute, and the walk goes on after its closing quote;
     * anything else (a bare word, `a=b`, a quote never closed) is passed over up to the next space. So nothing inside an
     * attribute's quoted value is ever taken for an attribute. Spaces are the ASCII ones on every platform, as
     * [isAttributes] reads them, and the walk is linear in the value's length for the reason its KDoc gives.
     */
    fun attributesOf(value: String): Sequence<Attribute> = sequence {
        // A quote with no closing one after some position has none after any later one either, so each is looked for to
        // the end of the value at most once.
        val unclosed = mutableSetOf<Char>()
        var index = value.skipSpaces(0)
        while (index < value.length) {
            val attribute = value.attributeAt(index, unclosed)
            if (attribute != null) {
                yield(attribute)
                index = attribute.end
            }
            while (index < value.length && value[index] !in ASCII_SPACES) index++
            index = value.skipSpaces(index)
        }
    }

    private fun String.attributeAt(start: Int, unclosed: MutableSet<Char>): Attribute? {
        if (!this[start].isNameStart()) return null
        var index = start + 1
        while (index < length && this[index].isNamePart()) index++
        val name = substring(start, index)
        index = skipSpaces(index)
        if (index == length || this[index] != '=') return null
        index = skipSpaces(index + 1)
        val quote = getOrNull(index)?.takeIf { it == '"' || it == '\'' } ?: return null
        if (quote in unclosed) return null
        val closing = indexOf(quote, startIndex = index + 1)
        if (closing < 0) {
            unclosed += quote
            return null
        }
        return Attribute(name, start, substring(index + 1, closing), closing + 1)
    }

    /**
     * Whether [trimmedValue] is nothing but `name="value"` attributes, separated by ASCII spaces as the JVM's `\\s`
     * reads them. Walked by hand: a single repeated group is matched recursively by the JVM's regex engine, which
     * overflows the stack on a long enough line, and a match per attribute starts a new matcher each time, which on
     * Android copies the whole line first: a line of many attributes would take time growing with its square.
     */
    fun isAttributes(trimmedValue: String): Boolean {
        var index = 0
        while (index < trimmedValue.length) {
            index = trimmedValue.skipSpaces(index)
            if (index == trimmedValue.length || !trimmedValue[index].isNameStart()) return false
            index++
            while (index < trimmedValue.length && trimmedValue[index].isNamePart()) index++
            index = trimmedValue.skipSpaces(index)
            if (index == trimmedValue.length || trimmedValue[index] != '=') return false
            index = trimmedValue.skipSpaces(index + 1)
            val quote = trimmedValue.getOrNull(index)?.takeIf { it == '"' || it == '\'' } ?: return false
            index = trimmedValue.indexOf(quote, startIndex = index + 1).takeIf { it >= 0 }?.plus(1) ?: return false
        }
        return true
    }

    private fun String.skipSpaces(from: Int): Int {
        var index = from
        while (index < length && this[index] in ASCII_SPACES) index++
        return index
    }

    private fun Char.isNameStart() = this in 'A'..'Z' || this in 'a'..'z' || this == '_'

    private fun Char.isNamePart() = isNameStart() || this in '0'..'9' || this == '-'

    /** What the JVM's and Kotlin/Native's `\\s` match. */
    private const val ASCII_SPACES = " \t\n\u000B\u000C\r"

    /** The environment name of a `{start_of_x}` / `{soc}` style directive, or null if this is not one. */
    fun startOfEnvironment(name: String) = startShortNames[name]
        ?: name.takeIf { it.startsWith(START_OF_PREFIX) && it.length > START_OF_PREFIX.length }
            ?.substring(START_OF_PREFIX.length)
            ?.removeSuffix("!")
            ?.let(::withoutSelector)

    /** The environment name of an `{end_of_x}` / `{eoc}` style directive, or null if this is not one. */
    fun endOfEnvironment(name: String) = endShortNames[name]
        ?: name.takeIf { it.startsWith(END_OF_PREFIX) && it.length > END_OF_PREFIX.length }
            ?.substring(END_OF_PREFIX.length)
            ?.removeSuffix("!")
            ?.let(::withoutSelector)

    /**
     * The selector of a `{start_of_x-selector}` directive named [name] (`guitar` for `start_of_tab-guitar`, `guitar!` for
     * the negated `start_of_tab-guitar!`), or null for one without a selector or no start of an environment at all.
     */
    fun selectorOf(name: String): String? {
        val environment = name.takeIf { it.startsWith(START_OF_PREFIX) }?.substring(START_OF_PREFIX.length) ?: return null
        val separatorIndex = environment.lastIndexOf('-')
        if (separatorIndex <= 0 || environment.substring(0, separatorIndex) !in selectableEnvironments) return null
        return environment.substring(separatorIndex + 1).takeIf { it.isNotEmpty() && it != "!" }
    }

    /**
     * The environments a selector suffix is looked for on. A custom environment may have a dash in its own name
     * (`start_of_pre-chorus`), so only these are taken to have a selector after theirs.
     */
    private val selectableEnvironments = setOf("chorus", "verse", "bridge", "tab", "grid") + delegateEnvironments

    /**
     * [environment] without a selector suffix. An environment is part of the song itself, so `{start_of_chorus-guitar}`
     * is read as the chorus it selects rather than left out; its `{end_of_chorus}` carries no selector, as the spec has
     * it. A tab's selector and a delegated environment's (`{start_of_abc-piano}`) are the ones matched against anything:
     * they are kept on their lines ([selectorOf]), and the viewer shows them to the players of the instrument they name.
     */
    private fun withoutSelector(environment: String): String {
        val base = environment.substringBeforeLast('-', missingDelimiterValue = environment)
        return if (base in selectableEnvironments) base else environment
    }
}
