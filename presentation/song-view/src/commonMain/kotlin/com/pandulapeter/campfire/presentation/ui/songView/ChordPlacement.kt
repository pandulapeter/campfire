/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import kotlin.math.max
import kotlin.math.min

/**
 * The x a chord [chordWidth] wide is drawn at on a row [rowWidth] wide.
 *
 * The chord hangs from [anchor], the edge its character starts at in the run it belongs to: rightwards from a character's
 * left edge in a left-to-right run, leftwards from its right edge in a right-to-left one ([isRunRightToLeft]), so a Latin
 * word's chord in a Hebrew line still starts over its first letter. The chords of one row are placed one after another in
 * the paragraph's direction ([isLineRightToLeft]) whatever runs they land in, in the order they stand along it
 * ([chordPlacingOrder]): two chords answering differently would be drawn on top of each other. [previousChordEdge] is the
 * edge the chord must not cross, where it has to start on a row that runs to the right and where it has to end on one
 * that runs to the left.
 *
 * Kept inside the row where that leaves the chord before it alone; where it cannot, the chord stays where it belongs and
 * what reaches past the edge is clipped, since a chord drawn over another one cannot be read at all.
 */
internal fun chordLeft(
    anchor: Float,
    chordWidth: Float,
    rowWidth: Float,
    previousChordEdge: Float,
    isRunRightToLeft: Boolean,
    isLineRightToLeft: Boolean,
): Float {
    val wanted = if (isRunRightToLeft) anchor - chordWidth else anchor
    return if (isLineRightToLeft) {
        min(previousChordEdge - chordWidth, max(min(wanted, previousChordEdge - chordWidth), 0f))
    } else {
        max(previousChordEdge, min(max(wanted, previousChordEdge), max(0f, rowWidth - chordWidth)))
    }
}

/**
 * Where a chord of a row hangs from ([anchor], as [chordLeft] takes it) and whether the run it is in reads from the right.
 */
internal class ChordPlace(val anchor: Float, val isRunRightToLeft: Boolean)

/**
 * The indices of [places], the chords of one row in reading order, in the order they are placed in ([chordLeft]): as they
 * stand along the paragraph's direction, which is not how they are read where several are in one run read against it (the
 * second chord of two Latin words in a Hebrew line stands to the right of the first). Of chords at one anchor there, the
 * last read is placed on it and the others before it, the one side the paragraph leaves them.
 */
internal fun chordPlacingOrder(places: List<ChordPlace>, isLineRightToLeft: Boolean): List<Int> {
    fun isAgainstLine(index: Int) = places[index].isRunRightToLeft != isLineRightToLeft
    if (places.indices.none(::isAgainstLine)) return places.indices.toList()
    return places.indices.sortedWith(
        compareBy(
            { index -> places[index].anchor.let { if (isLineRightToLeft) -it else it } },
            { index -> if (isAgainstLine(index)) 0 else 1 },
            { index -> if (isAgainstLine(index)) -index else index },
        ),
    )
}
