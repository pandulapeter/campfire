/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * A row that is one switch. Flipping it is felt, on and off alike, as a switch of the platform's own is on both phone
 * platforms - Material's draws the change and leaves the hand out of it. A description that changes with another switch
 * cross-fades into the new one while the row grows or shrinks to it.
 */
@Composable
fun SwitchListItem(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    isChecked: Boolean,
    isEnabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val alpha by animateFloatAsState(if (isEnabled) 1f else 0.5f)
    Row(
        modifier = modifier
            .padding(horizontal = ROW_SHAPE_INSET)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(value = isChecked, enabled = isEnabled, role = Role.Switch) { value ->
                hapticFeedback.performHapticFeedback(if (value) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onCheckedChange(value)
            }
            .alpha(alpha)
            .defaultMinSize(minHeight = if (description == null) 56.dp else 72.dp)
            .padding(horizontal = LIST_ITEM_KEYLINE - ROW_SHAPE_INSET, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LIST_ITEM_KEYLINE),
    ) {
        // Not a ListItem: it top-aligns its trailing content once the description takes a third line, which left the
        // switch hanging at the top of the tallest rows instead of in the middle of them.
        Column(modifier = Modifier.weight(1f)) {
            WholeWordText(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (description != null) {
                AnimatedContent(
                    targetState = description,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                ) { shownDescription ->
                    WholeWordText(text = shownDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Switch(checked = isChecked, enabled = isEnabled, onCheckedChange = null)
    }
}
