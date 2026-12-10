/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

/**
 * A chord's length of [beats] in a bar of [beatsPerBar], as Chart from chords shows it: whole bars by their number, less
 * than a bar as its share of one, reduced (`½`, `¾`, `1⁄3`). The bundled Inter draws only the quarters and the half as
 * fractions of their own, so the rest are written with the fraction slash.
 */
internal fun chordLengthTextOf(beats: Int, beatsPerBar: Int): String {
    if (beats % beatsPerBar == 0) return (beats / beatsPerBar).toString()
    val divisor = greatestCommonDivisorOf(beats, beatsPerBar)
    val numerator = beats / divisor
    val denominator = beatsPerBar / divisor
    return when (numerator to denominator) {
        1 to 4 -> "¼"
        1 to 2 -> "½"
        3 to 4 -> "¾"
        else -> "$numerator⁄$denominator"
    }
}

private tailrec fun greatestCommonDivisorOf(a: Int, b: Int): Int = if (b == 0) a else greatestCommonDivisorOf(b, a % b)
