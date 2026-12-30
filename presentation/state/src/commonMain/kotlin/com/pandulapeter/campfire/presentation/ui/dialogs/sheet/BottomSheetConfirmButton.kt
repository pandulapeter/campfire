/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import kotlinx.coroutines.launch

/**
 * The filled confirmation action shared by forms in a sheet's header. It does nothing once the sheet has started
 * closing ([LocalIsSheetClosing]), and keeps its look while it slides away with it,
 * but greys while the form waits long for its write.
 *
 * @param isSaveShortcut Whether Ctrl / Cmd + S presses it too ([LocalSheetSaveShortcut]), which every Save, Create and
 *   Done does; an action that destroys something is not pressed by a key that only ever means keeping it.
 */
@Composable
fun BottomSheetConfirmButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    isSaveShortcut: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable () -> Unit,
) {
    val isClosing = LocalIsSheetClosing.current
    val isWaiting = LocalSheetConfirmation.current?.isWaiting == true
    val saveShortcut = LocalSheetSaveShortcut.current
    if (saveShortcut != null && isSaveShortcut) {
        val overlayState = LocalOverlayState.current
        val scope = rememberCoroutineScope()
        val currentOnClick by rememberUpdatedState(onClick)
        val isEnabled by rememberUpdatedState(enabled)
        DisposableEffect(saveShortcut) {
            val click: () -> Unit = { if (isEnabled && !isClosing()) currentOnClick() }
            val action: () -> Unit = {
                // A press on the button ends the typing into a stepper on its way; the key has to, or the digits typed on
                // the way to a number (45 of 450) would be what is saved.
                val wasTyping = overlayState.isValueBeingTyped
                overlayState.endValueTyping()
                if (wasTyping) {
                    // What ending the typing set may be what enables this button, and its onClick may read it: both are the
                    // next composition's, so the click waits for it, scheduled at once by the notification.
                    Snapshot.sendApplyNotifications()
                    scope.launch {
                        withFrameNanos { }
                        click()
                    }
                } else {
                    click()
                }
            }
            saveShortcut.action = action
            onDispose { if (saveShortcut.action === action) saveShortcut.action = null }
        }
    }
    // Named by its own text, so the tooltip is only the keys, where they press it.
    CampfireTooltip(label = null, shortcut = KeyShortcut.SAVE.takeIf { saveShortcut != null && isSaveShortcut }) {
        Button(
            modifier = Modifier.padding(start = 4.dp, end = 8.dp),
            onClick = { if (!isClosing()) onClick() },
            enabled = enabled && !isWaiting,
            colors = colors,
        ) { content() }
    }
}
