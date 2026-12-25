/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText

/**
 * An entry of the app's dropdown menus, its hover and press feedback rounded as every row's and tab's is: Material's
 * plain entry draws it as a rectangle reaching the menu's edges. The rounded shape stays [MENU_ITEM_INSET] off those
 * edges, and the entry's padding is that much smaller, so its text and icons stay where Material puts them.
 */
@Composable
fun CampfireMenuItem(
    modifier: Modifier = Modifier,
    text: @Composable () -> Unit,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val padding = MenuDefaults.DropdownMenuItemContentPadding
    DropdownMenuItem(
        modifier = modifier.padding(horizontal = MENU_ITEM_INSET),
        onClick = onClick,
        text = text,
        shape = MaterialTheme.shapes.medium,
        leadingIcon = leadingIcon,
        trailingContent = trailingIcon,
        enabled = enabled,
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(layoutDirection) - MENU_ITEM_INSET,
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(layoutDirection) - MENU_ITEM_INSET,
            bottom = padding.calculateBottomPadding(),
        ),
    )
}

/** An entry that is only its name, whose words are never broken inside ([WholeWordText]). */
@Composable
fun CampfireMenuItem(
    modifier: Modifier = Modifier,
    text: String,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = CampfireMenuItem(
    modifier = modifier,
    text = { WholeWordText(text = text) },
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    enabled = enabled,
    onClick = onClick,
)

/** How far an entry's rounded feedback stays off the menu's edges: the menu's own corners are small and close. */
private val MENU_ITEM_INSET = 4.dp
