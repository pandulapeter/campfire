/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.firstIndex
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.clean

/**
 * Where the words of the chord row [chords] end, its spans sorted through once for all of them: a hostile row has tens of
 * thousands of chords, each a span of its own.
 */
internal class ChordRowEnds(private val chords: Rendered) {
    private val spans = chords.source.spans

    /** Where each span stops holding a character, which no character is before where a span's end is no number. */
    private val reaches = DoubleArray(spans.size) { index -> (spans[index].end + ROUNDING).let { if (it.isNaN()) Double.NEGATIVE_INFINITY else it } }

    /** The width of a character of each span, which is shared by the characters render keeps of it. */
    private val widths = DoubleArray(spans.size) { index -> spans[index].let { (it.end - it.start) / clean(it.text).length.coerceAtLeast(1) } }

    private val isSorted = spans.indices.drop(1).all { spans[it - 1].start <= spans[it].start }

    private val leaves = generateSequence(1) { it * 2 }.first { it >= spans.size }

    /** The furthest of the [reaches] under each node of a binary tree of them, whose root is 1 and whose last [leaves] they are. */
    private val furthest = DoubleArray(leaves * 2) { Double.NEGATIVE_INFINITY }.also { tree ->
        reaches.copyInto(tree, leaves)
        for (node in leaves - 1 downTo 1) tree[node] = maxOf(tree[node * 2], tree[node * 2 + 1])
    }

    /** Where the last character of [word] ends. */
    fun of(word: Token): Double {
        val last = (word.index + word.text.length - 1).coerceAtMost(chords.positions.lastIndex)
        val position = chords.positions.getOrNull(last) ?: return 0.0
        return position + (spanAt(position)?.let { widths[it] } ?: 0.0)
    }

    /** The last span holding [position], glyphs set edge to edge overlapping by a rounding. */
    private fun spanAt(position: Double): Int? {
        if (!isSorted) return spans.indices.lastOrNull { position >= spans[it].start - ROUNDING && position < reaches[it] }
        val started = firstIndex(spans.size) { !(position >= spans[it].start - ROUNDING) }
        return if (started == 0) null else lastReaching(position, started - 1)
    }

    /**
     * The last span up to [last] reaching past [position], searched by halves: a walk back from it would cross every short
     * span drawn over a long one.
     */
    private fun lastReaching(position: Double, last: Int): Int? {
        var node = leaves + last
        while (!(furthest[node] > position)) {
            while (node % 2 == 0) node /= 2
            if (node == 1) return null
            node--
        }
        while (node < leaves) node = if (furthest[node * 2 + 1] > position) node * 2 + 1 else node * 2
        return node - leaves
    }

    private companion object {
        const val ROUNDING = 0.01
    }
}
