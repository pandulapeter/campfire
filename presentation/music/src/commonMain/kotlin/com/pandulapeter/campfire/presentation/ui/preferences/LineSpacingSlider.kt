/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_line_spacing
import com.pandulapeter.campfire.presentation.resources.settings_line_spacing_description
import com.pandulapeter.campfire.presentation.ui.components.CampfireSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import kotlin.math.roundToInt

/**
 * How far apart a song's lines are read ([LineSpacing]). A slider of steps, as Sepia's is: every step lays the song out
 * anew, so a continuous one would do that on every frame of a drag, and each step reaches the song as it is crossed, so
 * the song behind the Preferences sheet shows where the thumb is.
 */
@Composable
internal fun LineSpacingSlider(
    lineSpacing: Int,
    onLineSpacingChanged: (Int) -> Unit,
) = SettingsSubsection(
    title = stringResource(Res.string.settings_line_spacing),
    description = stringResource(Res.string.settings_line_spacing_description),
) {
    val sliderDescription = stringResource(Res.string.settings_line_spacing)
    CampfireSlider(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { contentDescription = sliderDescription },
        value = lineSpacing.toFloat(),
        onValueChange = { value -> value.roundToInt().let { if (it != lineSpacing) onLineSpacingChanged(it) } },
        valueRange = LineSpacing.MIN.toFloat()..LineSpacing.MAX.toFloat(),
        steps = LineSpacing.MAX - LineSpacing.MIN - 1,
    )
}
