/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tuner

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_decrease
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_increase
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_reset
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_value
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import com.pandulapeter.campfire.presentation.ui.components.controls.StepperEntry
import com.pandulapeter.campfire.presentation.ui.components.controls.songControlHeight
import com.pandulapeter.campfire.presentation.ui.tuner.model.noteNameWithOctave
import com.pandulapeter.campfire.tuner.api.Pitch
import org.jetbrains.compose.resources.painterResource

/**
 * The frequency of A4 everything is tuned from, stepped by a hertz or typed the way the tempo is (and reset to 440 from
 * the focused value the same way): the tuners' [ReferencePitchControls] and the Preferences' Backing page, which set the
 * same preference. There is no label to read; a screen reader hears the note with the frequency.
 */
@Composable
fun ReferencePitchStepper(
    modifier: Modifier = Modifier,
    referencePitch: Int,
    notation: ChordNotation,
    onReferencePitchChanged: (Int) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) = Stepper(
    modifier = modifier,
    containerColor = containerColor,
    // As tall as the instrument pill at the start of the Tuner tab's line, as a song's steppers are as tall as its pill.
    height = songControlHeight(MaterialTheme.typography.titleSmall),
    value = stringResource(Res.string.tuner_reference_pitch_value, referencePitch),
    valueDescription = stringResource(Res.string.tuner_reference_pitch, noteNameWithOctave(REFERENCE_NOTE, notation), referencePitch),
    widestValues = Pitch.REFERENCE_PITCH_RANGE.let { listOf(it.first, it.last) }.map { stringResource(Res.string.tuner_reference_pitch_value, it) },
    isDefault = referencePitch == Pitch.DEFAULT_REFERENCE_PITCH,
    decreaseIcon = painterResource(Res.drawable.ic_subtract),
    decreaseLabel = stringResource(Res.string.tuner_reference_pitch_decrease),
    canDecrease = referencePitch > Pitch.REFERENCE_PITCH_RANGE.first,
    onDecrease = { onReferencePitchChanged(referencePitch - 1) },
    increaseIcon = painterResource(Res.drawable.ic_add),
    increaseLabel = stringResource(Res.string.tuner_reference_pitch_increase),
    canIncrease = referencePitch < Pitch.REFERENCE_PITCH_RANGE.last,
    onIncrease = { onReferencePitchChanged(referencePitch + 1) },
    resetLabel = stringResource(Res.string.tuner_reference_pitch_reset),
    onReset = { onReferencePitchChanged(Pitch.DEFAULT_REFERENCE_PITCH) },
    repeatsOnHold = true,
    entry = StepperEntry(number = referencePitch, range = Pitch.REFERENCE_PITCH_RANGE, onEntered = onReferencePitchChanged),
)
