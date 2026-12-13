/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import com.pandulapeter.campfire.abc.api.AbcMessage
import com.pandulapeter.campfire.chordpro.edit.ChordProAbcTunes
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem
import com.pandulapeter.campfire.chordpro.edit.ChordProProblems
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the checks found in the field's [text] ([FieldProblem]s, sorted by where they start): the notation engine's
 * complaints about a tune, and the ChordPro problem reader's about a backing line or a grid, drawn in the error colour so
 * that what is skipped or played otherwise than written is found where it was typed.
 *
 * A check runs a while after typing stops, so the field shows a newer text most of the time: [problemsIn] carries the
 * problems over to it, those of the stretch that changed dropped until the next check.
 */
class FieldProblems(
    val text: String,
    val problems: List<FieldProblem>,
) {
    private var lastText: CharSequence? = null
    private var lastProblems: List<FieldProblem> = problems

    /** [problems] in [current]: kept above the edit since [text], moved by its change in length below it. */
    fun problemsIn(current: CharSequence): List<FieldProblem> {
        if (current === lastText) return lastProblems
        if (problems.isEmpty()) return problems
        val prefix = text.commonPrefixWith(current).length
        val suffix = text.commonSuffixWith(current).length.coerceAtMost(minOf(text.length, current.length) - prefix)
        val changedEnd = text.length - suffix
        val delta = current.length - text.length
        return problems.mapNotNull { problem ->
            val range = problem.range
            when {
                range.last < prefix -> problem
                range.first >= changedEnd -> problem.copy(range = range.first + delta..range.last + delta)
                else -> null
            }
        }.also {
            lastText = current
            lastProblems = it
        }
    }

    /** These problems and [other]'s, both found in the same [text]. */
    operator fun plus(other: FieldProblems): FieldProblems {
        require(other.text == text) { "Problems are merged only when both were found in the same text." }
        return FieldProblems(text = text, problems = (problems + other.problems).sortedBy { it.range.first })
    }

    companion object {

        /**
         * The notation engine's problems in [text], whose tunes are [tunes] and each tune's messages those [messagesOf]
         * answers: every message placed on the token it names, one with no line put nowhere.
         */
        fun ofNotation(text: String, tunes: List<ChordProAbcTunes.Tune>, messagesOf: (ChordProAbcTunes.Tune) -> List<AbcMessage>) = FieldProblems(
            text = text,
            problems = tunes.flatMap { tune ->
                messagesOf(tune).mapNotNull { message ->
                    message.line
                        ?.let { tune.rangeAt(line = it, column = message.column) }
                        ?.let { FieldProblem(range = it, reason = FieldProblem.Reason.Notation(message.text)) }
                }
            }.distinctBy { it.range }.sortedBy { it.range.first },
        )

        /** The [problems] the ChordPro problem reader found in [text]. */
        fun ofChordPro(text: String, problems: List<ChordProProblem>) = FieldProblems(
            text = text,
            problems = problems.map { FieldProblem(range = it.range, reason = FieldProblem.Reason.ChordPro(it.kind)) },
        )

        /**
         * Reads the backing lines, grids, and tabs of [text] for problems ([ChordProProblems]) off the main thread, since it
         * reads the whole text. A song's chords over its lyrics are never checked: no reader of them gives in. A style
         * named is one of the text's own or a built-in's id, as the player finds one; tabs are read for [tabPlayer], and
         * not checked where it is null.
         */
        suspend fun readChordPro(text: String, tabPlayer: TabPlayer?) = withContext(Dispatchers.Default) {
            ofChordPro(text, ChordProProblems.of(text, knownStyles = BuiltInBackingStyles.ids.toSet(), tabPlayer = tabPlayer))
        }
    }
}
