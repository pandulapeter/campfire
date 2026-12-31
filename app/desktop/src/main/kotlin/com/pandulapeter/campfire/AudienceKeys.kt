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
        if (appWindow == null) return@KeyEventDispatcher false
        if (shown == null && focused != appWindow) {
            // A key let go of while the focus is on its way between the windows, or still with one closed meanwhile.
            if (event.id == KeyEvent.KEY_RELEASED && keys.release(event.keyCode) == AudienceKeys.Listener.APP) appWindow.hear(event)
            return@KeyEventDispatcher false
        }
        when (keys.hear(event, isOverAudience = shown != null) { if (shown == null) AudienceKeys.Listener.APP else listenerOf(event, shown, appWindow) }) {
            AudienceKeys.Listener.APP -> if (shown == null) return@KeyEventDispatcher false else appWindow.hear(event)
            AudienceKeys.Listener.SYSTEM -> return@KeyEventDispatcher false
            AudienceKeys.Listener.AUDIENCE -> if (shown != null && event.id == KeyEvent.KEY_PRESSED) {
                if (event.keyCode == KeyEvent.VK_ESCAPE) shown.leaveFullScreen() else shown.close()
            }
            null -> Unit
        }
        true
    }
    // The app itself forgets what it holds as its window loses the focus.
    val focusListener = whenFocusLeavesProgram { keys.releaseForApp() }
    focusManager.addKeyEventDispatcher(dispatcher)
    appWindow?.addWindowFocusListener(focusListener)
    onDispose {
        focusManager.removeKeyEventDispatcher(dispatcher)
        appWindow?.removeWindowFocusListener(focusListener)
    }
}

/**
 * Lets go in [appWindow] of the keys held over the audience's [window] as another program takes the focus from it, whose
 * releases never arrive: the app forgets the keys it takes for held only as its own window loses the focus.
 */
@Composable
internal fun ReleaseKeysWithFocusEffect(keys: AudienceKeys, window: ComposeWindow, appWindow: ComposeWindow?) = DisposableEffect(window, appWindow) {
    val focusListener = whenFocusLeavesProgram {
        keys.releaseForApp().forEach { code ->
            appWindow?.hear(KeyEvent(appWindow, KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED))
        }
    }
    window.addWindowFocusListener(focusListener)
    onDispose { window.removeWindowFocusListener(focusListener) }
}

private fun whenFocusLeavesProgram(action: () -> Unit) = object : WindowFocusListener {
    override fun windowGainedFocus(event: WindowEvent) = Unit
    override fun windowLostFocus(event: WindowEvent) {
        if (event.oppositeWindow == null) action()
    }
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
    screenId == app.screenId

private fun ComposeWindow.hear(event: KeyEvent) {
    val target = mostRecentFocusOwner ?: this
    event.source = target
    KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(target, event)
}

/**
 * Whose each key held down is: a press is decided as it is made, and belongs to that listener until the key is let go of,
 * whatever window hears the rest of it. What it repeats once the focus has moved to the other window is nobody's, or the app,
 * which forgets what is held as its window loses the focus, would take it for another press.
 *
 * Nothing says that a press is a repeat but its time, and a release may never arrive (macOS keeps one made during a full
 * screen's animation). Over the same window a press is taken for a repeat for as long as the first one may take; over the
 * other only where it keeps the pace the key was repeating at, since a pedal's press lost is worse than one step too many.
 * Not so for Escape and whatever else the audience's window has acted on, which stay one press over either: they leave
 * something, and the app would leave another thing at a repeat.
 */
internal class AudienceKeys {

    enum class Listener { APP, AUDIENCE, SYSTEM }

    /** @param pace What the key last took to repeat, null until it has. */
    private class Press(val isOverAudience: Boolean, val listener: Listener, var heardAt: Long, var pace: Long? = null, var hasMoved: Boolean = false) {

        fun isRepeatedBy(event: KeyEvent, isOverAudience: Boolean): Boolean {
            val silence = event.`when` - heardAt
            val isKnownByPace = (hasMoved || isOverAudience != this.isOverAudience) && listener != Listener.AUDIENCE && event.keyCode != KeyEvent.VK_ESCAPE
            return if (isKnownByPace) pace.let { it != null && silence <= 2 * it + PACE_SLACK_MILLIS } else silence <= LONGEST_REPEAT_MILLIS
        }
    }

    private val presses = mutableMapOf<Int, Press>()
    private var isTypingHeard = true

    /**
     * Who hears [event], or null for nobody.
     *
     * @param isOverAudience Whether the audience's window has the focus, whichever it is by now, rather than the app's.
     * @param listenerOfPress Asked for a new press alone.
     */
    fun hear(event: KeyEvent, isOverAudience: Boolean, listenerOfPress: () -> Listener): Listener? = when (event.id) {
        KeyEvent.KEY_PRESSED -> press(event, isOverAudience, listenerOfPress).also { isTypingHeard = it == Listener.APP }
        KeyEvent.KEY_RELEASED -> release(event.keyCode) ?: Listener.APP
        // The character of the press just heard, which names no key.
        else -> Listener.APP.takeIf { isTypingHeard }
    }

    /** Whose the key let go of was, or null for one not known to be held. */
    fun release(code: Int): Listener? {
        isTypingHeard = true
        return presses.remove(code)?.listener
    }

    private fun press(event: KeyEvent, isOverAudience: Boolean, listenerOfPress: () -> Listener): Listener? {
        val held = presses[event.keyCode]?.takeIf { it.isRepeatedBy(event, isOverAudience) }
        if (held != null) {
            held.pace = event.`when` - held.heardAt
            held.heardAt = event.`when`
            // Nor is it anybody's once the focus is back.
            if (held.isOverAudience != isOverAudience) held.hasMoved = true
            return held.listener.takeIf { it != Listener.AUDIENCE && !held.hasMoved }
        }
        return listenerOfPress().also { presses[event.keyCode] = Press(isOverAudience, it, event.`when`) }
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

        /** What the focus's change may add to a repeat's time. */
        const val PACE_SLACK_MILLIS = 100L
    }
}
