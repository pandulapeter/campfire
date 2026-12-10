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
 * The `{x_campfire_over}` line, read and written. Its value is read as a style line's is ([BackingStyleLines]): quoted
 * attributes (`name="Intro" backing="folk" times="4"`), else the whole value is the name; any other attribute is kept as
 * written when the line is written again.
 */
internal object SungOverDirectives {

    private const val NAME = ChordProVocabulary.OVER_NAME
    private const val BACKING = ChordProVocabulary.OVER_BACKING
    private const val TIMES = ChordProVocabulary.OVER_TIMES

    /**
     * What the directive says: the name, trimmed, the groove as a writer writes a style's name, or null for none, and how
     * many passes of the grid play ([timesOf]), or null where it writes no readable `times`: as many as the chords take.
     */
    class Value(val name: String, val groove: String?, val times: Int?) {

        /**
         * Whether it names [NONE] ([isReserved]): the section is sung over nothing, which plays nothing at its place and,
         * being a directive, keeps a hidden grid's label from binding it.
         */
        val isNone get() = isReserved(name)
    }

    /** What a directive's [value] says, or null where it names nothing. */
    fun read(value: String?): Value? {
        val trimmed = value?.trim().orEmpty()
        val attributes = BackingStyleLines.attributesOf(trimmed, NAME)
        val name = if (attributes == null) trimmed else attributes.firstOrNull { it.name == NAME }?.value?.trim().orEmpty()
        if (name.isEmpty()) return null
        val groove = attributes?.firstOrNull { it.name == BACKING }?.value?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val times = attributes?.firstOrNull { it.name == TIMES }?.value?.trim()?.toIntOrNull()
        return Value(name = name, groove = groove, times = timesOf(times))
    }

    /** [times] as a play counts it: 1 where below 1, at most a grid's own most passes ([ChordProGridPlayback]'s). */
    fun timesOf(times: Int?) = times?.coerceIn(1, ChordProGridPlayback.MAX_COUNT)

    /**
     * The directive naming [name] with [groove] (none where null or blank), played [times] passes ([timesOf]; not written
     * where null, as many as the chords take), in place of one whose value was [value] (null for a new one): every other
     * attribute it wrote kept, in order. A
     * name alone that reads back as itself is the plain value (`{x_campfire_over: Intro}`); anything more is quoted
     * attributes.
     */
    fun lineOf(name: String, groove: String?, times: Int?, value: String? = null): String {
        val cleanName = ChordProDirectiveValues.name(name).orEmpty()
        val cleanGroove = groove?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val cleanTimes = timesOf(times)
        val others = value?.trim()?.let { BackingStyleLines.attributesOf(it, NAME) }.orEmpty().filter { it.name !in OWN }.map { it.written }
        val isPlain = cleanGroove == null && cleanTimes == null && others.isEmpty() && BackingStyleLines.attributesOf(cleanName, NAME) == null && '"' !in cleanName
        val written = if (isPlain) {
            cleanName
        } else {
            val own = listOf("$NAME=" + quoted(cleanName)) +
                listOfNotNull(cleanGroove?.let { "$BACKING=" + quoted(it) }, cleanTimes?.let { "$TIMES=" + quoted(it.toString()) })
            (own + others).joinToString(" ")
        }
        return "{${ChordProVocabulary.OVER}: $written}"
    }

    private val OWN = setOf(NAME, BACKING, TIMES)

    /** The name a directive gives to sing a section over nothing, which no grid answers to ([isReserved]). */
    const val NONE = "none"

    /**
     * Whether [name] is [NONE] as a label is compared ([bindsByLabel]: any case, spaces, hyphens, and underscores
     * ignored): a name no grid is found by and no hidden grid binds by, so that `{x_campfire_over: none}` always means
     * nothing, and one the app never gives a section.
     */
    fun isReserved(name: String?) = name != null && labelKeyOf(name) == NONE

    /**
     * Whether [name], a directive's, names [candidate], a grid's or a section's name: any case, trimmed; never a reserved
     * one ([isReserved]).
     */
    fun matches(name: String, candidate: String?) =
        candidate != null && !isReserved(candidate) && name.trim().equals(candidate.trim(), ignoreCase = true)

    /**
     * Whether a section named [name] (its label, else its kind's) is sung over a hidden grid labelled [label] with no
     * directive: any case, spaces, hyphens, and underscores ignored, so `Pre-chorus` binds `{start_of_prechorus}`; never a
     * reserved label ([isReserved]).
     */
    fun bindsByLabel(name: String, label: String?) =
        label != null && !isReserved(label) && labelKeyOf(name).let { it.isNotEmpty() && it == labelKeyOf(label) }

    private fun labelKeyOf(name: String) = name.filterNot { it.isWhitespace() || it == '-' || it == '_' }.lowercase()
}
