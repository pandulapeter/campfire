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
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_clap
import com.pandulapeter.campfire.presentation.resources.backing_crash
import com.pandulapeter.campfire.presentation.resources.backing_high_tom
import com.pandulapeter.campfire.presentation.resources.backing_keys
import com.pandulapeter.campfire.presentation.resources.backing_kick
import com.pandulapeter.campfire.presentation.resources.backing_low_tom
import com.pandulapeter.campfire.presentation.resources.backing_marimba
import com.pandulapeter.campfire.presentation.resources.backing_mid_tom
import com.pandulapeter.campfire.presentation.resources.backing_open_hat
import com.pandulapeter.campfire.presentation.resources.backing_organ
import com.pandulapeter.campfire.presentation.resources.backing_pad
import com.pandulapeter.campfire.presentation.resources.backing_ride
import com.pandulapeter.campfire.presentation.resources.backing_rim
import com.pandulapeter.campfire.presentation.resources.backing_shaker
import com.pandulapeter.campfire.presentation.resources.backing_snare
import com.pandulapeter.campfire.presentation.resources.backing_step_accent
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_chord
import com.pandulapeter.campfire.presentation.resources.backing_step_downstroke
import com.pandulapeter.campfire.presentation.resources.backing_step_fifth
import com.pandulapeter.campfire.presentation.resources.backing_step_fourth
import com.pandulapeter.campfire.presentation.resources.backing_step_held_chord
import com.pandulapeter.campfire.presentation.resources.backing_step_hit
import com.pandulapeter.campfire.presentation.resources.backing_step_hold
import com.pandulapeter.campfire.presentation.resources.backing_step_muted_stroke
import com.pandulapeter.campfire.presentation.resources.backing_step_octave
import com.pandulapeter.campfire.presentation.resources.backing_step_rest
import com.pandulapeter.campfire.presentation.resources.backing_step_root
import com.pandulapeter.campfire.presentation.resources.backing_step_second
import com.pandulapeter.campfire.presentation.resources.backing_step_seventh
import com.pandulapeter.campfire.presentation.resources.backing_step_sixth
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_step_upstroke
import com.pandulapeter.campfire.presentation.resources.backing_tambourine
import com.pandulapeter.campfire.presentation.resources.backing_track_fill
import com.pandulapeter.campfire.presentation.resources.backing_track_named
import com.pandulapeter.campfire.presentation.resources.backing_track_numbered
import com.pandulapeter.campfire.presentation.resources.backing_vibraphone
import com.pandulapeter.campfire.presentation.resources.instrument_banjo
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.instrument_mandolin
import com.pandulapeter.campfire.presentation.resources.instrument_ukulele
import com.pandulapeter.campfire.presentation.resources.metronome_sound_cowbell
import com.pandulapeter.campfire.presentation.resources.metronome_sound_hi_hat
import org.jetbrains.compose.resources.StringResource

/**
 * What a cell shows on [instrument]: the step's own token from the style line (`x`, `R`, `-`, `~`), since that is what a
 * player who writes styles by hand reads, with a dot for a rest and an accent as a capital, so that the grid and the file
 * agree; but a strummed track's strokes as the song page draws a grid's strum row (↓ ↑ ×), since its player reads a strum.
 */
fun stepCellMarkOf(step: BackingStep, instrument: BackingInstrument?): String = when {
    !instrument.isStrummed -> stepMarkOf(step)
    step is BackingStep.Hit -> "↓"
    step == BackingStep.Upstroke -> "↑"
    step == BackingStep.MutedStroke -> "×"
    else -> stepMarkOf(step)
}

/** The token [step] is written as in a style line, with a dot for a rest, which the file writes as a full stop. */
fun stepMarkOf(step: BackingStep): String = when (step) {
    BackingStep.Rest -> "·"
    is BackingStep.Hit -> if (step.isAccent) "X" else "x"
    is BackingStep.Note -> when (step.role) {
        BackingRole.ROOT -> "R"
        BackingRole.SECOND -> "2"
        BackingRole.THIRD -> "3"
        BackingRole.FOURTH -> "4"
        BackingRole.FIFTH -> "5"
        BackingRole.SIXTH -> "6"
        BackingRole.SEVENTH -> "7"
        BackingRole.OCTAVE -> "8"
    }
    BackingStep.Hold -> "-"
    BackingStep.Sustain -> "~"
    BackingStep.Upstroke -> "u"
    BackingStep.MutedStroke -> "m"
    is BackingStep.Unknown -> step.token
    is BackingStep.Modified -> step.token
}

/** What a screen reader says a cell holds: the word its dropdown names its choice by ([stepWordOf]). */
@Composable
internal fun stepDescriptionOf(step: BackingStep, instrument: BackingInstrument?): String = stringResource(stepWordOf(step, instrument))

/**
 * How a cell's dropdown names a choice ([stepChoicesOf]): a word, then the token the cell shows for it, so that the grid
 * reads once the words are learned.
 */
@Composable
internal fun stepChoiceNameOf(step: BackingStep, instrument: BackingInstrument?): String =
    stringResource(Res.string.backing_step_choice, stringResource(stepWordOf(step, instrument)), stepCellMarkOf(step, instrument))

/**
 * The word for what a step holds, the dropdown's and a screen reader's: a hit is the whole chord on a melodic track and a downstroke on a strummed one, and a
 * step this version cannot read is the rest it is heard as (its track is locked, so no cell shows one).
 */
fun stepWordOf(step: BackingStep, instrument: BackingInstrument?): StringResource = when (step) {
    BackingStep.Rest -> Res.string.backing_step_rest
    is BackingStep.Hit -> when {
        step.isAccent -> Res.string.backing_step_accent
        instrument?.isDrum == true -> Res.string.backing_step_hit
        instrument.isStrummed -> Res.string.backing_step_downstroke
        else -> Res.string.backing_step_chord
    }
    is BackingStep.Note -> when (step.role) {
        BackingRole.ROOT -> Res.string.backing_step_root
        BackingRole.SECOND -> Res.string.backing_step_second
        BackingRole.THIRD -> Res.string.backing_step_third
        BackingRole.FOURTH -> Res.string.backing_step_fourth
        BackingRole.FIFTH -> Res.string.backing_step_fifth
        BackingRole.SIXTH -> Res.string.backing_step_sixth
        BackingRole.SEVENTH -> Res.string.backing_step_seventh
        BackingRole.OCTAVE -> Res.string.backing_step_octave
    }
    BackingStep.Sustain -> Res.string.backing_step_held_chord
    BackingStep.Hold -> Res.string.backing_step_hold
    BackingStep.Upstroke -> Res.string.backing_step_upstroke
    BackingStep.MutedStroke -> Res.string.backing_step_muted_stroke
    is BackingStep.Unknown -> Res.string.backing_step_rest
    is BackingStep.Modified -> stepWordOf(step.step, instrument)
}

/**
 * The head of a track and its sheet's title: its instrument's name, then the track's own name where the file gives one
 * ("Guitar · rhythm"), else its number among the tracks of its instrument from the second on ("Guitar 2"), so that two
 * tracks of one instrument read apart; a fill names the track it fills in for ("Kick fill"). A track of an instrument
 * Campfire does not play is named by its header as written (a later version's `kick fill`), the name its instrument
 * picked would be writing over.
 */
@Composable
internal fun trackNameOf(track: StepGridTrack): String {
    val instrument = track.instrument?.let { instrumentNameOf(it) } ?: return listOfNotNull(track.name, track.written).joinToString(" ")
    val name = when {
        track.name != null -> textResource(Res.string.backing_track_named, instrument, track.name)
        track.sameInstrumentBefore > 0 -> stringResource(Res.string.backing_track_numbered, instrument, track.sameInstrumentBefore + 1)
        else -> instrument
    }
    return if (track.isFill) textResource(Res.string.backing_track_fill, name) else name
}

/** An instrument's name, as a track's head and the instrument choices show it. */
@Composable
fun instrumentNameOf(instrument: BackingInstrument): String = when (instrument) {
    BackingInstrument.KICK -> stringResource(Res.string.backing_kick)
    BackingInstrument.SNARE -> stringResource(Res.string.backing_snare)
    BackingInstrument.HAT -> stringResource(Res.string.metronome_sound_hi_hat)
    BackingInstrument.OPEN_HAT -> stringResource(Res.string.backing_open_hat)
    BackingInstrument.RIM -> stringResource(Res.string.backing_rim)
    BackingInstrument.CLAP -> stringResource(Res.string.backing_clap)
    BackingInstrument.LOW_TOM -> stringResource(Res.string.backing_low_tom)
    BackingInstrument.MID_TOM -> stringResource(Res.string.backing_mid_tom)
    BackingInstrument.HIGH_TOM -> stringResource(Res.string.backing_high_tom)
    BackingInstrument.CRASH -> stringResource(Res.string.backing_crash)
    BackingInstrument.RIDE -> stringResource(Res.string.backing_ride)
    BackingInstrument.SHAKER -> stringResource(Res.string.backing_shaker)
    BackingInstrument.TAMBOURINE -> stringResource(Res.string.backing_tambourine)
    BackingInstrument.COWBELL -> stringResource(Res.string.metronome_sound_cowbell)
    BackingInstrument.BASS -> stringResource(Res.string.instrument_bass)
    BackingInstrument.GUITAR -> stringResource(Res.string.instrument_guitar)
    BackingInstrument.UKULELE -> stringResource(Res.string.instrument_ukulele)
    BackingInstrument.MANDOLIN -> stringResource(Res.string.instrument_mandolin)
    BackingInstrument.BANJO -> stringResource(Res.string.instrument_banjo)
    BackingInstrument.PAD -> stringResource(Res.string.backing_pad)
    BackingInstrument.KEYS -> stringResource(Res.string.backing_keys)
    BackingInstrument.ORGAN -> stringResource(Res.string.backing_organ)
    BackingInstrument.VIBRAPHONE -> stringResource(Res.string.backing_vibraphone)
    BackingInstrument.MARIMBA -> stringResource(Res.string.backing_marimba)
}
