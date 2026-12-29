/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.settingsPage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.components.controls.ColorChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.LabeledControlRow
import com.pandulapeter.campfire.presentation.ui.components.controls.SWATCH_RING_ROOM

/**
 * A setting whose control does not fit at the end of a row - a segmented choice, the color discs, a list of radio
 * buttons - and so goes under its name instead. The name and the description are set the way a list item sets its
 * headline and supporting text, since that is what they are: the row next to it is a switch with the same two lines.
 *
 * @param controlGap The gap between the text and the control, another for one that brings room of its own along its top
 *   ([COLOR_SUBSECTION_CONTROL_GAP]).
 */
@Composable
fun SettingsSubsection(
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    shouldApplyPadding: Boolean = true,
    controlGap: Dp = SUBSECTION_CONTROL_GAP,
    content: @Composable () -> Unit,
) = Column(modifier = modifier.padding(vertical = if (shouldApplyPadding) SUBSECTION_PADDING else 0.dp)) {
    title?.let {
        WholeWordText(
            modifier = Modifier.padding(horizontal = 16.dp),
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    description?.let {
        WholeWordText(
            modifier = Modifier.padding(horizontal = 16.dp),
            text = it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Column(modifier = Modifier.padding(top = controlGap)) { content() }
}

/** The room a [SettingsSubsection] keeps above and below itself, which is what a list item pads itself by. */
private val SUBSECTION_PADDING = 12.dp

/** The gap between the text of a [SettingsSubsection] and its control, and of a stacked [LabeledControlRow]. */
internal val SUBSECTION_CONTROL_GAP = 12.dp

/** The same gap over a [ColorChoice], less the room each disc keeps for its ring, so that the discs stand as far down. */
val COLOR_SUBSECTION_CONTROL_GAP = SUBSECTION_CONTROL_GAP - SWATCH_RING_ROOM
