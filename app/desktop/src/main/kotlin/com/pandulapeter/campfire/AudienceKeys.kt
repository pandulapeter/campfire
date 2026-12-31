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
import java.awt.Frame
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener

/**
 * The audience's window as the keys pressed over it find it.
 *
 * @param isFilled Whether it fills a screen.
 * @param leaveFullScreen Makes it a window that can be moved again.
 * @param close Ends the presentation.
 */
internal class AudienceKeyWindow(val window: ComposeWindow, val isFilled: () -> Boolean, val leaveFullScreen: () -> Unit, val close: () -> Unit)

/**
 * Hands every key pressed over the audience's window to whatever of the app's holds the focus in [appWindow], so that a
 * pedal turns the pages wherever the last click went. The keyboard is the performer's, who cannot see which of the two
 * windows has the focus, so a key does the same over either. The audience's window keeps only what every window answers
 * itself: on macOS Cmd+W and Cmd+` ([SwitchFullScreenWindowsEffect]), elsewhere Alt+F4, and Escape where it [hides] the app,
 * as whoever presses it there sees nothing else to leave, and would be stuck.
 *
 * Composed for as long as the app's window is, since a key can be held for longer than the window it was pressed over.
 *
 * @param audience The audience's window now, or null while there is none.
 */
@Composable
internal fun PassKeysToAppEffect(keys: AudienceKeys, appWindow: ComposeWindow?, audience: () -> AudienceKeyWindow?) = DisposableEffect(appWindow) {
    val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    val dispatcher = KeyEventDispatcher { event ->
        val focused = focusManager.focusedWindow
        val shown = audience()?.takeIf { it.window == focused }
        if (appWindow == null || focused == null || shown == null && focused != appWindow) return@KeyEventDispatcher false
        when (keys.hear(event, over = focused) { if (shown == null) AudienceKeys.Listener.APP else listenerOf(event, shown, appWindow) }) {
            AudienceKeys.Listener.APP -> if (shown == null) return@KeyEventDispatcher false else appWindow.hear(event)
            AudienceKeys.Listener.SYSTEM -> return@KeyEventDispatcher false
            AudienceKeys.Listener.AUDIENCE -> if (shown != null && event.id == KeyEvent.KEY_PRESSED) {
                if (event.keyCode == KeyEvent.VK_ESCAPE) shown.leaveFullScreen() else shown.close()
            }
            null -> Unit
        }
        true
    }
    focusManager.addKeyEventDispatcher(dispatcher)
    onDispose { focusManager.removeKeyEventDispatcher(dispatcher) }
}

/**
 * Lets go in [appWindow] of the keys held over the audience's [window] as another program takes the focus from it, whose
 * releases never arrive: the app forgets the keys it takes for held only as its own window loses the focus.
 */
@Composable
internal fun ReleaseKeysWithFocusEffect(keys: AudienceKeys, window: ComposeWindow, appWindow: ComposeWindow?) = DisposableEffect(window, appWindow) {
    val focusListener = object : WindowFocusListener {
        override fun windowGainedFocus(event: WindowEvent) = Unit
        override fun windowLostFocus(event: WindowEvent) {
            if (event.oppositeWindow != null) return
            keys.releaseForApp().forEach { code ->
                appWindow?.hear(KeyEvent(appWindow, KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED))
            }
        }
    }
    window.addWindowFocusListener(focusListener)
    onDispose { window.removeWindowFocusListener(focusListener) }
}

private fun listenerOf(event: KeyEvent, audience: AudienceKeyWindow, appWindow: ComposeWindow) = when {
    event.keyCode == KeyEvent.VK_ESCAPE && audience.isFilled() && audience.window.hides(appWindow) -> AudienceKeys.Listener.AUDIENCE
    isMacOs && event.isMetaDown && event.keyCode == KeyEvent.VK_W -> AudienceKeys.Listener.AUDIENCE
    // Handed to the app's window, Alt+F4 would close nothing: the system closes only the window it was pressed over.
    !isMacOs && event.isAltDown && event.keyCode == KeyEvent.VK_F4 -> AudienceKeys.Listener.AUDIENCE
    isMacOs && event.isMetaDown && event.keyCode == KeyEvent.VK_BACK_QUOTE -> AudienceKeys.Listener.SYSTEM
    else -> AudienceKeys.Listener.APP
}

/**
 * Whether the performer sees nothing of [app] for this window, which fills a screen: the one the app is on, or any while the
 * app is minimized. Asked at every press, since both windows move. On Wayland no window knows its screen, so there it always does.
 */
private fun Window.hides(app: ComposeWindow) = isWayland || !app.isShowing || app.extendedState and Frame.ICONIFIED != 0 ||
    graphicsConfiguration?.device == app.graphicsConfiguration?.device

private fun ComposeWindow.hear(event: KeyEvent) {
    val target = mostRecentFocusOwner ?: this
    event.source = target
    KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(target, event)
}

/**
 * Whose each key held down is: a press is decided as it is made, and belongs to that listener until the key is let go of,
 * whatever window hears the rest of it. What it repeats once the focus has moved to another window is nobody's, or the app,
 * which forgets what is held as its window loses the focus, would take it for another press.
 */
internal class AudienceKeys {

    enum class Listener { APP, AUDIENCE, SYSTEM }

    private class Press(var over: Any?, val listener: Listener, var heardAt: Long)

    private val presses = mutableMapOf<Int, Press>()
    private var isTypingHeard = true

    /**
     * Who hears [event], or null for nobody.
     *
     * @param over The window with the focus.
     * @param listenerOfPress Asked for a new press alone.
     */
    fun hear(event: KeyEvent, over: Any, listenerOfPress: () -> Listener): Listener? = when (event.id) {
        KeyEvent.KEY_PRESSED -> press(event, over, listenerOfPress).also { isTypingHeard = it == Listener.APP }
        KeyEvent.KEY_RELEASED -> {
            isTypingHeard = true
            presses.remove(event.keyCode)?.listener ?: Listener.APP
        }
        // The character of the press just heard, which names no key.
        else -> Listener.APP.takeIf { isTypingHeard }
    }

    private fun press(event: KeyEvent, over: Any, listenerOfPress: () -> Listener): Listener? {
        // The release may never arrive (macOS keeps one made during a full screen's animation), so one pressed later than a
        // key held down repeats is a press of its own.
        val held = presses[event.keyCode]?.takeIf { event.`when` - it.heardAt <= LONGEST_REPEAT_MILLIS }
        if (held != null) {
            held.heardAt = event.`when`
            // Nor once the focus is back.
            if (held.over !== over) held.over = null
            return held.listener.takeIf { it != Listener.AUDIENCE && held.over != null }
        }
        return listenerOfPress().also { presses[event.keyCode] = Press(over, it, event.`when`) }
    }

    /** Forgets and returns the keys the app holds. */
    fun releaseForApp(): Set<Int> {
        val held = presses.filterValues { it.listener == Listener.APP }.keys.toSet()
        presses -= held
        return held
    }

    private companion object {
        /** The longest delay before the first repeat that a system's keyboard settings offer is just under this. */
        const val LONGEST_REPEAT_MILLIS = 2000L
    }
}
