/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/**
 * What the rest of a song says of a line that is a heading's word and as likely sung ([ChordSheetHeadings.Heading.isAmbiguous]):
 * one typed and set as the song's sure headings are is a heading.
 */
internal class ChordSheetSungHeadings(private val lines: List<Rendered>, private val features: List<LineFeatures>) {

    /** Whether the song's bare sure headings over their words are written in lowercase, and in capitals only, each where two are. */
    private val sureCases: Set<Boolean> by lazy {
        lines.indices.filter { features[it].heading?.isAmbiguous == false && isBareOverWords(it) }
            .groupingBy { hasLowercase(it) }.eachCount().filterValues { it > 1 }.keys
    }

    /** Whether the ambiguous heading at [at] stands as two sure ones at least do: bare after a blank line, right over its words, in the same case. */
    fun isHeading(at: Int) = isBareOverWords(at) && hasLowercase(at) in sureCases

    private fun hasLowercase(at: Int) = lines[at].text.any(Char::isLowerCase)

    private fun isBareOverWords(at: Int) = lines[at].text.trim().let { text -> text.firstOrNull()?.isUpperCase() == true && text.none { it in MARKS } } &&
        lines.getOrNull(at - 1)?.text.isNullOrBlank() && lines.getOrNull(at + 1)?.text.orEmpty().isNotBlank()

    private companion object {
        const val MARKS = ":[](){}"
    }
}
