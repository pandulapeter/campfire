/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep

/**
 * A track as the value strip remembers it: by what names it rather than by its place, so that a fill switched on before
 * it, or a track removed before it, shifts no memory.
 */
internal data class StepTrackKey(val written: String, val name: String?, val sameInstrumentBefore: Int, val isFill: Boolean)

internal val StepGridTrack.key get() = StepTrackKey(written, name, sameInstrumentBefore, isFill)

/** The key of a track of [instrument] added to [grid] after the others ([withTrackAdded]). */
internal fun addedTrackKeyOf(grid: StepGrid, instrument: BackingInstrument) =
    StepTrackKey(written = instrument.id, name = null, sameInstrumentBefore = grid.tracks.count { !it.isFill && it.instrument == instrument }, isFill = false)

/** What a tap writes before any pick on the strip: a hit on a drum, the root on a bass, the whole chord on anything else. */
internal fun defaultStampOf(instrument: BackingInstrument?): BackingStep = when {
    instrument?.isDrum == true -> BackingStep.Hit(isAccent = false)
    instrument == BackingInstrument.BASS -> BackingStep.Note(BackingRole.ROOT)
    else -> BackingStep.Hit(isAccent = false)
}

/**
 * What a tap makes of [old] with [stamp] current: a rest where the cell holds the stamp already, else the stamp, written
 * over another value. A drum's plain hit takes any hit for its own, so a tap on an accent rests it, the one-tap toggle
 * drums have always had. A cell holding none of the track's choices ([stepChoiceOf]) takes the stamp.
 */
internal fun stampedStep(old: BackingStep, stamp: BackingStep, instrument: BackingInstrument?): BackingStep {
    val holds = if (instrument?.isDrum == true && stamp == BackingStep.Hit(isAccent = false)) old is BackingStep.Hit else stepChoiceOf(old, instrument) == stamp
    return if (holds) BackingStep.Rest else stamp
}

/**
 * Each track's current value, the one a tap on its cells writes ([stampedStep]), and the track the value strip serves.
 * Only the strip sets a value ([pick]); a head tapped ([headSelects]), a cell tapped, or a value picked from a cell's
 * list for that step alone only selects its track ([touch]), so that a value used once never turns every later tap
 * into it. Kept per track by its [StepTrackKey], for as long as the style part is composed ([rememberStepStamps]);
 * never written: the format has nothing for it, and a value picked for one style means nothing for the next.
 */
@Stable
internal class StepStamps {
    private val stamps = mutableStateMapOf<StepTrackKey, BackingStep>()
    private var selected by mutableStateOf<StepTrackKey?>(null)

    /** The value a tap on [track]'s cells writes: the one picked for it where it is still one of its choices, else its default. */
    fun stampOf(track: StepGridTrack): BackingStep =
        stamps[track.key]?.takeIf { it in stepChoicesOf(track.instrument) } ?: defaultStampOf(track.instrument)

    /** The track of [grid] the strip serves: the one last touched where it is still there and editable, else the first editable one. */
    fun selectedIn(grid: StepGrid): StepGridTrack? {
        val editable = grid.tracks.filter { it.bars != null }
        return editable.firstOrNull { it.key == selected } ?: editable.firstOrNull()
    }

    /**
     * Whether a tap on [track]'s head selects it rather than opening its sheet: only an editable track the strip does not
     * serve yet, so that the first tap on a head picks the track and the second opens its settings, and a head the strip
     * can never serve opens them at once.
     */
    fun headSelects(track: StepGridTrack, grid: StepGrid): Boolean = track.bars != null && selectedIn(grid)?.key != track.key

    /** Makes the strip serve the track of [key]: its head tapped, or a cell of it tapped or set from its list. */
    fun touch(key: StepTrackKey) {
        // An equal key writes nothing, so that a run of taps on one track recomposes nothing but the cells it edits.
        if (selected != key) selected = key
    }

    /** The strip's pick: [stamp] becomes what a tap on [track]'s cells writes, and the strip serves [track]. */
    fun pick(track: StepGridTrack, stamp: BackingStep) {
        stamps[track.key] = stamp
        touch(track.key)
    }
}

/** The current values of the style named [styleName], started over from the defaults whenever another style is edited. */
@Composable
internal fun rememberStepStamps(styleName: String?) = remember(styleName) { StepStamps() }
