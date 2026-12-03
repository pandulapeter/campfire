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
import kotlin.math.abs

/**
 * One edge of each of the characters [indices] of a row, where [places] draws it, sorted, so that the one nearest a chord
 * is found without walking the row. Of characters sharing an edge only the first can be it.
 */
internal class ChordSheetEdges(places: DoubleArray, indices: List<Int>) {
    private val edges = mutableListOf<Edge>()

    init {
        // An edge that is no number is near nothing, and would break the search.
        for (index in indices.filterNot { places[it].isNaN() }.sortedWith(compareBy({ places[it] }, { it }))) {
            if (edges.isEmpty() || compareValues(edges.last().place, places[index]) < 0) edges += Edge(places[index], index)
        }
    }

    /** The character whose edge is nearest to [target] and at most [limit] from it, the first of those equally near. */
    fun nearest(target: Double, limit: Double): Nearest? {
        val above = firstIndex(edges.size) { edges[it].place >= target }
        var nearest: Nearest? = null
        // Edges only get further away on either side of the target, so each side is left at its first one that is.
        for (side in listOf(above - 1 downTo 0, above..edges.lastIndex)) {
            for (at in side) {
                val distance = abs(edges[at].place - target)
                val best = nearest
                // Not the opposite comparison, which a distance that is no number would pass.
                if (!(distance <= limit) || best != null && distance > best.distance) break
                if (best == null || distance < best.distance || edges[at].index < best.index) nearest = Nearest(edges[at].index, distance)
            }
        }
        return nearest
    }

    /** The character [index], [distance] away from what was looked for. */
    class Nearest(val index: Int, val distance: Double)

    private class Edge(val place: Double, val index: Int)
}
