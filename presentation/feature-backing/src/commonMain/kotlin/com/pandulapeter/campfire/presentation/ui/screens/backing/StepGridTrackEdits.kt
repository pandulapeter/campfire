/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack

/** The pattern lengths the step grid offers, in bars: one or two for a groove, four or eight for a phrase that varies. */
internal val PATTERN_BAR_COUNTS = listOf(1, 2, 4, 8)

/** The most tracks Add track makes a style hold, all of them still on screen as rows; the format itself has no limit. */
internal const val MAX_ADDED_TRACKS = 8

/** Whether Add track is offered on [grid]: below [MAX_ADDED_TRACKS], a style written by hand with more still played. */
internal fun canAddTrack(grid: StepGrid) = grid.tracks.size < MAX_ADDED_TRACKS

/**
 * [style] with a track of [instrument] added after the others, silent until its cells are tapped: [grid]'s bars of
 * rests at its resolution, so that it is drawn and edited like every other row.
 */
internal fun BackingStyle.withTrackAdded(grid: StepGrid, instrument: BackingInstrument) = copy(
    tracks = tracks + BackingTrack(
        name = null,
        instrument = instrument.id,
        pattern = BackingPattern.Steps(List(grid.bars) { List(grid.steps) { BackingStep.Rest } }),
    ),
)

/** [style] without the track at [index]; unchanged where there is none. */
internal fun BackingStyle.withTrackRemoved(index: Int) = copy(tracks = tracks.filterIndexed { trackIndex, _ -> trackIndex != index })

/**
 * [style] with the track at [index] played on [instrument], its name and steps kept where the new instrument reads
 * them the same: a drum taking a melodic track's steps strikes where a note, a chord, or a held chord was struck and
 * rests where one was held on, since a drum has no note to play and nothing to hold; a melodic track takes a drum's hits
 * as the whole chord struck, as it reads them anyway.
 */
internal fun BackingStyle.withTrackInstrument(index: Int, instrument: BackingInstrument) = copy(
    tracks = tracks.mapIndexed { trackIndex, track ->
        if (trackIndex != index) return@mapIndexed track
        val pattern = track.pattern
        val steps = if (instrument.isDrum && pattern is BackingPattern.Steps) {
            BackingPattern.Steps(pattern.bars.map { bar -> bar.map { step -> step.onDrum() } })
        } else {
            pattern
        }
        track.copy(instrument = instrument.id, pattern = steps)
    },
)

private fun BackingStep.onDrum() = when (this) {
    BackingStep.Rest, BackingStep.Hold -> BackingStep.Rest
    is BackingStep.Hit -> this
    is BackingStep.Note, BackingStep.Sustain -> BackingStep.Hit(isAccent = false)
    is BackingStep.Unknown -> this
}

/**
 * [style] with every pattern of steps [bars] bars long: a longer one cut after its first [bars], a shorter one coming
 * round again to fill them, so a pattern made two bars long plays as it did until its second bar is edited. A track
 * [grid] cannot edit (the strum row's, an unknown instrument's, or one holding a step this version cannot read) and one
 * of no bar are kept as they are, so a locked track is written back as it was, and so is a pattern already that long,
 * so its line stays as written.
 */
internal fun BackingStyle.withPatternBars(grid: StepGrid, bars: Int) = copy(
    tracks = tracks.mapIndexed { index, track ->
        if (grid.tracks.getOrNull(index)?.bars == null) return@mapIndexed track
        val pattern = track.pattern as? BackingPattern.Steps ?: return@mapIndexed track
        if (pattern.bars.isEmpty() || pattern.bars.size == bars) return@mapIndexed track
        track.copy(pattern = BackingPattern.Steps(List(bars) { bar -> pattern.bars[bar % pattern.bars.size] }))
    },
)
