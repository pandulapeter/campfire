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

import com.pandulapeter.campfire.chordpro.svg.SvgSource

/**
 * An SVG block as ChordPro reads one: the `<svg>` element it writes ([source], null where it writes none), and its
 * [options], the `key=value` lines above the element with those of its start line over them.
 */
internal class SvgBlock private constructor(val source: SvgSource?, val options: Map<String, String>) {

    /** What the song names the picture by. One that has an id is drawn only where something names it. */
    val id get() = options[ChordProImageDirectives.ID]?.takeIf { it.isNotEmpty() }

    companion object {
        private const val ELEMENT = "<svg"

        /** The block of [lines], those between its start and its end, its start line giving it [startOptions]. */
        fun read(lines: List<String>, startOptions: Map<String, String>): SvgBlock {
            val first = lines.indexOfFirst { ELEMENT in it }
            val options = LinkedHashMap<String, String>()
            (if (first < 0) lines else lines.subList(0, first)).forEach { line -> ChordProKeyValues.wordsOf(line)?.let { options += ChordProKeyValues.keyed(it) } }
            options += startOptions
            val source = if (first < 0) null else SvgSource((listOf(lines[first].substring(lines[first].indexOf(ELEMENT))) + lines.drop(first + 1)).joinToString("\n"))
            return SvgBlock(source, options)
        }

        /** What the start line of a block says in [value], nothing for one that writes a label alone. */
        fun startOptionsOf(value: String?): Map<String, String> = value?.let(ChordProKeyValues::wordsOf)?.let(ChordProKeyValues::keyed).orEmpty()
    }
}
