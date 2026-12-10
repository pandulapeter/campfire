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

import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLayout
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter.Token
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter.TokenType

/**
 * The tokens of a backing track's value (`rhythm guitar: x . X - | R . 5 .`), in the kinds the rest of the text is
 * coloured in, so that the editor's colours need nothing new: the track's name is a value, its instrument and the colon
 * after it are the line's header ([TokenType.DIRECTIVE_NAME]), a step that sounds (a hit, a note, `~`, `strum`) is
 * coloured as the chord it plays ([TokenType.CHORD]), and a rest, a hold, and a `|` are marks ([TokenType.ANNOTATION]),
 * as a grid's beats and bar lines are. A step this version cannot read stays a plain value, the problems marking it.
 */
internal object BackingTrackHighlights {

    /** The tokens of the track [value] written at [valueStart], or null where it is no track and reads as a plain value. */
    fun tokensOf(value: String, valueStart: Int): List<Token>? {
        val layout = BackingTrackLayout.of(value) ?: return null
        val tokens = ArrayList<Token>()
        layout.name.forEach { tokens += token(TokenType.DIRECTIVE_VALUE, it, valueStart) }
        tokens += token(TokenType.DIRECTIVE_NAME, layout.instrument.first..layout.headerEnd, valueStart)
        layout.strum?.let { tokens += token(TokenType.CHORD, it, valueStart) }
        val steps = layout.bars.flatten().map { step -> token(typeOf(step.step), step.range, valueStart) } +
            layout.barLines.map { token(TokenType.ANNOTATION, it..it, valueStart) }
        tokens += steps.sortedBy { it.start }
        layout.attributes?.let { tokens += token(TokenType.DIRECTIVE_VALUE, it until value.length, valueStart) }
        return tokens
    }

    private fun typeOf(step: BackingStep): TokenType = when (step) {
        BackingStep.Rest, BackingStep.Hold -> TokenType.ANNOTATION
        is BackingStep.Hit, is BackingStep.Note, BackingStep.Sustain, BackingStep.Upstroke, BackingStep.MutedStroke -> TokenType.CHORD
        is BackingStep.Unknown -> TokenType.DIRECTIVE_VALUE
        is BackingStep.Modified -> typeOf(step.step)
    }

    private fun token(type: TokenType, range: IntRange, offset: Int) = Token(type, offset + range.first, offset + range.last + 1)
}
