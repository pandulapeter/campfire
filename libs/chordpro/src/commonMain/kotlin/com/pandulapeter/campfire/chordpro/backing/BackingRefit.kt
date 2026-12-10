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

/** A [BackingStyle] moved into another meter, see [BackingStyle.refitted]. */
internal object BackingRefit {

    fun style(style: BackingStyle, beats: Int, unit: Int): BackingStyle = style.copy(
        tracks = style.tracks.map { track ->
            val pattern = track.pattern as? BackingPattern.Steps ?: return@map track
            // A track of an instrument this version does not play is filled with holds, which keep a melodic step
            // sounding as long as it did, and cost a drum nothing, its hits ignoring how long they last.
            val isDrum = track.kind?.isDrum ?: false
            track.copy(pattern = BackingPattern.Steps(pattern.bars.map { bar -> bar(bar, style.beats, beats, isDrum) }))
        },
        beats = beats,
        unit = unit,
    )

    /**
     * [steps], a bar of [from] beats, as a bar of [to]: its steps a beat kept, so the beats it shares with the new bar
     * sound as they did, the ones after its last cut, and the new ones rests. A bar whose steps do not fall evenly on its
     * beats is first spread over as many more as make them, each step followed by what keeps it sounding as it did (a
     * hold on a melodic track, a rest on a drum, whose hits ignore how long they last).
     */
    private fun bar(steps: List<BackingStep>, from: Int, to: Int, isDrum: Boolean): List<BackingStep> {
        if (steps.isEmpty() || from <= 0 || to <= 0) return steps
        val factor = from / gcd(steps.size, from)
        val filler = if (isDrum) BackingStep.Rest else BackingStep.Hold
        val spread = if (factor == 1) steps else steps.flatMap { step -> listOf(step) + List(factor - 1) { filler } }
        val size = spread.size / from * to
        return if (size <= spread.size) spread.take(size) else spread + List(size - spread.size) { BackingStep.Rest }
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}
