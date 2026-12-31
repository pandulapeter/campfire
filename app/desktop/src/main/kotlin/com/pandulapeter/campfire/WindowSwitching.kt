/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.WindowPlacement
import java.awt.Frame
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.awt.event.KeyEvent

/**
 * Has Cmd+` switch between the app's window ([appWindow]) and the audience's ([window]) while either is in macOS's full
 * screen. AppKit switches an app's windows by that key, but neither to one in full screen nor from it, each being in a space
 * of its own, and Cmd+Tab knows apps only: without this the audience's window could not be got back to once another space is
 * in front. Raising a window shows its space.
 *
 * Between two ordinary windows the key is left to AppKit, since both answering it would switch right back.
 */
@Composable
internal fun SwitchFullScreenWindowsEffect(window: ComposeWindow, appWindow: ComposeWindow?) {
    if (!isMacOs || appWindow == null) return
    DisposableEffect(window, appWindow) {
        val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        val dispatcher = KeyEventDispatcher { event ->
            if (event.id == KeyEvent.KEY_PRESSED && event.isMetaDown && event.keyCode == KeyEvent.VK_BACK_QUOTE) {
                val other = when (focusManager.focusedWindow) {
                    appWindow -> window
                    window -> appWindow
                    else -> null
                }
                if (window.placement == WindowPlacement.Fullscreen || appWindow.placement == WindowPlacement.Fullscreen) other?.raise()
            }
            false
        }
        focusManager.addKeyEventDispatcher(dispatcher)
        onDispose { focusManager.removeKeyEventDispatcher(dispatcher) }
    }
}

/** Brings the window in front of the others, out of the Dock or the taskbar too, where [Frame.toFront] alone leaves it. */
internal fun ComposeWindow.raise() {
    if (extendedState and Frame.ICONIFIED != 0) extendedState = extendedState and Frame.ICONIFIED.inv()
    // The audience's window may have opened without (AudienceWindow), which toFront goes by too.
    isAutoRequestFocus = true
    toFront()
    requestFocusWithin()
}

/**
 * Gives the window the focus, to whatever in it had it last. Asked for by the window itself it is the window's, not that of a
 * sheet open in it, which is a component of its own and would hear no key, Escape among them, until it is clicked.
 */
internal fun Window.requestFocusWithin() = (mostRecentFocusOwner ?: this).requestFocus()
