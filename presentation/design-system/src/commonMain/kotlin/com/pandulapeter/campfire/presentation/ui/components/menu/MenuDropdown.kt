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

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.pandulapeter.campfire.presentation.ui.components.PopupRoom
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The dropdown of an [OverflowMenu]: Material's menu popup, placed by [MenuPositionProvider] rather than by Material's
 * own dropdown, whose placing cannot be handed a side, and drawn as Material's dropdown is drawn.
 *
 * Material's dropdown pads the entries above and below outside their scroll, so a menu that scrolls would cut its entries
 * off at a blank strip on either edge; the padding is drawn inside the scroll instead (the spacers around the content).
 * The arrow keys walk the entries as they do in Material's dropdown on the desktop, from a focus target the menu takes
 * as it opens where it takes the focus at all, since a key pressed while nothing in a popup has the focus reaches none
 * of its content.
 *
 * @param anchor Where the menu hangs from, in the window, null before it has been placed; read while the menu is measured.
 */
@Composable
internal fun MenuDropdown(
    isShown: Boolean,
    isFocusable: Boolean,
    popupRoom: PopupRoom,
    anchor: () -> Rect?,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val bounds = remember(popupRoom, anchor, density) { { anchor()?.let { popupRoom.menuBounds(density, it) } } }
    val positionProvider = remember(bounds) { MenuPositionProvider(bounds = bounds) }
    DropdownMenuPopup(
        expanded = isShown,
        onDismissRequest = onDismissRequest,
        popupPositionProvider = positionProvider,
        properties = PopupProperties(focusable = isFocusable),
    ) {
        val focusManager = LocalFocusManager.current
        val inputModeManager = LocalInputModeManager.current
        val focusRequester = remember { FocusRequester() }
        if (isFocusable) {
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
        }
        Surface(
            modifier = Modifier
                .onKeyEvent { event ->
                    val direction = when (event.key) {
                        Key.DirectionDown -> FocusDirection.Next
                        Key.DirectionUp -> FocusDirection.Previous
                        else -> return@onKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown) {
                        inputModeManager.requestInputMode(InputMode.Keyboard)
                        focusManager.moveFocus(direction)
                    }
                    true
                }
                .then(if (isFocusable) Modifier.focusRequester(focusRequester).focusTarget() else Modifier),
            // The entries' rounded feedback (CampfireMenuItem) is the medium shape 4 dp in from the menu's edges, so the
            // menu's corners are that much rounder, keeping the gap between the two even around the corner.
            shape = MaterialTheme.shapes.large,
            color = MenuDefaults.containerColor,
            tonalElevation = MenuDefaults.TonalElevation,
            shadowElevation = MenuDefaults.ShadowElevation,
        ) {
            Column(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val contentHeight = measurable.maxIntrinsicHeight(constraints.maxWidth)
                        // The window's room until the anchor is placed: the scrolling content needs a finite height, which
                        // the iOS popup layer's constraints are not after a rotation.
                        val limit = bounds()?.let { menuHeightLimit(contentHeight, it) } ?: popupRoom.bottomPx(this)
                        val height = cutMenuHeightPx(
                            limit = limit,
                            contentHeight = contentHeight,
                            padding = MENU_VERTICAL_PADDING.roundToPx(),
                            entryHeight = MENU_ENTRY_HEIGHT.roundToPx(),
                        )
                        val placeable = measurable.measure(constraints.copy(maxHeight = minOf(constraints.maxHeight, height)))
                        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                    }
                    .width(IntrinsicSize.Max)
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(modifier = Modifier.height(MENU_VERTICAL_PADDING))
                content()
                Spacer(modifier = Modifier.height(MENU_VERTICAL_PADDING))
            }
        }
    }
}

/** Where a menu hanging from [anchor] (in the window) stands against the room this leaves it. */
internal fun PopupRoom.menuBounds(density: Density, anchor: Rect) = with(density) {
    MenuBounds(
        anchorTop = floor(anchor.top).toInt(),
        anchorBottom = ceil(anchor.bottom).toInt(),
        top = topPx(density),
        bottom = bottomPx(density),
        margin = MENU_EDGE_MARGIN.roundToPx(),
        minimum = MIN_ANCHORED_MENU_HEIGHT.roundToPx(),
    )
}

/**
 * The height a menu of [contentHeight] takes where it may be [limit] tall: one that has to scroll ends in the middle of an
 * entry, since a menu has no scroll bar and one cut between two entries looks like the whole of it.
 */
internal fun cutMenuHeightPx(limit: Int, contentHeight: Int, padding: Int, entryHeight: Int): Int {
    if (contentHeight <= limit) return limit
    val entries = (limit - 2 * padding - entryHeight / 2) / entryHeight
    return if (entries < 1) limit else 2 * padding + entries * entryHeight + entryHeight / 2
}

/** Material's own padding above and below a dropdown's entries (its `DropdownMenuVerticalPadding`, internal). */
private val MENU_VERTICAL_PADDING = 8.dp

/** The height of a [CampfireMenuItem] on one line. */
private val MENU_ENTRY_HEIGHT = 48.dp

/** How far a menu keeps from the edge of the room it hangs in: the keyboard's top, or the window's insets. */
private val MENU_EDGE_MARGIN = 8.dp

/** One menu entry, with the menu's padding above and below it. */
private val MIN_ANCHORED_MENU_HEIGHT = 64.dp
