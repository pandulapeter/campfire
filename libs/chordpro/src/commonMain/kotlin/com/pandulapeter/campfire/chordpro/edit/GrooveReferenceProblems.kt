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
 * The problems of the names a text's grooves are defined and referenced by: a groove line repeating an earlier one's name
 * ([Kind.SHADOWED_GROOVE]), a groove labelled `none` ([Kind.RESERVED_GROOVE_LABEL]), and a reference to a groove that is neither the text's own nor one of the known ones
 * ([Kind.UNKNOWN_GROOVE]). A name is where [GrooveNameHighlights] finds one, so what the editor underlines is what is
 * checked, and names are compared as a writer writes one ([BackingNormalization.name]), as the backing reader compares
 * them. A groove may be defined anywhere, after the lines naming it too, so the definitions are gathered first.
 */
internal object GrooveReferenceProblems {

    /** A groove's name as written: the directive it stands in, its normalized text, and its range of the whole text. */
    private class WrittenName(val directive: String, val name: String, val range: IntRange)

    /**
     * Adds the problems of the [directives] of a text, each a directive's name with its value as written and where that
     * starts in the text, to [problems]; [knownGrooves] are the names that play without being defined in the text.
     */
    fun addTo(problems: MutableList<ChordProProblem>, directives: List<Triple<String, String, Int>>, knownGrooves: Set<String>) {
        val names = directives.flatMap { (directive, value, offset) ->
            GrooveNameHighlights.rangesIn(directive, value).mapNotNull { range ->
                BackingNormalization.name(value.substring(range)).takeIf { it.isNotEmpty() }
                    ?.let { WrittenName(directive, it, offset + range.first..offset + range.last) }
            }
        }
        val defined = mutableSetOf<String>()
        names.filter { it.directive == ChordProVocabulary.GROOVE_START }.forEach {
            when {
                ChordProBacking.isReservedName(it.name) -> problems += ChordProProblem(Kind.RESERVED_GROOVE_LABEL, it.range)
                !defined.add(it.name) -> problems += ChordProProblem(Kind.SHADOWED_GROOVE, it.range)
            }
        }
        // A groove line naming `none` names no groove, which is no problem.
        names.filter { it.directive != ChordProVocabulary.GROOVE_START && it.name !in defined && it.name !in knownGrooves && !ChordProBacking.isReservedName(it.name) }.forEach {
            problems += ChordProProblem(Kind.UNKNOWN_GROOVE, it.range)
        }
    }
}
