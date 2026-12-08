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

    /** Quarters, eighths, triplets, and sixteenths, as steps of a quarter note. */
    private val stepsPerQuarter = listOf(1, 2, 3, 4)

    /**
     * Quarters only where the beat is a quarter note or longer: in a compound meter a quarter would fall between its
     * dotted beats.
     */
    fun resolutionsOf(beats: Int, unit: Int): List<Int> = stepsPerQuarter.filter { it > 1 || unit in 1..4 }.mapNotNull { perQuarter ->
        (beats * perQuarter * 4).takeIf { unit > 0 && it % unit == 0 }?.div(unit)
    }.ifEmpty { listOf(beats) }

    /**
     * The resolution of [style], decided by the tracks the step grid can edit: one of an instrument Campfire does not play,
     * or with a step it cannot read, is left as written by every change of the steps per beat, so counting it would open
     * the grid on its resolution again after another was picked.
     */
    fun of(style: BackingStyle): Int = of(
        stepCounts = style.tracks
            .filter { track -> track.kind != null }
            .mapNotNull { (it.pattern as? BackingPattern.Steps)?.bars }
            .filter { bars -> bars.none { bar -> bar.any { it is BackingStep.Unknown } } }
            .map { bars -> bars.map { it.size } },
        beats = style.beats,
        unit = style.unit,
    )

    /**
     * The resolution of a style of [beats] beats of a [unit] note whose step tracks' bars hold [stepCounts] steps. Quarters
     * are a candidate only where a bar is written in them, so a style that names no step finer than a pad's held chord,
     * or none at all, opens on eighths as before quarters were offered, and a style written in quarters shows as written.
     */
    fun of(stepCounts: List<List<Int>>, beats: Int, unit: Int): Int {
        val resolutions = resolutionsOf(beats, unit)
        val quarters = beats * 4 / unit
        val candidates = resolutions.filter { steps ->
            unit !in 1..4 || steps != quarters || resolutions.size == 1 || stepCounts.any { counts -> quarters in counts }
        }
        return candidates.maxWith(
            compareBy<Int> { steps -> stepCounts.count { counts -> fits(counts, steps) } }.thenByDescending { it },
        )
    }

    /** Whether bars of [counts] steps each divide into [steps] cells. */
    fun fits(counts: List<Int>, steps: Int) = counts.all { it > 0 && steps % it == 0 }
}
