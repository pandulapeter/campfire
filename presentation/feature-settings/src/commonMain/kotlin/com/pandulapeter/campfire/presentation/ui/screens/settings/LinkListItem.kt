/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText

/**
 * A row of Settings that leads somewhere: a link, or a flow such as setting the app up again.
 *
 * @param isEnabled False for a link that leads nowhere yet, which stays in its list, dimmed, with [description]
 *   saying why: a store the app has not reached.
 * @param onClick Null for a row of a list of links that is not one itself - the web build's own entry, whose address
 *   is the page it is already on - which is drawn at full strength, but with nothing to tap.
 */
@Composable
internal fun LinkListItem(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    icon: Painter,
    isEnabled: Boolean = true,
    onClick: (() -> Unit)?,
) = CampfireListItem(
    modifier = modifier,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    headlineContent = { WholeWordText(text = title) },
    supportingContent = description?.let { { WholeWordText(text = it) } },
    leadingContent = {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    },
    isEnabled = isEnabled,
    onClick = onClick,
)
