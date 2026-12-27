/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * Preserve every character (including spaces used as chord anchors), splitting at words where there is room, and inside one
 * of the [unbroken] ranges of the text only where it is wider than a line of its own.
 */
internal fun wrapPrintText(text: String, width: Float, unbroken: List<IntRange> = emptyList(), measure: (String) -> Float): List<String> {
    if (text.isEmpty()) return listOf("")
    if (measure(text) <= width) return listOf(text)
    val result = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        // Bound the search by a few screenfuls, rather than shaping the whole remaining line for every wrap.
        var upper = minOf(start + 32, text.length)
        while (upper < text.length && measure(text.substring(start, upper)) <= width) {
            upper = minOf(text.length, start + (upper - start) * 2)
        }
        var low = start + 1
        var high = upper
        var end = low
        while (low <= high) {
            val middle = (low + high) / 2
            if (measure(text.substring(start, middle)) <= width) {
                end = middle
                low = middle + 1
            } else {
                high = middle - 1
            }
        }
        if (end < text.length) {
            // Break after the last space or break opportunity, unless the word after it would not fit a line of its own
            // either, in which case the hard cut is the right one. The cut only ever moves back, so the fragments still
            // add up to the text and chord positions still map onto them by index.
            val space = maxOf(text.lastIndexOf(' ', end - 1), text.lastIndexOf('\u200B', end - 1))
            if (space > start) {
                val next = listOf(text.indexOf(' ', space + 1), text.indexOf('\u200B', space + 1))
                    .filter { it >= 0 }
                    .minOrNull() ?: text.length
                if (measure(text.substring(space + 1, next)) <= width) end = space + 1
            }
            // A cut inside a grapheme cluster would print a mark, a modifier or half a flag on its own, so it moves back to
            // the start of the cluster, or past its end where the cluster is all the fragment has.
            val clusterStart = Graphemes.clusterStart(text, end)
            end = if (clusterStart > start) clusterStart else Graphemes.clusterEnd(text, start)
            unbroken.firstOrNull { it.first < end && end <= it.last }?.let { if (it.first > start) end = it.first }
        }
        result += text.substring(start, end)
        start = end
    }
    return result
}
