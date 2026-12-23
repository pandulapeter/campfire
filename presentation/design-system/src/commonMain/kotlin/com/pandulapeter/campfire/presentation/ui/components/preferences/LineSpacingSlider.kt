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
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_line_spacing

/**
 * How far apart a song's lines are set, in [LineSpacing]'s steps: the reader's (the Preferences' Song page) and the PDF's
 * (the export screen), each a setting of its own.
 *
 * @param description What the slider does, where the screen it is on explains its settings.
 */
@Composable
fun LineSpacingSlider(
    modifier: Modifier = Modifier,
    lineSpacing: Int,
    description: String? = null,
    onLineSpacingChanged: (Int) -> Unit,
) = StepSlider(
    modifier = modifier,
    title = stringResource(Res.string.settings_line_spacing),
    description = description,
    step = lineSpacing,
    range = LineSpacing.MIN..LineSpacing.MAX,
    onStepChanged = onLineSpacingChanged,
)
