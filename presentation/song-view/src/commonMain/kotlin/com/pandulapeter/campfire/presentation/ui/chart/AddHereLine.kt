/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * The one control that adds a section at a place of a chart: a plus on a hairline, before the first section, between
 * every two, and after the last, on the song editor's Visual pane (`AddBetweenParts`, `VisualSong`) and the Backing
 * screen's chart ([BackingChordLane]) alike, so that the two never drift apart. Each hangs its own menu from the plus
 * ([menu], handed the button to open it from): what can go there differs, the control does not. Always shown, since a
 * touch screen has no hover to reveal it. The button is smaller than others ([BUTTON_SIZE]), so that the sections are not
 * pushed a button's height apart; the line is as tall as it is, since a section's surface (`DraggedSection`) clips a
 * ripple reaching past it.
 */
@Composable
internal fun AddHereLine(
    modifier: Modifier = Modifier,
    menu: @Composable (button: @Composable (open: () -> Unit) -> Unit) -> Unit,
) = Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = MaterialTheme.colorScheme.outlineVariant
    HorizontalDivider(modifier = Modifier.weight(1f), color = color)
    menu { open ->
        CampfireIconButton(
            modifier = Modifier.size(BUTTON_SIZE),
            icon = painterResource(Res.drawable.ic_add),
            label = stringResource(Res.string.visual_add_here),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = open,
        )
    }
    HorizontalDivider(modifier = Modifier.weight(1f), color = color)
}

private val BUTTON_SIZE = 32.dp
