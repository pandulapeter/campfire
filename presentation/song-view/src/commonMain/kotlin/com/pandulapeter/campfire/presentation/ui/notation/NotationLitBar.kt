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

/**
 * The part of a system's staves the bar writing its notes at [offsets] takes, from bar line to bar line as a tab's lit bar
 * does, in the system's units: between the bar lines nearest its notes on either side, or from the system's first note or
 * rest and to its last note where there is none. Null where none of those notes is among [notes], the system's, or the
 * system draws no bar line.
 */
internal fun NotationStaff.litBarOf(notes: List<NotationNoteBox>, offsets: Set<Int>): Rect? {
    val barNotes = notes.filter { it.offset in offsets }
    if (barNotes.isEmpty() || barLines.isEmpty()) return null
    // By the notes' middles, since the boxes reach past the heads and may cross the line beside them.
    val first = barNotes.minOf { (it.left + it.right) / 2 }
    val last = barNotes.maxOf { (it.left + it.right) / 2 }
    val left = barLines.filter { it.x < first }.maxOfOrNull { it.x } ?: minOf(musicStart ?: first, barNotes.minOf { it.left })
    val right = barLines.filter { it.x > last }.minOfOrNull { it.x } ?: barNotes.maxOf { it.right }
    return Rect(
        left = left,
        top = barLines.minOf { minOf(it.y, it.endY) } - LIT_BAR_MARGIN,
        right = right,
        bottom = barLines.maxOf { maxOf(it.y, it.endY) } + LIT_BAR_MARGIN,
    )
}

/** Half the space between two lines of a staff, so that a note on an outer line stands in the light whole. */
private const val LIT_BAR_MARGIN = 3f
