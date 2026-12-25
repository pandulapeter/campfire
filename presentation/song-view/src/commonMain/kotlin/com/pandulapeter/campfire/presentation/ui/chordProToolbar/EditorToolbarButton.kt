/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_expand
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import org.jetbrains.compose.resources.painterResource

/**
 * One button of the [EditorToolbar]'s rows, which takes no focus, see there.
 *
 * @param hasMenu Whether the button opens a menu of choices rather than writing something at once, which a chevron
 *   after its label says.
 * @param icon Drawn in place of the [label], which then names the button for screen readers and its tooltip. It is as
 *   tall as a line of the label, so that a row of buttons keeps one height.
 * @param text Written after the [icon], where the button shows a setting at a glance (Who it’s for's instrument).
 */
@Composable
internal fun EditorToolbarButton(
    modifier: Modifier = Modifier,
    label: String,
    hasMenu: Boolean = false,
    icon: Painter? = null,
    text: String? = null,
    shortcut: KeyShortcut? = null,
    onClick: () -> Unit,
) = CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
    CampfireTooltip(label = label.takeIf { icon != null }, shortcut = shortcut) {
        Surface(
            modifier = modifier.focusProperties { canFocus = false },
            onClick = onClick,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Row(
                modifier = Modifier.padding(
                    start = if (icon == null) BUTTON_HORIZONTAL_PADDING else BUTTON_ICON_HORIZONTAL_PADDING,
                    end = when {
                        hasMenu -> BUTTON_MENU_END_PADDING
                        icon == null -> BUTTON_HORIZONTAL_PADDING
                        else -> BUTTON_ICON_HORIZONTAL_PADDING
                    },
                    top = BUTTON_VERTICAL_PADDING,
                    bottom = BUTTON_VERTICAL_PADDING,
                ),
                horizontalArrangement = Arrangement.spacedBy(BUTTON_ICON_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon == null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                } else {
                    Icon(
                        modifier = Modifier.size(with(LocalDensity.current) { drawnLineHeight(MaterialTheme.typography.labelLarge) }),
                        painter = icon,
                        contentDescription = label,
                    )
                    if (text != null) {
                        Text(
                            // The icon's description names the setting already.
                            modifier = Modifier.padding(start = BUTTON_ICON_TEXT_GAP).clearAndSetSemantics {},
                            text = text,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
                if (hasMenu) {
                    Icon(
                        modifier = Modifier.size(BUTTON_ICON_SIZE),
                        painter = painterResource(Res.drawable.ic_expand),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

private val BUTTON_HORIZONTAL_PADDING = 12.dp
private val BUTTON_MENU_END_PADDING = 8.dp
private val BUTTON_ICON_HORIZONTAL_PADDING = 8.dp
private val BUTTON_VERTICAL_PADDING = 8.dp
private val BUTTON_ICON_GAP = 2.dp
private val BUTTON_ICON_TEXT_GAP = 4.dp
private val BUTTON_ICON_SIZE = 18.dp
