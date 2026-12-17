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
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * signature, or key change holding from there on too. The button is smaller than
 * others ([BUTTON_SIZE]), so that the parts are not pushed a button's height apart; the gap is as tall as it is, since the
 * part's surface (`DraggedSection`) clips a ripple reaching past it.
 */
@Composable
internal fun AddBetweenParts(
    metadata: ChordProMetadata,
    pictureAfter: () -> Int,
    isChangeOffered: Boolean,
    onSectionAdded: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    onAdded: (PartAddition) -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth(),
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
