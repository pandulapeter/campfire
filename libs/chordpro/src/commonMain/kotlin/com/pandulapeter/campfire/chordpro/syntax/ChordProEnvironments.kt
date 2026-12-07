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

    /**
     * The `\\s` in this means the ASCII spaces on the JVM and on Kotlin/Native and every Unicode space in a browser,
     * unlike [ChordProTokens.words]. It is left that way because the difference only ever fails in one direction: a
     * value with a non-breaking space in front of `label=` finds no label on some platforms, and [label] then gives
     * none rather than a wrong one.
     */
    private val labelAttributeRegex = Regex("(?:^|\\s)label\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")

    const val START_OF_PREFIX = "start_of_"
    const val END_OF_PREFIX = "end_of_"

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
     * them is a chord. Campfire's own backing style ([ChordProVocabulary.BACKING]) is read the same way, its `R` and `5`
     * being steps of a pattern rather than lyrics or chords, though the parser leaves it out of the song altogether.
     */
    val delegateEnvironments = setOf(ChordProVocabulary.ABC, "ly", "svg", "textblock", ChordProVocabulary.BACKING)

    /**
     * The label an environment directive gives its section: the whole value (`{sov: Verse 1}`), or its `label`
     * attribute where the value is written as attributes (`{sov label="Verse 1"}`, in either quotes). A value made of
     * attributes that has no label (`{start_of_grid shape="1+4x2+4"}`) gives none, rather than showing the attributes
     * as a heading. An empty label is null.
     */
    fun label(value: String?): String? {
        val trimmedValue = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!isAttributes(trimmedValue)) return trimmedValue
        val match = labelAttributeRegex.find(trimmedValue) ?: return null
        return match.groupValues[1].ifEmpty { match.groupValues[2] }.takeIf { it.isNotEmpty() }
    }

    /**
     * Whether [trimmedValue] is nothing but `name="value"` attributes, separated by ASCII spaces as the JVM's `\\s`
     * reads them. Walked by hand: a single repeated group is matched recursively by the JVM's regex engine, which
     * overflows the stack on a long enough line, and a match per attribute starts a new matcher each time, which on
     * Android copies the whole line first: a line of many attributes would take time growing with its square.
     */
    private fun isAttributes(trimmedValue: String): Boolean {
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
