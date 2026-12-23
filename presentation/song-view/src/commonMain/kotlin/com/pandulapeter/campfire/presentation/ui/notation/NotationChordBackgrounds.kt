/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import androidx.compose.ui.geometry.Rect
import com.pandulapeter.campfire.presentation.ui.songView.chordBackgroundBounds

/** Where a chord symbol of a system is written, from [left] to [right] on [baseline] in letters of [fontSize], all in its units. */
internal class NotationChordName(val left: Float, val right: Float, val baseline: Float, val fontSize: Float)

/**
 * The backgrounds behind the chord symbols [names] of a system, as those behind the chords over the lyrics are. The
 * engraving spaces a tune's notes by its symbols' names alone, so two that would touch are each drawn back to leave a sliver between
 * them, at most to its name's own edge, rather than the music being engraved again.
 */
internal fun chordBackgroundsOf(names: List<NotationChordName>): List<Rect> {
    val sorted = names.sortedWith(compareBy({ it.baseline }, { it.left }))
    val boxes = sorted.map { chordBackgroundBounds(left = it.left, width = it.right - it.left, baseline = it.baseline, fontSize = it.fontSize) }.toMutableList()
    for (index in 1..boxes.lastIndex) {
        val before = sorted[index - 1]
        val name = sorted[index]
        val gap = name.fontSize * GAP_PER_EM
        if (before.baseline != name.baseline || boxes[index].left - boxes[index - 1].right >= gap) continue
        val middle = (before.right + name.left) / 2
        boxes[index - 1] = boxes[index - 1].copy(right = maxOf(middle - gap / 2, before.right))
        boxes[index] = boxes[index].copy(left = minOf(middle + gap / 2, name.left))
    }
    return boxes
}

private const val GAP_PER_EM = 0.12f
