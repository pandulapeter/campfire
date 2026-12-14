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
 * over the chord named [chord] (null where nothing sounds), with [emphasis], harder where [isAccent], and as
 * [articulation] says; [isSustained] where a held chord (`~`) sounds it, which [heldOverBarLines] may hold on into the
 * next bar.
 */
internal data class BackingSound(
    val start: Double,
    val end: Double,
    val strike: Strike,
    val chord: String?,
    val emphasis: Emphasis,
    val isSustained: Boolean = false,
    val isAccent: Boolean = false,
    val articulation: Articulation = Articulation.PLAIN,
) {

    sealed interface Strike {
        /** The whole chord. */
        data object Chord : Strike

        /** One note of the chord. */
        data class Role(val role: BackingRole) : Strike
    }

    /** How a sound is struck: [LEGATO] is a tab's hammer-on, pull-off, or slide's or bend's target, sounded without a pick. */
    enum class Emphasis { NORMAL, UP, MUTED, LEGATO }

    /** How a strum row's stroke lets its strings sound: together, rolled one by one (`a`), or damped at once (`s`). */
    enum class Articulation { PLAIN, ARPEGGIO, STACCATO }
}

/**
 * The sounds of one bar of a step pattern ([steps], dividing the bar evenly) over [bar]'s chords, as "What plays" rules
 * them: a struck step takes the chord sounding at its start; a step held on (`-`), and a held chord (`~`), which lasts
 * over rests to the next step that sounds, end at every chord change they reach and strike the new chord on the change
 * itself, so nothing held ever sounds the old chord over the new one. A step struck alone is not cut: it rings its step,
 * and the change is heard from the next struck step, as a player's strum or a drum hit would. An upstroke and a muted
 * stroke strike the whole chord as a strum row's `u` and `x` do. A step this version cannot read is a rest.
 *
 * Where [isRootOnChange] (a bass), the first sound starting on or after a chord change plays the new chord's root, whatever
 * role its step names, as a bass player moving to a chord does; a fifth is the alternation within a held chord. A change
 * is one inside the bar or at its bar line, where the bar opens on another chord than [previousChord], the one sounding
 * at the end of the bar before it in the loop.
 *
 * A bar opening on held steps with [tie] given (the sound reaching the end of the bar played before, [tiedOverBarLines])
 * holds on that sound: its opening holds, the rests after them left rests, are read as one held step struck as [tie]
 * was, from the bar's start over the chord it opens on, cut at the changes inside it. Over another chord than [tie]'s
 * the bar line is a change, so a bass's first piece takes the new root and answers it; over the same chord the next
 * struck step plays as written. With no [tie] such holds are rests.
 */
internal fun stepSoundsOf(
    steps: List<BackingStep>,
    bar: GridPlayedBar,
    isRootOnChange: Boolean,
    previousChord: String?,
    tie: BackingSound?,
): List<BackingSound> {
    val count = steps.size
    val changes = bar.chordSpans.map { it.start }
    val unanswered = if (isRootOnChange) bar.chordChangesAfter(previousChord).toMutableList() else mutableListOf()
    val sounds = mutableListOf<BackingSound>()
    fun add(start: Double, stop: Double, strike: BackingSound.Strike, emphasis: BackingSound.Emphasis, isAccent: Boolean, isSustained: Boolean, isHeld: Boolean) {
        val cuts = if (isHeld) changes.filter { it > start + EPSILON && it < stop - EPSILON } else emptyList()
        val bounds = listOf(start) + cuts + stop
        bounds.zipWithNext().forEach { (from, to) ->
            val isFirstOnChange = unanswered.removeAll { it <= from + EPSILON }
            val played = if (isFirstOnChange && strike is BackingSound.Strike.Role) BackingSound.Strike.Role(BackingRole.ROOT) else strike
            sounds += BackingSound(start = from, end = to, strike = played, chord = bar.chordAt(from), emphasis = emphasis, isSustained = isSustained, isAccent = isAccent)
        }
    }
    var index = 0
    if (tie != null && steps.firstOrNull() is BackingStep.Hold) {
        while (index < count && steps[index] is BackingStep.Hold) index++
        if (isRootOnChange && tie.chord != bar.chordAt(0.0) && unanswered.none { it <= EPSILON }) unanswered.add(0, 0.0)
        add(0.0, index.toDouble() / count, tie.strike, tie.emphasis, tie.isAccent, tie.isSustained, isHeld = true)
    }
    while (index < count) {
        val step = steps[index]
        val strike = strikeOf(step)
        if (strike == null) {
            index++
            continue
        }
        var end = index + 1
        while (end < count && (steps[end] is BackingStep.Hold || (step is BackingStep.Sustain && steps[end].isRest))) end++
        val isHeld = step is BackingStep.Sustain || end > index + 1
        add(index.toDouble() / count, end.toDouble() / count, strike, emphasisOf(step), isAccent = step is BackingStep.Hit && step.isAccent, isSustained = step is BackingStep.Sustain, isHeld = isHeld)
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
        val played = stroke.stroke
        BackingSound(
            start = span.start,
            end = span.start + span.length,
            strike = BackingSound.Strike.Chord,
            chord = bar.chordAt(span.start),
            emphasis = when {
                played.kind == GridStroke.Kind.MUTED -> BackingSound.Emphasis.MUTED
                played.direction == GridStroke.Direction.UP -> BackingSound.Emphasis.UP
                else -> BackingSound.Emphasis.NORMAL
            },
            isAccent = played.isAccent,
            articulation = when (played.kind) {
                GridStroke.Kind.ARPEGGIO -> BackingSound.Articulation.ARPEGGIO
                GridStroke.Kind.STACCATO -> BackingSound.Articulation.STACCATO
                GridStroke.Kind.PLAIN, GridStroke.Kind.MUTED -> BackingSound.Articulation.PLAIN
            },
        )
    }
}

internal fun strikeOf(step: BackingStep): BackingSound.Strike? = when (step) {
    is BackingStep.Hit, BackingStep.Sustain, BackingStep.Upstroke, BackingStep.MutedStroke -> BackingSound.Strike.Chord
    is BackingStep.Note -> BackingSound.Strike.Role(step.role)
    BackingStep.Rest, BackingStep.Hold, is BackingStep.Unknown -> null
    is BackingStep.Modified -> strikeOf(step.step)
}

/** How a struck [step] is played: an upstroke and a muted stroke as a strum row's `u` and `x` are ([strumSoundsOf]). */
private fun emphasisOf(step: BackingStep) = when {
    step is BackingStep.Upstroke -> BackingSound.Emphasis.UP
    step is BackingStep.MutedStroke -> BackingSound.Emphasis.MUTED
    else -> BackingSound.Emphasis.NORMAL
}

/** Whether a step is heard as a rest: a step this version cannot read is one, so a held chord lasts over it too. */
private val BackingStep.isRest get() = this is BackingStep.Rest || this is BackingStep.Unknown

/** Where the chord changes in this bar (fractions of it): at 0 where it opens on another chord than [previousChord], then at each new chord. */
private fun GridPlayedBar.chordChangesAfter(previousChord: String?): List<Double> {
    val opening = chordAt(0.0)
    val atBarLine = if (opening != null && opening != previousChord) listOf(0.0) else emptyList()
    val inside = chordSpans.indices.drop(1).filter { chords.getOrNull(it)?.name != chords.getOrNull(it - 1)?.name }.map { chordSpans[it].start }
    return atBarLine + inside
}

/** The chord sounding at [position] (a fraction of the bar): the last one starting at or before it. */
private fun GridPlayedBar.chordAt(position: Double): String? {
    val spans = chordSpans
    val index = spans.indexOfLast { it.start <= position + EPSILON }.coerceAtLeast(0)
    return chords.getOrNull(index)?.name
}

/** Fractions of a bar computed two ways (a step's share, a cell's) differ by rounding alone below this. */
internal const val EPSILON = 1e-9
