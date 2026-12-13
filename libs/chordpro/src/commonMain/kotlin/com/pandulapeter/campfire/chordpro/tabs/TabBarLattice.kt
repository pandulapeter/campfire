/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import kotlin.math.abs

/**
 * How one bar of a tab is timed from its columns, the way the tab convention writes time: [steps] even steps of [width]
 * columns each, the first at column [offset] of the bar (0, or 1 where one pad dash follows the bar line). Column `c` of
 * the bar is step `(c - offset) / width` where it falls on one.
 */
internal class TabBarLattice(val steps: Int, val offset: Int, val width: Int) {

    /** The step [column] of the bar falls on, or null where it falls between steps or outside them. */
    fun stepOf(column: Int): Int? = (column - offset).takeIf { it >= 0 && it % width == 0 }?.div(width)?.takeIf { it < steps }

    /** The first step at or after [column] of the bar, which may be [steps] (past the bar's last) for a column after it. */
    fun stepAtOrAfter(column: Int): Int = if (column <= offset) 0 else (column - offset + width - 1) / width

    companion object {

        /**
         * The lattice a bar of [columns] columns is read on, its notes starting at [moments] (columns of the bar), of the
         * step counts [resolutions] offers (coarsest first): the coarsest whose steps, filling the bar to within one step,
         * place every moment. Null where none does, or where two placements of that count disagree on any moment's step:
         * the columns do not say when the notes play, and guessing would play them wrong rather than not at all.
         */
        fun of(columns: Int, moments: Collection<Int>, resolutions: List<Int>): TabBarLattice? {
            resolutions.forEach { steps ->
                val placements = OFFSETS.flatMap { offset ->
                    // Only the widths within one step of filling the bar, `|columns - offset - steps * width| <= width`.
                    val fewest = (columns - offset + steps) / (steps + 1)
                    val most = if (steps > 1) (columns - offset) / (steps - 1) else columns
                    (fewest.coerceAtLeast(1)..most.coerceAtMost(columns)).asSequence()
                        .filter { width -> abs(columns - offset - steps * width) <= width }
                        .map { width -> TabBarLattice(steps, offset, width) }
                        .filter { lattice -> moments.all { lattice.stepOf(it) != null } }
                        .toList()
                }
                val first = placements.firstOrNull() ?: return@forEach
                val stepsOfFirst = moments.map { first.stepOf(it) }
                return first.takeIf { placements.all { lattice -> moments.map { lattice.stepOf(it) } == stepsOfFirst } }
            }
            return null
        }

        /** One pad dash after the bar line first, as tabs are written, so that a bar of no moment places its chords so too. */
        private val OFFSETS = listOf(1, 0)
    }
}
