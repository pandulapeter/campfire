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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * The gap over a part of the Visual pane: a plus on a hairline, opening Add ([AddMenu]) for what goes right there, a
 * section ([onSectionAdded], [onChorusRepeated]) and, but over the song's first part ([isChangeOffered]), a tempo, time
 * signature, or key change holding from there on too. The button's touch target reaches past the gap, laid
 * out [GAP_HEIGHT] tall, so that the song's parts are not pushed a button's height apart.
 */
@Composable
internal fun AddBetweenParts(
    metadata: ChordProMetadata,
    pictureAfter: Int,
    isChangeOffered: Boolean,
    onSectionAdded: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    onAdded: (PartAddition) -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = minOf(GAP_HEIGHT.roundToPx(), placeable.height)
        layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
    },
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = MaterialTheme.colorScheme.outlineVariant
    HorizontalDivider(modifier = Modifier.weight(1f), color = color)
    AddMenu(
        metadata = metadata,
        pictureAfter = pictureAfter,
        onAdded = onAdded,
        isChangeOffered = isChangeOffered,
        onSectionAdded = onSectionAdded,
        onChorusRepeated = onChorusRepeated,
    ) { open ->
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_add),
            label = stringResource(Res.string.visual_add_here),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = open,
        )
    }
    HorizontalDivider(modifier = Modifier.weight(1f), color = color)
}

private val GAP_HEIGHT = 24.dp
