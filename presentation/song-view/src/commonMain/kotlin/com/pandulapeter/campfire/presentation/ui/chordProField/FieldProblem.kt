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

import com.pandulapeter.campfire.chordpro.edit.ChordProProblem

/**
 * A stretch of the field's text that a reader passes over or reads otherwise than written: its [range] (inclusive at both
 * ends, never empty) and why ([reason]), which the field draws in the error colour and names where a mouse rests on it.
 */
data class FieldProblem(
    val range: IntRange,
    val reason: Reason,
) {

    /** Why a [FieldProblem] is one. */
    sealed interface Reason {

        /** What the notation engine said about a tune, in its own words: abc2svg's messages are in English alone. */
        data class Notation(val message: String) : Reason

        /** What the ChordPro problem reader found in a backing line or a grid (`ChordProProblems`). */
        data class ChordPro(val kind: ChordProProblem.Kind) : Reason
    }
}
