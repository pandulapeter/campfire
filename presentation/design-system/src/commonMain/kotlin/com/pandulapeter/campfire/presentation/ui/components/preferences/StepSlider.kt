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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.CampfireSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import kotlin.math.roundToInt

/**
 * A setting of a few steps of how a song is laid out. A slider of steps, as Sepia's is: every step lays the song out anew,
 * so a continuous one would do that on every frame of a drag, and each step reaches the song as it is crossed, so the
 * song behind the Preferences sheet, or the PDF's preview, shows where the thumb is.
 *
 * @param description What the slider does, where the screen it is on explains its settings.
 */
@Composable
internal fun StepSlider(
    modifier: Modifier = Modifier,
    title: String,
    description: String?,
    step: Int,
    range: IntRange,
    onStepChanged: (Int) -> Unit,
) = SettingsSubsection(
    modifier = modifier,
    title = title,
    description = description,
) {
    CampfireSlider(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { contentDescription = title },
        value = step.toFloat(),
        onValueChange = { value -> value.roundToInt().let { if (it != step) onStepChanged(it) } },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1,
    )
}
