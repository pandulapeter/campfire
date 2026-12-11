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

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem.Kind
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The problems of the names a text's styles are defined and referenced by: a style line repeating an earlier one's name
 * ([Kind.SHADOWED_STYLE]), a style labelled `none` ([Kind.RESERVED_STYLE_LABEL]), and a reference to a style that is neither the text's own nor one of the known ones
 * ([Kind.UNKNOWN_STYLE]). A name is where [StyleNameHighlights] finds one, so what the editor underlines is what is
 * checked, and names are compared as a writer writes one ([BackingNormalization.name]), as the backing reader compares
 * them. A style may be defined anywhere, after the lines naming it too, so the definitions are gathered first.
 */
internal object StyleReferenceProblems {

    /** A style's name as written: the directive it stands in, its normalized text, and its range of the whole text. */
    private class WrittenName(val directive: String, val name: String, val range: IntRange)

    /**
     * Adds the problems of the [directives] of a text, each a directive's name with its value as written and where that
     * starts in the text, to [problems]; [knownStyles] are the names that play without being defined in the text.
     */
    fun addTo(problems: MutableList<ChordProProblem>, directives: List<Triple<String, String, Int>>, knownStyles: Set<String>) {
        val names = directives.flatMap { (directive, value, offset) ->
            StyleNameHighlights.rangesIn(directive, value).mapNotNull { range ->
                BackingNormalization.name(value.substring(range)).takeIf { it.isNotEmpty() }
                    ?.let { WrittenName(directive, it, offset + range.first..offset + range.last) }
            }
        }
        val defined = mutableSetOf<String>()
        names.filter { it.directive == ChordProVocabulary.STYLE_START }.forEach {
            when {
                ChordProBacking.isReservedName(it.name) -> problems += ChordProProblem(Kind.RESERVED_STYLE_LABEL, it.range)
                !defined.add(it.name) -> problems += ChordProProblem(Kind.SHADOWED_STYLE, it.range)
            }
        }
        // A style line naming `none` names no style, which is no problem.
        names.filter { it.directive != ChordProVocabulary.STYLE_START && it.name !in defined && it.name !in knownStyles && !ChordProBacking.isReservedName(it.name) }.forEach {
            problems += ChordProProblem(Kind.UNKNOWN_STYLE, it.range)
        }
    }
}
