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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_info
import com.pandulapeter.campfire.presentation.resources.visual_hint
import com.pandulapeter.campfire.presentation.resources.visual_hint_dismiss
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * How the Visual pane's song is edited, said once above its first part: chords added over the words, the words typed,
 * chords and sections dragged, under [note] (the development note, read first) where given. Its close button dismisses
 * it for good ([onDismiss]). As wide as a part's head at most.
 */
@Composable
internal fun VisualHintCard(
    modifier: Modifier = Modifier,
    note: String?,
    onDismiss: () -> Unit,
) = Surface(
    modifier = modifier.padding(vertical = 8.dp).widthIn(max = PART_HEAD_MAX_WIDTH).fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Row(
        modifier = Modifier.padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(Res.drawable.ic_info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            note?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(Res.string.visual_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_clear),
            label = stringResource(Res.string.visual_hint_dismiss),
            onClick = onDismiss,
            iconModifier = Modifier.size(20.dp),
        )
    }
}
