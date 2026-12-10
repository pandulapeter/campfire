/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where [style]'s swing ([BackingStyle.swing]) moves a bar's sounds: every position on an off-beat of the finest
 * subdivision the style plays ([swungStepsOf]) later by its share of a triplet's delay, a third of that subdivision at
 * the most, a sound's start and its end alike, so a note before an off-beat lasts as much longer as the off-beat is
 * shorter. Nothing else moves, and a style that cannot swing at its resolution is left straight.
 */
internal class BackingSwing(style: BackingStyle) {
    private val steps = style.resolution()
    private val swungSteps = swungStepsOf(style)
    private val delay = if (style.swing > 0 && canSwing(style)) style.swing.toDouble() / BackingStyle.MAX_SWING / TRIPLET_SHARE * swungSteps / steps else 0.0

    /** [sounds] with every start and end on an off-beat moved later. */
    fun swung(sounds: List<BackingSound>): List<BackingSound> =
        if (delay == 0.0) sounds else sounds.map { it.copy(start = positionOf(it.start), end = positionOf(it.end)) }

    private fun positionOf(position: Double): Double = if (isOffBeat(position * steps, swungSteps)) position + delay else position
}

/**
 * How many steps of [style]'s resolution the subdivision its swing moves is: one, the step itself, unless nothing is
 * struck on an odd step and the subdivision twice as long can swing too (sixteenths with every note on an eighth),
 * which is then the one swung. A groove written at sixteenths for one fill, or regridded to them, would otherwise
 * swing nothing at all, its off-beat sixteenths being silent, while the same notes at eighths swing.
 */
internal fun swungStepsOf(style: BackingStyle): Int {
    val steps = style.resolution()
    val struck = style.tracks.flatMap { track ->
        (track.pattern as? BackingPattern.Steps)?.bars.orEmpty().flatMap { bar ->
            bar.indices.filter { strikeOf(bar[it]) != null }.map { it.toDouble() * steps / bar.size }
        }
    }
    var swung = 1
    while (steps % (2 * swung * 2 * style.beats) == 0 && struck.none { isOffBeat(it, swung) }) swung *= 2
    return swung
}

/** Whether [step], a place in a bar counted in steps, is an odd one of the subdivision [swungSteps] steps long. */
private fun isOffBeat(step: Double, swungSteps: Int): Boolean {
    val place = step / swungSteps
    val nearest = place.roundToInt()
    return abs(place - nearest) < STEP_TOLERANCE && nearest % 2 == 1
}

/**
 * Whether [style] can swing at its resolution ([BackingStyle.resolution]): where a beat holds an even number of steps
 * (eighths or sixteenths), so that every second step is an off-beat. The groovebox offers its swing only then.
 */
fun canSwing(style: BackingStyle): Boolean = style.resolution() % (2 * style.beats) == 0

/**
 * Which of a loop's bars play a fill: the last bar of each section heard (`sectionOfBar`, one section a play), before
 * another section or groove begins or the loop comes round, unless the section is heard for one bar only, which has no
 * groove of its own to break from.
 */
internal fun fillBarsOf(sectionOfBar: List<Int>): List<Boolean> = sectionOfBar.indices.map { bar ->
    val isLast = bar == sectionOfBar.lastIndex || sectionOfBar[bar + 1] != sectionOfBar[bar]
    isLast && bar > 0 && sectionOfBar[bar - 1] == sectionOfBar[bar]
}

/**
 * Whether [track] of [tracks] is heard in a bar that [isFillBar] says plays a fill: a fill only there, and a track only
 * where no fill of it is ([BackingTrack.fills]).
 */
internal fun isHeardIn(track: BackingTrack, tracks: List<BackingTrack>, isFillBar: Boolean) = when {
    track.isFill -> isFillBar
    isFillBar -> tracks.none { it.fills(track) }
    else -> true
}

/** A triplet's off-beat is a third of the swung subdivision after a straight one. */
private const val TRIPLET_SHARE = 3.0

/** A sound's position is computed from step and cell fractions, which agree on a step to well within this. */
private const val STEP_TOLERANCE = 1e-6
