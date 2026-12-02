/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Material's slider driven by a value, which Material 3 1.13 deprecates for the one driven by a `SliderState`; it
 * forwards to that one, so the app's sliders call this until they hold a state of their own, and the suppression lives
 * in one place.
 */
@Suppress("DEPRECATION")
@Composable
fun CampfireSlider(
    modifier: Modifier = Modifier,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) = Slider(
    modifier = modifier,
    value = value,
    onValueChange = onValueChange,
    valueRange = valueRange,
    steps = steps,
)
