/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord

/**
 * [bar], [barBeats] long, as a whole bar of [beats]: its chords where they are, the last one held on over the rest, so
 * that a style's whole-bar pattern is laid over it unchanged and only what starts within its beats is kept
 * ([cutTo]).
 */
internal fun wholeBarOf(bar: GridPlayedBar, barBeats: Int, beats: Int): GridPlayedBar {
    if (barBeats >= beats) return bar
    val scale = barBeats.toDouble() / bar.cells
    val chords = bar.chords.map { it.copy(cells = it.cells * scale) }
    val rest = GridPlayedChord(name = chords.lastOrNull()?.name, cells = (beats - barBeats).toDouble())
    val strokes = bar.strokes?.map { it.copy(cell = it.cell * scale, cells = it.cells * scale) }
    return bar.copy(chords = chords + rest, cells = beats, strokes = strokes)
}

/** These sounds of a bar cut to its first [length] (a fraction of a whole bar): one starting after it is never heard. */
internal fun List<BackingSound>.cutTo(length: Double): List<BackingSound> = if (length >= 1.0) {
    this
} else {
    filter { it.start < length - EPSILON }.map { if (it.end > length) it.copy(end = length) else it }
}
