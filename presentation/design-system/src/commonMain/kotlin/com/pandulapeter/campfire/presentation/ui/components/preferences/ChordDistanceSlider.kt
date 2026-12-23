/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.preferences

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_chord_distance

/**
 * How far a song's chords stand from the words under them, in [ChordDistance]'s steps: the reader's and the PDF's, each a
 * setting of its own, as [LineSpacingSlider]'s are.
 *
 * @param description What the slider does, where the screen it is on explains its settings.
 */
@Composable
fun ChordDistanceSlider(
    modifier: Modifier = Modifier,
    chordDistance: Int,
    description: String? = null,
    onChordDistanceChanged: (Int) -> Unit,
) = StepSlider(
    modifier = modifier,
    title = stringResource(Res.string.settings_chord_distance),
    description = description,
    step = chordDistance,
    range = ChordDistance.MIN..ChordDistance.MAX,
    onStepChanged = onChordDistanceChanged,
)
