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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics

/**
 * Material's Expressive list item as every row of the app draws it. A row that does something on a press hands it here
 * as [onClick] rather than in its modifier: the item clips its ripple to its shape, which a click in the modifier,
 * outside that shape, would draw as a plain rectangle. The shape is the one in every state, the theme's medium, as the
 * other controls' hover and press feedback is: Material's would round further as a pointer arrives, so that a row's
 * highlight changed its corners as it faded in while a button's or a tab's did not.
 * Its leading and trailing content stay centered however many lines its text takes, where Material moves them to the top.
 *
 * @param isSelected Set for a row that is one choice among several (a radio row): the item draws and announces the
 *   choice. Only read with [onClick].
 * @param onClickLabel What a screen reader says a press does, where the row's title alone does not say it.
 */
@Composable
fun CampfireListItem(
    modifier: Modifier = Modifier,
    headlineContent: @Composable () -> Unit,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    colors: ListItemColors = ListItemDefaults.colors(),
    isEnabled: Boolean = true,
    isSelected: Boolean? = null,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val contentPadding = insetContentPadding()
    val shape = MaterialTheme.shapes.medium
    val shapes = ListItemDefaults.shapes(
        shape = shape,
        selectedShape = shape,
        pressedShape = shape,
        focusedShape = shape,
        hoveredShape = shape,
        draggedShape = shape,
    )
    // A disabled row keeps its container, which Material paints in the surface color whatever the row stands on.
    val itemColors = colors.copy(disabledContainerColor = colors.containerColor)
    val insetModifier = modifier.padding(horizontal = ROW_SHAPE_INSET)
    when {
        onClick == null -> ListItem(
            modifier = insetModifier,
            enabled = isEnabled,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            verticalAlignment = Alignment.CenterVertically,
            shapes = shapes,
            colors = itemColors,
            contentPadding = contentPadding,
            content = headlineContent,
        )
        isSelected != null -> ListItem(
            selected = isSelected,
            onClick = onClick,
            modifier = insetModifier.clickLabel(onClickLabel, onClick),
            enabled = isEnabled,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            verticalAlignment = Alignment.CenterVertically,
            shapes = shapes,
            colors = itemColors,
            contentPadding = contentPadding,
            content = headlineContent,
        )
        else -> ListItem(
            onClick = onClick,
            modifier = insetModifier.clickLabel(onClickLabel, onClick),
            enabled = isEnabled,
            overlineContent = overlineContent,
            supportingContent = supportingContent,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            verticalAlignment = Alignment.CenterVertically,
            shapes = shapes,
            colors = itemColors,
            contentPadding = contentPadding,
            content = headlineContent,
        )
    }
}

/**
 * Material's padding with [ROW_SHAPE_INSET] taken off each side, which the row's modifier adds outside its shape
 * instead: the rounded shape a press draws keeps clear of the list's edges while the row's content stays where it was.
 */
@Composable
private fun insetContentPadding(): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val padding = ListItemDefaults.ContentPadding
    return PaddingValues(
        start = padding.calculateStartPadding(layoutDirection) - ROW_SHAPE_INSET,
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(layoutDirection) - ROW_SHAPE_INSET,
        bottom = padding.calculateBottomPadding(),
    )
}

/** Material's clickable list item takes no click label, so it is given to the row's merged semantics from outside. */
private fun Modifier.clickLabel(label: String?, onClick: () -> Unit) = if (label == null) {
    this
} else {
    semantics {
        onClick(label = label) {
            onClick()
            true
        }
    }
}
