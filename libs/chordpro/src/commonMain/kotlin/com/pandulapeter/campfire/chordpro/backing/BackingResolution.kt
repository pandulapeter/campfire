/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

/** The steps a bar of a style is cut into, see [BackingStyle.resolution]. */
internal object BackingResolution {

    /** Eighths, triplets, and sixteenths, as steps of a quarter note. */
    private val stepsPerQuarter = listOf(2, 3, 4)

    fun resolutionsOf(beats: Int, unit: Int): List<Int> = stepsPerQuarter.mapNotNull { perQuarter ->
        (beats * perQuarter * 4).takeIf { unit > 0 && it % unit == 0 }?.div(unit)
    }.ifEmpty { listOf(beats) }

    fun of(style: BackingStyle): Int = of(
        stepCounts = style.tracks.mapNotNull { (it.pattern as? BackingPattern.Steps)?.bars?.map { bar -> bar.size } },
        beats = style.beats,
        unit = style.unit,
    )

    /** The resolution of a style of [beats] beats of a [unit] note whose step tracks' bars hold [stepCounts] steps. */
    fun of(stepCounts: List<List<Int>>, beats: Int, unit: Int): Int = resolutionsOf(beats, unit).maxWith(
        compareBy<Int> { steps -> stepCounts.count { counts -> fits(counts, steps) } }.thenByDescending { it },
    )

    /** Whether bars of [counts] steps each divide into [steps] cells. */
    fun fits(counts: List<Int>, steps: Int) = counts.all { it > 0 && steps % it == 0 }
}
