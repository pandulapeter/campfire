/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_development_note
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.components.WarningCard

/**
 * The note above the Visual pane's song that the pane itself is still being worked on, and that Text does whatever it
 * cannot do yet. It has no close button: it stands for as long as the pane is unfinished, and says so of the editor,
 * never of the song. As wide as a part's head at most.
 */
@Composable
internal fun VisualDevelopmentNote(
    modifier: Modifier = Modifier,
) = WarningCard(
    modifier = modifier.padding(vertical = 8.dp).widthIn(max = PART_HEAD_MAX_WIDTH),
    text = stringResource(Res.string.visual_development_note),
)
