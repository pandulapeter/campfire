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

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun RadioListItem(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    isSelected: Boolean,
    isEnabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
    onSelected: () -> Unit,
) = CampfireListItem(
    modifier = modifier,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    headlineContent = { SearchableText(text = title, autoSize = LocalTextStyle.current.fontSize.shrinkToFit(wrapsFirst = true)) },
    supportingContent = description?.let { { SearchableText(text = it, autoSize = LocalTextStyle.current.fontSize.shrinkToFit(wrapsFirst = true)) } },
    leadingContent = { RadioButton(selected = isSelected, enabled = isEnabled, onClick = null) },
    trailingContent = trailingContent,
    isEnabled = isEnabled,
    isSelected = isSelected,
    onClick = onSelected,
)
