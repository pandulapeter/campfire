/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.shortcutKey
import com.pandulapeter.campfire.presentation.ui.components.swallowCharacterPaletteKey
import com.pandulapeter.campfire.presentation.ui.platform.rememberClipboardTextReader
import kotlinx.coroutines.launch

/**
 * Hears the app-wide shortcuts ([appShortcutOf]) on every platform with a keyboard, a hardware one on a phone or a
 * tablet included: at the root of the app, after everything under it (a field takes its own paste and Space, a focused
 * button its Space), and only the first press of a held key, since a held Space would start and stop the click thirty
 * times a second.
 *
 * Keys travel only along the focus path, and nothing on a list screen is focused while its search is closed, so the
 * root holds the focus itself whenever nothing under it does, a frame after it went: whatever took it has it by then.
 * Not while a dialog, a sheet or a menu is up, which hold their own and give it back as they go.
 * While something under it has the focus the root cannot take it back by a focus search: Android below 13 hands its back
 * key to the focused view first, and Compose spends a back key nobody consumes on moving the focus out to the nearest
 * focus target that can take it, which would be this one, so the key never reached the system's back and a screen that
 * takes the focus again (song details) could never be left. With no such target the key goes on to the system's back,
 * as it does from Android 13 on, which never shows it to the views.
 * The shortcuts a platform's shell hears itself ([LocalKeysLeftToShell]) are left alone, so that none is handled twice.
 */
@Composable
internal fun Modifier.appKeyboardShortcuts(viewModel: CampfireViewModel): Modifier {
    val keysLeftToShell = LocalKeysLeftToShell.current
    val focusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()
    val clipboard = rememberClipboardTextReader()
    // Only the handlers read these, so they are no state.
    val heldKeys = remember { mutableSetOf<Key>() }
    val lastPress = remember { KeyPress() }
    val dialogHost = viewModel.dialogHost
    val visibleDialog by dialogHost.visibleDialog.collectAsStateWithLifecycle()
    val isUncovered by rememberUpdatedState(visibleDialog == null && !dialogHost.overlayState.isAnyMenuOpen)
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo) { snapshotFlow { windowInfo.isWindowFocused }.collect { if (!it) heldKeys.clear() } }
    LaunchedEffect(focusRequester) {
        snapshotFlow { isUncovered }.collect { uncovered ->
            // A dialog, a sheet, or a menu holds the focus in a window of its own, where the root never loses it, so the
            // release of the keys that opened it (Ctrl / Cmd + slash) goes there, and still held here they would make the
            // next press of the same key read as a repeat.
            heldKeys.clear()
            if (uncovered && !lastPress.hasFocus) focusRequester.requestFocus()
        }
    }
    return this
        // In the preview pass and, but for the Backing screen's Space, never consumed, so that a release whatever took the
        // press still counts.
        .onPreviewKeyEvent { keyEvent ->
            when (keyEvent.type) {
                KeyEventType.KeyDown -> lastPress.isRepeat = !heldKeys.add(keyEvent.key)
                KeyEventType.KeyUp -> heldKeys.remove(keyEvent.key)
            }
            // A menu over a field typed into takes no focus, so the field hears the Escape meant for the menu; passed on,
            // Android would move the focus out of the field, ending its typing. Taken here first, its repeats and release too.
            if (keyEvent.key == Key.Escape) {
                if (keyEvent.type == KeyEventType.KeyDown) {
                    lastPress.isEscapeClosingMenu = dialogHost.overlayState.closeUnfocusedMenu() || lastPress.isRepeat && lastPress.isEscapeClosingMenu
                }
                if (lastPress.isEscapeClosingMenu) {
                    if (keyEvent.type == KeyEventType.KeyUp) lastPress.isEscapeClosingMenu = false
                    return@onPreviewKeyEvent true
                }
            }
            // Space plays and stops the Backing screen's backing whatever is focused there, so it is taken here, before a
            // focused button reads it as its own press; its release too, which would otherwise press that button.
            if (KeyShortcut.PLAY.matches(keyEvent) && viewModel.isBackingPlayedBySpace()) {
                if (keyEvent.type == KeyEventType.KeyDown && !lastPress.isRepeat) viewModel.playBackingByKey()
                return@onPreviewKeyEvent true
            }
            false
        }
        // After the held keys are noted, which count this key's press and release like any other's.
        .swallowCharacterPaletteKey()
        .onKeyEvent { keyEvent ->
            if (keyEvent.type != KeyEventType.KeyDown || lastPress.isRepeat) return@onKeyEvent false
            val shortcut = appShortcutOf(
                key = keyEvent.shortcutKey,
                isCtrlOrMeta = keyEvent.isCtrlPressed || keyEvent.isMetaPressed,
                isShift = keyEvent.isShiftPressed,
                isAlt = keyEvent.isAltPressed,
            )
            shortcut != null && shortcut.keyShortcut !in keysLeftToShell && viewModel.perform(shortcut, clipboard)
        }
        .focusRequester(focusRequester)
        .onFocusChanged { focusState ->
            lastPress.hasFocus = focusState.hasFocus
            lastPress.isFocusUnder = focusState.hasFocus && !focusState.isFocused
            if (!focusState.hasFocus) {
                heldKeys.clear()
                coroutineScope.launch {
                    withFrameNanos {}
                    if (isUncovered && !lastPress.hasFocus) focusRequester.requestFocus()
                }
            }
        }
        .focusProperties { canFocus = !lastPress.isFocusUnder }
        .focusTarget()
}

/**
 * The shortcuts the platform's shell answers itself, which [appKeyboardShortcuts] leaves alone: the web's, whose browser
 * acts on a key before Compose hears it. Provided by the shell around the app.
 */
internal val LocalKeysLeftToShell = staticCompositionLocalOf { emptySet<KeyShortcut>() }

/** What the key handlers note between them about the last key-down and the focus, read only by them. */
private class KeyPress {
    var isRepeat = false
    var hasFocus = false

    /** Whether something under the root has the focus, rather than the root itself. */
    var isFocusUnder = false

    /** Whether the Escape held closed a menu that takes no focus, whose release is taken too. */
    var isEscapeClosingMenu = false
}
