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

import com.pandulapeter.campfire.presentation.ui.components.LocalPopupRoom
import com.pandulapeter.campfire.presentation.ui.components.rememberPopupRoom
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.PopupProperties
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * The popup behind app bar and overflow buttons, and the one place that knows whether one is open: a
 * [DropdownMenu] keeps that next to the button that opened it, inside the composition, where the desktop window's
 * key handler (`CampfireViewModel.handleKeyEvent`) cannot see it, so it counts itself into the [OverlayState] - and an
 * Escape pressed with a menu up belongs to the menu rather than to the back stack.
 *
 * @param state Whether the menu is open, hoisted only where something other than [button] opens it too.
 * @param isFocusable False for a menu that writes into a text field which is being typed into (the editor's toolbar):
 *   a popup that takes the focus takes it out of the field, which closes the keyboard under the menu on every tap. Such
 *   a menu hears no back press or Escape of its own, so it is closed by a back handler of its own instead, and by the app's
 *   root on Escape (`OverlayState.closeUnfocusedMenu`), before the field passes the key on.
 * @param button The button that opens the menu, handed the way to open it.
 * @param content The entries of the menu. Actions that should close it use the handed [OverflowMenuState.select]
 *   helper; choices that keep it open act directly.
 */
@Composable
fun OverflowMenu(
    modifier: Modifier = Modifier,
    state: OverflowMenuState = rememberOverflowMenuState(),
    isFocusable: Boolean = true,
    button: @Composable (open: () -> Unit) -> Unit,
    content: @Composable (select: (action: () -> Unit) -> Unit) -> Unit,
) {
    // Read the app window before entering the popup: its scrolling content needs a finite height even when the iOS popup
    // layer supplies unbounded constraints after rotation. Overlapping keyboard and safe-area insets are counted once,
    // and the limit follows window resizing and keyboard changes, read while the menu is measured (see PopupRoom).
    val popupRoom = LocalPopupRoom.current ?: rememberPopupRoom()
    // A menu is a window of its own, which the update required screen cannot cover; it is left open in its state and
    // comes back if that screen ever goes, see LocalIsCoveredByRequiredUpdate.
    val overlayState = LocalOverlayState.current
    val isShown = state.isExpanded && !LocalIsCoveredByRequiredUpdate.current
    LocalMenuTour.current?.let { menuTour ->
        DisposableEffect(menuTour, state) {
            menuTour.add(state)
            onDispose { menuTour.remove(state) }
        }
    }
    if (isShown) {
        // Counted for as long as the menu is up, and given back by whatever takes it away - a choice, a click
        // outside it, or the row it hangs from leaving the list.
        // Keyed on the state it counted into, so that the close goes to the same one even if the app is handed another
        // while the menu is up.
        DisposableEffect(overlayState, isFocusable) {
            val dismiss = state::dismiss
            overlayState.onMenuOpened()
            if (!isFocusable) overlayState.onUnfocusedMenuOpened(dismiss)
            onDispose {
                overlayState.onMenuClosed()
                if (!isFocusable) overlayState.onUnfocusedMenuClosed(dismiss)
            }
        }
    }
    // Where the menu hangs from, followed only while it is up and read while it is measured, so that a button moving under
    // its open menu (the editor's Shortcuts unfolding as Ctrl / Cmd + Shift + I opens the Image menu) sizes it again.
    var anchor by remember { mutableStateOf<Rect?>(null) }
    Box(
        modifier = modifier.then(
            if (isShown) Modifier.onGloballyPositioned { anchor = Rect(it.positionInWindow(), it.size.toSize()) } else Modifier,
        ),
    ) {
        button(state::open)
        DropdownMenu(
            // Material pads the entries above and below outside their scroll, so a menu that scrolls cuts its entries
            // off at a blank strip on either edge. The padding is drawn inside the scroll instead (the spacers around the
            // content): Material's own is measured and then placed outside the menu, which its surface clips away.
            modifier = Modifier.layout { measurable, constraints ->
                val padding = MENU_VERTICAL_PADDING.roundToPx()
                val limit = cutMenuHeightPx(
                    limit = popupRoom.menuHeightPx(this, anchor),
                    contentHeight = measurable.maxIntrinsicHeight(constraints.maxWidth) - 2 * padding,
                    padding = padding,
                    entryHeight = MENU_ENTRY_HEIGHT.roundToPx(),
                )
                val placeable = measurable.measure(
                    constraints.copy(
                        minHeight = minOf(constraints.minHeight, limit) + 2 * padding,
                        maxHeight = minOf(constraints.maxHeight, limit) + 2 * padding,
                    ),
                )
                layout(placeable.width, placeable.height - 2 * padding) { placeable.placeRelative(0, -padding) }
            },
            expanded = isShown,
            onDismissRequest = state::dismiss,
            // The entries' rounded feedback (CampfireMenuItem) is the medium shape 4 dp in from the menu's edges, so the
            // menu's corners are that much rounder, keeping the gap between the two even around the corner.
            shape = MaterialTheme.shapes.large,
            properties = PopupProperties(focusable = isFocusable),
        ) {
            Spacer(modifier = Modifier.height(MENU_VERTICAL_PADDING))
            content(state::select)
            Spacer(modifier = Modifier.height(MENU_VERTICAL_PADDING))
        }
    }
    if (!isFocusable) {
        NavigationBackHandler(
            state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            isBackEnabled = isShown,
            onBackCompleted = state::dismiss,
        )
    }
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

/**
 * Material's own padding above and below a dropdown's entries (its `DropdownMenuVerticalPadding`, internal), which the
 * menu draws inside its scroll instead.
 */
private val MENU_VERTICAL_PADDING = 8.dp

/** The height of a [CampfireMenuItem] on one line. */
private val MENU_ENTRY_HEIGHT = 48.dp

/**
 * Whether an [OverflowMenu] is open. A song row on the songs screen and in a setlist holds its own, because a long press on the row
 * opens the very menu its overflow button does, hanging from that button, rather than showing the same entries in a
 * different way.
 */
@Stable
class OverflowMenuState {

    var isExpanded by mutableStateOf(false)
        private set

    fun open() {
        isExpanded = true
    }

    fun dismiss() {
        isExpanded = false
    }

    /**
     * Closes the menu and runs [action] - once per opening. The menu does not leave with the tap that chose an entry
     * but with the end of its exit animation, and until then every entry in it can still be tapped: a double tap on
     * "Export" would download the file twice. The state is written as the tap is handled, so the second tap of the
     * same gesture already reads it.
     */
    fun select(action: () -> Unit) {
        if (!isExpanded) return
        isExpanded = false
        action()
    }
}

@Composable
fun rememberOverflowMenuState() = remember { OverflowMenuState() }
