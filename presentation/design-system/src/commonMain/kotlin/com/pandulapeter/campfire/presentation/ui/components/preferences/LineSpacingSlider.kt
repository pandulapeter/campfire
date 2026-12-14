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
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_line_spacing
import com.pandulapeter.campfire.presentation.ui.components.CampfireSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import kotlin.math.roundToInt

/**
 * How far apart a song's lines are set, in [LineSpacing]'s steps: the reader's (the Preferences' Song page) and the PDF's
 * (the export screen), each a setting of its own. A slider of steps, as Sepia's is: every step lays the song out anew,
 * so a continuous one would do that on every frame of a drag, and each step reaches the song as it is crossed, so the
 * song behind the Preferences sheet, or the PDF's preview, shows where the thumb is.
 *
 * @param description What the slider does, where the screen it is on explains its settings.
 */
@Composable
fun LineSpacingSlider(
    modifier: Modifier = Modifier,
    lineSpacing: Int,
    description: String? = null,
    onLineSpacingChanged: (Int) -> Unit,
) = SettingsSubsection(
    modifier = modifier,
    title = stringResource(Res.string.settings_line_spacing),
    description = description,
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
