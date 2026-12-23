/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.chordpro.model.LyricMark

/** The names of a line's chords as they are drawn with its words, for the strokes on them ([LyricMark.isOnChord]). */
internal sealed interface ChordNames {

    /** Where in the line's words the chords are, in order. */
    val positions: List<Int>

    /** In a row of their own over the words, drawn as [layouts] from its top. */
    class Above(override val positions: List<Int>, val layouts: List<TextLayoutResult>) : ChordNames

    /** Among the words, at [ranges] of the text. */
    class Inline(override val positions: List<Int>, val ranges: List<IntRange>) : ChordNames
}
