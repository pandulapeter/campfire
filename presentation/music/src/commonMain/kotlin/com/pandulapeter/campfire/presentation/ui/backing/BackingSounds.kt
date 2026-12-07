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

import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.model.GridStroke

/**
 * One sound of a track in one bar, before it has notes: from [start] to [end] (fractions of the bar), struck as [strike]
 * over the chord named [chord] (null where nothing sounds), with [emphasis].
 */
internal data class BackingSound(
    val start: Double,
    val end: Double,
    val strike: Strike,
    val chord: String?,
    val emphasis: Emphasis,
) {

    sealed interface Strike {
        /** The whole chord. */
        data object Chord : Strike

        /** One note of the chord. */
        data class Role(val role: BackingRole) : Strike
    }

    enum class Emphasis { NORMAL, ACCENT, UP, MUTED }
}

/**
 * The sounds of one bar of a step pattern ([steps], dividing the bar evenly) over [bar]'s chords, as "What plays" rules
 * them: a struck step takes the chord sounding at its start; a step held on (`-`), and a held chord (`~`), which lasts
 * over rests to the next step that sounds, end at every chord change they reach and strike the new chord on the change
 * itself, so nothing held ever sounds the old chord over the new one. A step struck alone is not cut: it rings its step,
 * and the change is heard from the next struck step, as a player's strum or a drum hit would.
 */
internal fun stepSoundsOf(steps: List<BackingStep>, bar: GridPlayedBar): List<BackingSound> {
    val count = steps.size
    val changes = bar.chordSpans.map { it.start }
    val sounds = mutableListOf<BackingSound>()
    var index = 0
    while (index < count) {
        val step = steps[index]
        val strike = strikeOf(step)
        if (strike == null) {
            index++
            continue
        }
        var end = index + 1
        while (end < count && (steps[end] is BackingStep.Hold || (step is BackingStep.Sustain && steps[end] is BackingStep.Rest))) end++
        val start = index.toDouble() / count
        val stop = end.toDouble() / count
        val isHeld = step is BackingStep.Sustain || end > index + 1
        val emphasis = if ((step as? BackingStep.Hit)?.isAccent == true) BackingSound.Emphasis.ACCENT else BackingSound.Emphasis.NORMAL
        val cuts = if (isHeld) changes.filter { it > start + EPSILON && it < stop - EPSILON } else emptyList()
        val bounds = listOf(start) + cuts + stop
        bounds.zipWithNext().forEach { (from, to) ->
            sounds += BackingSound(start = from, end = to, strike = strike, chord = bar.chordAt(from), emphasis = emphasis)
        }
        index = end
    }
    return sounds
}

/**
 * The sounds of a `strum` track in [bar]: a whole chord on each of the grid's strokes, each lasting its share of its cell,
 * or, where no strum row is written under the bar, a plain strum: down on each of its [beats].
 */
internal fun strumSoundsOf(bar: GridPlayedBar, beats: Int): List<BackingSound> {
    val strokes = bar.strokes
    val spans = bar.strokeSpans
    if (strokes == null || spans == null) {
        return List(beats) { beat ->
            val start = beat.toDouble() / beats
            BackingSound(start, (beat + 1.0) / beats, BackingSound.Strike.Chord, bar.chordAt(start), BackingSound.Emphasis.NORMAL)
        }
    }
    return strokes.zip(spans) { stroke, span ->
        val emphasis = when (stroke.stroke) {
            GridStroke.DOWN -> BackingSound.Emphasis.NORMAL
            GridStroke.UP -> BackingSound.Emphasis.UP
            GridStroke.MUTED -> BackingSound.Emphasis.MUTED
        }
        BackingSound(span.start, span.start + span.length, BackingSound.Strike.Chord, bar.chordAt(span.start), emphasis)
    }
}

private fun strikeOf(step: BackingStep) = when (step) {
    is BackingStep.Hit, BackingStep.Sustain -> BackingSound.Strike.Chord
    is BackingStep.Note -> BackingSound.Strike.Role(step.role)
    BackingStep.Rest, BackingStep.Hold -> null
}

/** The chord sounding at [position] (a fraction of the bar): the last one starting at or before it. */
private fun GridPlayedBar.chordAt(position: Double): String? {
    val spans = chordSpans
    val index = spans.indexOfLast { it.start <= position + EPSILON }.coerceAtLeast(0)
    return chords.getOrNull(index)?.name
}

/** Fractions of a bar computed two ways (a step's share, a cell's) differ by rounding alone below this. */
private const val EPSILON = 1e-9
